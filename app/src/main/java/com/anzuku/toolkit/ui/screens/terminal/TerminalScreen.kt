package com.anzuku.toolkit.ui.screens.terminal

import android.content.Context
import android.util.Log
import android.util.TypedValue
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.anzuku.toolkit.R
import com.anzuku.toolkit.core.terminal.TerminalThemeEngine
import com.anzuku.toolkit.core.terminal.TermuxIntegrationHelper
import com.anzuku.toolkit.data.terminal.TerminalPreferencesRepository
import com.anzuku.toolkit.domain.model.QuickSnippet
import com.anzuku.toolkit.domain.model.TerminalColorTheme
import com.anzuku.toolkit.domain.model.TerminalFontOption
import com.anzuku.toolkit.domain.model.TerminalShellMode
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import kotlin.math.roundToInt

/**
 * Tab 6: Termux-powered terminal emulator with 3-mode PTY shell (Normal / Shizuku / Root),
 * Extra Keys bar, Quick Snippets, Termux app bridge, and live appearance customization.
 */
@Composable
fun TerminalScreen(
    modifier: Modifier = Modifier,
    viewModel: TerminalViewModel = viewModel(factory = TerminalViewModel.Factory(LocalContext.current))
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is TerminalUiEvent.ModeUnavailable -> when (event.mode) {
                    TerminalShellMode.SHIZUKU -> context.getString(R.string.term_msg_shizuku_unavailable)
                    TerminalShellMode.ROOT -> context.getString(R.string.term_msg_root_unavailable)
                    TerminalShellMode.NORMAL -> ""
                }
                is TerminalUiEvent.SessionRestarted -> {
                    val modeLabel = when (event.mode) {
                        TerminalShellMode.NORMAL -> context.getString(R.string.term_mode_normal)
                        TerminalShellMode.SHIZUKU -> context.getString(R.string.term_mode_shizuku)
                        TerminalShellMode.ROOT -> context.getString(R.string.term_mode_root)
                    }
                    context.getString(R.string.term_msg_session_restarted, modeLabel)
                }
                TerminalUiEvent.CopiedToClipboard -> context.getString(R.string.term_msg_copied_clipboard)
                is TerminalUiEvent.TermuxOutcome -> when (event.outcome) {
                    TermuxIntegrationHelper.TermuxRunOutcome.Launched ->
                        context.getString(R.string.term_msg_termux_launched)
                    TermuxIntegrationHelper.TermuxRunOutcome.NotInstalled ->
                        context.getString(R.string.term_msg_termux_not_installed)
                    TermuxIntegrationHelper.TermuxRunOutcome.PermissionDenied ->
                        context.getString(R.string.term_msg_termux_permission_denied)
                    is TermuxIntegrationHelper.TermuxRunOutcome.Error ->
                        context.getString(R.string.term_msg_termux_error, event.outcome.message)
                }
            }
            if (msg.isNotEmpty()) {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    TerminalScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onSwitchShellMode = viewModel::switchShellMode,
        onOpenTermux = viewModel::openTermuxApp,
        onRestartSession = viewModel::restartSession,
        onToggleCtrl = viewModel::toggleCtrl,
        onToggleAlt = viewModel::toggleAlt,
        onConsumeCtrl = viewModel::consumeCtrl,
        onConsumeAlt = viewModel::consumeAlt,
        onSendSequence = { seq ->
            if (uiState.ctrlArmed && seq.length == 1 && seq[0].isLetter()) {
                viewModel.consumeCtrl()
                viewModel.sendControlChar(seq[0])
            } else {
                viewModel.sendRawInput(seq)
            }
        },
        onClearTerminal = { viewModel.sendRawInput("\u0015clear\n") },
        onSelectTheme = viewModel::setColorTheme,
        onChangeFontSize = viewModel::setFontSizeSp,
        onSelectFont = viewModel::setFontOption,
        onToggleExtraKeys = viewModel::setShowExtraKeys,
        onRunSnippet = viewModel::runSnippetInTerminal,
        onRunInTermux = { snippet -> viewModel.runCommandInTermux(snippet.command) },
        onAddSnippet = viewModel::addSnippet,
        onUpdateSnippet = viewModel::updateSnippet,
        onDeleteSnippet = viewModel::deleteSnippet,
        onResetDefaultSnippets = viewModel::resetDefaultSnippets,
        onAttachTerminalView = viewModel::attachTerminalView,
        onGetOrCreateSession = viewModel::getOrCreateSession,
        onStepFontSizeFromPinch = { scale ->
            val currentSp = viewModel.uiState.value.settings.fontSizeSp
            when {
                scale > 1.15f -> {
                    val next = (currentSp + 1).coerceAtMost(TerminalPreferencesRepository.MAX_FONT_SP)
                    if (next != currentSp) viewModel.setFontSizeSp(next)
                    1.0f
                }
                scale < 0.85f -> {
                    val next = (currentSp - 1).coerceAtLeast(TerminalPreferencesRepository.MIN_FONT_SP)
                    if (next != currentSp) viewModel.setFontSizeSp(next)
                    1.0f
                }
                else -> scale
            }
        },
        onCurrentColorTheme = { viewModel.uiState.value.settings.colorTheme },
        modifier = modifier
    )
}

