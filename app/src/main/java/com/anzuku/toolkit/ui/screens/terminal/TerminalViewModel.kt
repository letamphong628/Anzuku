package com.anzuku.toolkit.ui.screens.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.core.terminal.ShizukuPtyBridge
import com.anzuku.toolkit.core.terminal.TermuxIntegrationHelper
import com.anzuku.toolkit.data.terminal.TerminalPreferencesRepository
import com.anzuku.toolkit.domain.model.QuickSnippet
import com.anzuku.toolkit.domain.model.TerminalColorTheme
import com.anzuku.toolkit.domain.model.TerminalFontOption
import com.anzuku.toolkit.domain.model.TerminalSettings
import com.anzuku.toolkit.domain.model.TerminalShellMode
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.view.TerminalView
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.lang.ref.WeakReference
import java.nio.charset.StandardCharsets

/**
 * Manages the live Termux [TerminalSession], 3-mode PTY switching (Normal / Shizuku / Root),
 * Extra Keys modifier state, customization persistence, Quick Snippets, and Termux bridge.
 */
class TerminalViewModel(
    private val appContext: Context,
    private val prefsRepo: TerminalPreferencesRepository
) : ViewModel(), TerminalSessionClient {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val homeDir = File(appContext.filesDir, "home").apply { mkdirs() }

    private val _uiState = MutableStateFlow(
        TerminalUiState(
            isTermuxInstalled = TermuxIntegrationHelper.isTermuxInstalled(appContext)
        )
    )
    val uiState: StateFlow<TerminalUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<TerminalUiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<TerminalUiEvent> = _events.asSharedFlow()

    private var activeSession: TerminalSession? = null
    private var shizukuBridge: ShizukuPtyBridge? = null
    private var terminalViewRef: WeakReference<TerminalView>? = null

    init {
        viewModelScope.launch {
            combine(
                prefsRepo.settingsFlow,
                prefsRepo.snippetsFlow,
                AnzukuCore.rootDetector.rootInfo,
                AnzukuCore.shizukuManager.shizukuInfo
            ) { settings, snippets, rootInfo, shizukuInfo ->
                Quad(settings, snippets, rootInfo.hasRoot, shizukuInfo.isReady)
            }.collect { (settings, snippets, hasRoot, isShizukuReady) ->
                _uiState.update { state ->
                    state.copy(
                        settings = settings,
                        snippets = snippets,
                        hasRootAccess = hasRoot,
                        isShizukuReady = isShizukuReady,
                        isTermuxInstalled = TermuxIntegrationHelper.isTermuxInstalled(appContext)
                    )
                }
            }
        }
        createSessionForMode(TerminalShellMode.NORMAL)
    }

    fun attachTerminalView(view: TerminalView) {
        terminalViewRef = WeakReference(view)
        val session = activeSession ?: return
        if (view.currentSession !== session) {
            view.attachSession(session)
        }
    }

    fun getOrCreateSession(): TerminalSession {
        return activeSession ?: createSessionForMode(_uiState.value.shellMode)
    }

    fun switchShellMode(targetMode: TerminalShellMode) {
        if (targetMode == TerminalShellMode.SHIZUKU && !AnzukuCore.shizukuManager.shizukuInfo.value.isReady) {
            _events.tryEmit(TerminalUiEvent.ModeUnavailable(TerminalShellMode.SHIZUKU))
            return
        }
        if (targetMode == TerminalShellMode.ROOT && !AnzukuCore.rootDetector.rootInfo.value.hasRoot) {
            _events.tryEmit(TerminalUiEvent.ModeUnavailable(TerminalShellMode.ROOT))
            return
        }
        createSessionForMode(targetMode)
        _events.tryEmit(TerminalUiEvent.SessionRestarted(targetMode))
    }

    fun restartSession() {
        val currentMode = _uiState.value.shellMode
        val resolvedMode = when {
            currentMode == TerminalShellMode.ROOT && !AnzukuCore.rootDetector.rootInfo.value.hasRoot ->
                TerminalShellMode.NORMAL
            currentMode == TerminalShellMode.SHIZUKU && !AnzukuCore.shizukuManager.shizukuInfo.value.isReady ->
                TerminalShellMode.NORMAL
            else -> currentMode
        }
        createSessionForMode(resolvedMode)
        _events.tryEmit(TerminalUiEvent.SessionRestarted(resolvedMode))
    }

    private fun createSessionForMode(mode: TerminalShellMode): TerminalSession {
        teardownActiveSession()

        val env = buildEnvironment()
        val session: TerminalSession = when (mode) {
            TerminalShellMode.NORMAL -> {
                TerminalSession(
                    "/system/bin/sh",
                    homeDir.absolutePath,
                    arrayOf("/system/bin/sh", "-i"),
                    env,
                    DEFAULT_TRANSCRIPT_ROWS,
                    this
                )
            }

            TerminalShellMode.ROOT -> {
                val suPath = AnzukuCore.rootDetector.rootInfo.value.suBinaryPath ?: "su"
                TerminalSession(
                    suPath,
                    homeDir.absolutePath,
                    arrayOf(suPath),
                    env,
                    DEFAULT_TRANSCRIPT_ROWS,
                    this
                )
            }

            TerminalShellMode.SHIZUKU -> {
                val bridge = ShizukuPtyBridge(appContext)
                shizukuBridge = bridge
                val script = bridge.prepareShellScript()
                val shizukuSession = TerminalSession(
                    "/system/bin/sh",
                    homeDir.absolutePath,
                    arrayOf("/system/bin/sh", "-c", script),
                    env,
                    DEFAULT_TRANSCRIPT_ROWS,
                    this
                )
                bridge.startIoLoop {
                    mainHandler.post {
                        if (activeSession === shizukuSession) {
                            _uiState.update { it.copy(isSessionRunning = false) }
                        }
                    }
                }
                shizukuSession
            }
        }

        activeSession = session
        _uiState.update {
            it.copy(
                shellMode = mode,
                isSessionRunning = true,
                sessionGeneration = it.sessionGeneration + 1
            )
        }
        mainHandler.post {
            terminalViewRef?.get()?.let { view ->
                view.attachSession(session)
                view.onScreenUpdated()
            }
        }
        return session
    }

    private fun teardownActiveSession() {
        runCatching { activeSession?.finishIfRunning() }
        activeSession = null
        runCatching { shizukuBridge?.close() }
        shizukuBridge = null
    }

    private fun buildEnvironment(): Array<String> {
        val path = System.getenv("PATH")
            ?: "/product/bin:/apex/com.android.runtime/bin:/system/bin:/system/xbin:/vendor/bin"
        return arrayOf(
            "TERM=xterm-256color",
            "COLORTERM=truecolor",
            "HOME=${homeDir.absolutePath}",
            "TMPDIR=${appContext.cacheDir.absolutePath}",
            "PATH=$path",
            "PS1=anzuku:\\w \\$ "
        )
    }

    fun sendRawInput(input: String) {
        val session = activeSession ?: return
        if (!session.isRunning) {
            restartSession()
            return
        }
        val bytes = input.toByteArray(StandardCharsets.UTF_8)
        session.write(bytes, 0, bytes.size)
        terminalViewRef?.get()?.onScreenUpdated()
    }

    fun sendControlChar(asciiUpperLetter: Char) {
        val code = (asciiUpperLetter.uppercaseChar().code - 'A'.code + 1).coerceIn(1, 26)
        sendRawInput(code.toChar().toString())
    }

    fun runSnippetInTerminal(snippet: QuickSnippet) {
        sendRawInput("${snippet.command}\n")
    }

    fun runCommandInTermux(command: String) {
        val outcome = TermuxIntegrationHelper.runCommandInTermux(appContext, command)
        _events.tryEmit(TerminalUiEvent.TermuxOutcome(outcome))
    }

    fun openTermuxApp() {
        if (!TermuxIntegrationHelper.openTermuxApp(appContext)) {
            _events.tryEmit(
                TerminalUiEvent.TermuxOutcome(TermuxIntegrationHelper.TermuxRunOutcome.NotInstalled)
            )
        }
    }

    fun toggleCtrl() {
        _uiState.update { it.copy(ctrlArmed = !it.ctrlArmed) }
    }

    fun toggleAlt() {
        _uiState.update { it.copy(altArmed = !it.altArmed) }
    }

    fun consumeCtrl(): Boolean {
        val armed = _uiState.value.ctrlArmed
        if (armed) _uiState.update { it.copy(ctrlArmed = false) }
        return armed
    }

    fun consumeAlt(): Boolean {
        val armed = _uiState.value.altArmed
        if (armed) _uiState.update { it.copy(altArmed = false) }
        return armed
    }

    fun setColorTheme(theme: TerminalColorTheme) {
        viewModelScope.launch { prefsRepo.setColorTheme(theme) }
    }

    fun setFontSizeSp(sizeSp: Int) {
        viewModelScope.launch { prefsRepo.setFontSizeSp(sizeSp) }
    }

    fun setFontOption(fontOption: TerminalFontOption) {
        viewModelScope.launch { prefsRepo.setFontOption(fontOption) }
    }

    fun setShowExtraKeys(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setShowExtraKeys(enabled) }
    }

    fun addSnippet(title: String, command: String) {
        viewModelScope.launch { prefsRepo.addSnippet(title, command) }
    }

    fun updateSnippet(id: String, title: String, command: String) {
        viewModelScope.launch { prefsRepo.updateSnippet(id, title, command) }
    }

    fun deleteSnippet(id: String) {
        viewModelScope.launch { prefsRepo.deleteSnippet(id) }
    }

    fun resetDefaultSnippets() {
        viewModelScope.launch { prefsRepo.resetDefaultSnippets() }
    }

    // -------------------------------------------------------------------------
    // TerminalSessionClient implementation
    // -------------------------------------------------------------------------

    override fun onTextChanged(changedSession: TerminalSession) {
        mainHandler.post {
            terminalViewRef?.get()?.onScreenUpdated()
        }
    }

    override fun onTitleChanged(changedSession: TerminalSession) = Unit

    override fun onSessionFinished(finishedSession: TerminalSession) {
        mainHandler.post {
            if (finishedSession === activeSession) {
                _uiState.update { it.copy(isSessionRunning = false) }
            }
        }
    }

    override fun onCopyTextToClipboard(session: TerminalSession, text: String?) {
        if (text.isNullOrEmpty()) return
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("terminal", text))
        _events.tryEmit(TerminalUiEvent.CopiedToClipboard)
    }

    override fun onPasteTextFromClipboard(session: TerminalSession?) {
        val clipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val clip = clipboard?.primaryClip
        if (clip != null && clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(appContext)?.toString()
            if (!text.isNullOrEmpty()) {
                val bytes = text.toByteArray(StandardCharsets.UTF_8)
                session?.write(bytes, 0, bytes.size)
            }
        }
    }

    override fun onBell(session: TerminalSession) = Unit

    override fun onColorsChanged(session: TerminalSession) {
        mainHandler.post {
            terminalViewRef?.get()?.onScreenUpdated()
        }
    }

    override fun onTerminalCursorStateChange(state: Boolean) {
        mainHandler.post {
            terminalViewRef?.get()?.setTerminalCursorBlinkerState(state, true)
        }
    }

    override fun getTerminalCursorStyle(): Int = TerminalEmulator.DEFAULT_TERMINAL_CURSOR_STYLE

    override fun logError(tag: String?, message: String?) {
        Log.e(tag ?: LOG_TAG, message.orEmpty())
    }

    override fun logWarn(tag: String?, message: String?) {
        Log.w(tag ?: LOG_TAG, message.orEmpty())
    }

    override fun logInfo(tag: String?, message: String?) {
        Log.i(tag ?: LOG_TAG, message.orEmpty())
    }

    override fun logDebug(tag: String?, message: String?) {
        Log.d(tag ?: LOG_TAG, message.orEmpty())
    }

    override fun logVerbose(tag: String?, message: String?) {
        Log.v(tag ?: LOG_TAG, message.orEmpty())
    }

    override fun logStackTraceWithMessage(tag: String?, message: String?, e: Exception?) {
        Log.e(tag ?: LOG_TAG, message.orEmpty(), e)
    }

    override fun logStackTrace(tag: String?, e: Exception?) {
        Log.e(tag ?: LOG_TAG, "Terminal error", e)
    }

    override fun onCleared() {
        super.onCleared()
        teardownActiveSession()
    }

    private data class Quad(
        val settings: TerminalSettings,
        val snippets: List<QuickSnippet>,
        val hasRoot: Boolean,
        val isShizukuReady: Boolean
    )

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appCtx = context.applicationContext
            return TerminalViewModel(
                appContext = appCtx,
                prefsRepo = TerminalPreferencesRepository(appCtx)
            ) as T
        }
    }

    companion object {
        private const val LOG_TAG = "AnzukuTerminal"
        private const val DEFAULT_TRANSCRIPT_ROWS = 4000
    }
}