@Composable
internal fun TerminalScreenContent(
    uiState: TerminalUiState,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    onSwitchShellMode: (TerminalShellMode) -> Unit = {},
    onOpenTermux: () -> Unit = {},
    onRestartSession: () -> Unit = {},
    onToggleCtrl: () -> Unit = {},
    onToggleAlt: () -> Unit = {},
    onConsumeCtrl: () -> Boolean = { false },
    onConsumeAlt: () -> Boolean = { false },
    onSendSequence: (String) -> Unit = {},
    onClearTerminal: () -> Unit = {},
    onSelectTheme: (TerminalColorTheme) -> Unit = {},
    onChangeFontSize: (Int) -> Unit = {},
    onSelectFont: (TerminalFontOption) -> Unit = {},
    onToggleExtraKeys: (Boolean) -> Unit = {},
    onRunSnippet: (QuickSnippet) -> Unit = {},
    onRunInTermux: (QuickSnippet) -> Unit = {},
    onAddSnippet: (String, String) -> Unit = { _, _ -> },
    onUpdateSnippet: (String, String, String) -> Unit = { _, _, _ -> },
    onDeleteSnippet: (String) -> Unit = {},
    onResetDefaultSnippets: () -> Unit = {},
    onAttachTerminalView: (TerminalView) -> Unit = {},
    onGetOrCreateSession: () -> TerminalSession? = { null },
    onStepFontSizeFromPinch: (Float) -> Float = { it },
    onCurrentColorTheme: () -> TerminalColorTheme = { uiState.settings.colorTheme }
) {
    val context = LocalContext.current
    val isInspection = LocalInspectionMode.current
    val colorScheme = MaterialTheme.colorScheme
    val latestColorScheme by rememberUpdatedState(colorScheme)
    val fontScale = LocalConfiguration.current.fontScale

    var showCustomSheet by rememberSaveable { mutableStateOf(false) }
    var showSnippetsSheet by rememberSaveable { mutableStateOf(false) }
    var terminalViewHolder by remember { mutableStateOf<TerminalView?>(null) }

    val terminalBackground = remember(uiState.settings.colorTheme, colorScheme) {
        TerminalThemeEngine.resolveBackgroundColor(uiState.settings.colorTheme, colorScheme)
    }

    val activeTypeface = remember(uiState.settings.fontOption, isInspection) {
        if (isInspection) {
            android.graphics.Typeface.MONOSPACE
        } else {
            TerminalThemeEngine.resolveMonospaceTypeface(context, uiState.settings.fontOption)
        }
    }

    val textSizePx = remember(uiState.settings.fontSizeSp, fontScale) {
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            uiState.settings.fontSizeSp.toFloat(),
            context.resources.displayMetrics
        ).roundToInt()
    }

    if (!isInspection) {
        LaunchedEffect(uiState.settings.colorTheme, colorScheme, uiState.sessionGeneration) {
            TerminalThemeEngine.applyColorTheme(
                theme = uiState.settings.colorTheme,
                dynamicScheme = colorScheme,
                session = onGetOrCreateSession()
            )
            terminalViewHolder?.onScreenUpdated()
        }

        LaunchedEffect(textSizePx, activeTypeface, terminalViewHolder) {
            terminalViewHolder?.let { view ->
                view.setTextSize(textSizePx)
                view.setTypeface(activeTypeface)
                view.onScreenUpdated()
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            // Top Terminal Toolbar: 3-mode selector + quick actions
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ShellModePill(
                            label = stringResource(R.string.term_mode_normal),
                            selected = uiState.shellMode == TerminalShellMode.NORMAL,
                            enabled = true,
                            onClick = { onSwitchShellMode(TerminalShellMode.NORMAL) }
                        )
                        ShellModePill(
                            label = stringResource(R.string.term_mode_shizuku),
                            selected = uiState.shellMode == TerminalShellMode.SHIZUKU,
                            enabled = uiState.isShizukuReady,
                            onClick = { onSwitchShellMode(TerminalShellMode.SHIZUKU) }
                        )
                        ShellModePill(
                            label = stringResource(R.string.term_mode_root),
                            selected = uiState.shellMode == TerminalShellMode.ROOT,
                            enabled = uiState.hasRootAccess,
                            onClick = { onSwitchShellMode(TerminalShellMode.ROOT) }
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { showSnippetsSheet = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = stringResource(R.string.term_action_snippets),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = { showCustomSheet = true },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Palette,
                                contentDescription = stringResource(R.string.term_action_customize),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        if (uiState.isTermuxInstalled) {
                            IconButton(
                                onClick = onOpenTermux,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = stringResource(R.string.term_action_open_termux),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onRestartSession,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.term_action_restart),
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }
            }

            // Termux TerminalView Canvas (renders clean ANSI canvas in Compose Layoutlib preview)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(terminalBackground)
            ) {
                if (isInspection) {
                    TerminalPreviewCanvas(
                        shellMode = uiState.shellMode,
                        theme = uiState.settings.colorTheme,
                        fontSizeSp = uiState.settings.fontSizeSp
                    )
                } else {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            TerminalView(ctx, null).apply {
                                setIsTerminalViewKeyLoggingEnabled(false)
                                isFocusable = true
                                isFocusableInTouchMode = true
                                setTextSize(textSizePx)
                                setTypeface(activeTypeface)

                                val client = object : TerminalViewClient {
                                    override fun onScale(scale: Float): Float =
                                        onStepFontSizeFromPinch(scale)

                                    override fun onSingleTapUp(e: MotionEvent) {
                                        requestFocus()
                                        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                        imm?.showSoftInput(this@apply, InputMethodManager.SHOW_IMPLICIT)
                                    }

                                    override fun shouldBackButtonBeMappedToEscape(): Boolean = false

                                    override fun shouldEnforceCharBasedInput(): Boolean = true

                                    override fun shouldUseCtrlSpaceWorkaround(): Boolean = false

                                    override fun isTerminalViewSelected(): Boolean = true

                                    override fun copyModeChanged(copyMode: Boolean) = Unit

                                    override fun onKeyDown(
                                        keyCode: Int,
                                        e: KeyEvent,
                                        session: TerminalSession
                                    ): Boolean {
                                        if (keyCode == KeyEvent.KEYCODE_ENTER && !session.isRunning) {
                                            onRestartSession()
                                            return true
                                        }
                                        return false
                                    }

                                    override fun onKeyUp(keyCode: Int, e: KeyEvent): Boolean = false

                                    override fun onLongPress(event: MotionEvent): Boolean = false

                                    override fun readControlKey(): Boolean = onConsumeCtrl()

                                    override fun readAltKey(): Boolean = onConsumeAlt()

                                    override fun readShiftKey(): Boolean = false

                                    override fun readFnKey(): Boolean = false

                                    override fun onCodePoint(
                                        codePoint: Int,
                                        ctrlDown: Boolean,
                                        session: TerminalSession
                                    ): Boolean = false

                                    override fun onEmulatorSet() {
                                        TerminalThemeEngine.applyColorTheme(
                                            theme = onCurrentColorTheme(),
                                            dynamicScheme = latestColorScheme,
                                            session = currentSession
                                        )
                                    }

                                    override fun logError(tag: String?, message: String?) {
                                        Log.e(tag ?: "AnzukuTermView", message.orEmpty())
                                    }

                                    override fun logWarn(tag: String?, message: String?) {
                                        Log.w(tag ?: "AnzukuTermView", message.orEmpty())
                                    }

                                    override fun logInfo(tag: String?, message: String?) {
                                        Log.i(tag ?: "AnzukuTermView", message.orEmpty())
                                    }

                                    override fun logDebug(tag: String?, message: String?) {
                                        Log.d(tag ?: "AnzukuTermView", message.orEmpty())
                                    }

                                    override fun logVerbose(tag: String?, message: String?) {
                                        Log.v(tag ?: "AnzukuTermView", message.orEmpty())
                                    }

                                    override fun logStackTraceWithMessage(
                                        tag: String?,
                                        message: String?,
                                        e: Exception?
                                    ) {
                                        Log.e(tag ?: "AnzukuTermView", message.orEmpty(), e)
                                    }

                                    override fun logStackTrace(tag: String?, e: Exception?) {
                                        Log.e(tag ?: "AnzukuTermView", "TerminalView error", e)
                                    }
                                }

                                setTerminalViewClient(client)
                                onAttachTerminalView(this)
                                terminalViewHolder = this
                            }
                        },
                        update = { view ->
                            onAttachTerminalView(view)
                        }
                    )
                }
            }

            // Extra Keys Bar above keyboard
            AnimatedVisibility(visible = uiState.settings.showExtraKeys) {
                TerminalExtraKeysBar(
                    ctrlArmed = uiState.ctrlArmed,
                    altArmed = uiState.altArmed,
                    onToggleCtrl = onToggleCtrl,
                    onToggleAlt = onToggleAlt,
                    onSendSequence = onSendSequence,
                    onClearTerminal = onClearTerminal
                )
            }
        }
    }

    if (showCustomSheet) {
        TerminalCustomizationSheet(
            settings = uiState.settings,
            onSelectTheme = onSelectTheme,
            onChangeFontSize = onChangeFontSize,
            onSelectFont = onSelectFont,
            onToggleExtraKeys = onToggleExtraKeys,
            onDismiss = { showCustomSheet = false }
        )
    }

    if (showSnippetsSheet) {
        QuickSnippetsSheet(
            snippets = uiState.snippets,
            isTermuxInstalled = uiState.isTermuxInstalled,
            onRunSnippet = onRunSnippet,
            onRunInTermux = onRunInTermux,
            onAddSnippet = onAddSnippet,
            onUpdateSnippet = onUpdateSnippet,
            onDeleteSnippet = onDeleteSnippet,
            onResetDefaults = onResetDefaultSnippets,
            onDismiss = { showSnippetsSheet = false }
        )
    }
}

@Composable
private fun TerminalPreviewCanvas(
    shellMode: TerminalShellMode,
    theme: TerminalColorTheme,
    fontSizeSp: Int
) {
    val props = TerminalThemeEngine.buildColorProperties(theme, MaterialTheme.colorScheme)
    val fgColor = Color(android.graphics.Color.parseColor(props.getProperty("foreground", "#F8F8F2")))
    val cyanColor = Color(android.graphics.Color.parseColor(props.getProperty("color6", "#8BE9FD")))
    val blueColor = Color(android.graphics.Color.parseColor(props.getProperty("color4", "#BD93F9")))
    val yellowColor = Color(android.graphics.Color.parseColor(props.getProperty("color3", "#F1FA8C")))
    val greenColor = Color(android.graphics.Color.parseColor(props.getProperty("color2", "#50FA7B")))
    val cursorColor = Color(android.graphics.Color.parseColor(props.getProperty("cursor", "#FF79C6")))

    val (header, promptUser, uidText, promptSymbol) = when (shellMode) {
        TerminalShellMode.ROOT -> listOf(
            "[Anzuku Root PTY • KernelSU]",
            "root@device",
            "uid=0(root) gid=0(root) groups=0(root) context=u:r:su:s0",
            "#"
        )
        TerminalShellMode.SHIZUKU -> listOf(
            "[Anzuku Shizuku Shell • UID 2000]",
            "shizuku",
            "uid=2000(shell) gid=2000(shell) context=u:r:shell:s0",
            "$"
        )
        TerminalShellMode.NORMAL -> listOf(
            "[Anzuku Local PTY Shell]",
            "anzuku",
            "uid=10284(u0_a284) gid=10284(u0_a284)",
            "$"
        )
    }

    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = cyanColor, fontWeight = FontWeight.Bold)) {
            append("$header\n")
        }
        withStyle(SpanStyle(color = blueColor, fontWeight = FontWeight.Bold)) { append(promptUser) }
        append(":")
        withStyle(SpanStyle(color = yellowColor)) { append("/sdcard") }
        append(" $promptSymbol id && uname -r\n")
        withStyle(SpanStyle(color = greenColor)) { append("$uidText\n") }
        append("6.1.75-android14-11-g9a8c32f\n\n")

        withStyle(SpanStyle(color = blueColor, fontWeight = FontWeight.Bold)) { append(promptUser) }
        append(":")
        withStyle(SpanStyle(color = yellowColor)) { append("/sdcard") }
        append(" $promptSymbol getprop ro.product.model\n")
        append("Xiaomi 14\n\n")

        withStyle(SpanStyle(color = blueColor, fontWeight = FontWeight.Bold)) { append(promptUser) }
        append(":")
        withStyle(SpanStyle(color = yellowColor)) { append("/sdcard") }
        append(" $promptSymbol ")
        withStyle(SpanStyle(background = cursorColor, color = Color.Black)) { append(" ") }
    }

    Text(
        text = text,
        color = fgColor,
        fontFamily = FontFamily.Monospace,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 5).sp,
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp)
    )
}

@Composable
private fun ShellModePill(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val containerColor = when {
        selected -> MaterialTheme.colorScheme.primaryContainer
        enabled -> MaterialTheme.colorScheme.surfaceContainerHigh
        else -> MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.6f)
    }
    val textColor = when {
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        enabled -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            }
        )
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = textColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}
