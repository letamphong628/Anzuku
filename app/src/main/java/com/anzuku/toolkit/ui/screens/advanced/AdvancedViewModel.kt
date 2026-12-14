package com.anzuku.toolkit.ui.screens.advanced

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.data.advanced.AdvancedSettingsRepository
import com.anzuku.toolkit.data.advanced.GamingBoostRepository
import com.anzuku.toolkit.data.preferences.ThemePreferencesRepository
import com.anzuku.toolkit.domain.model.AnimationScales
import com.anzuku.toolkit.domain.model.AppThemeMode
import com.anzuku.toolkit.domain.model.AppChoiceItem
import com.anzuku.toolkit.domain.model.AppOpMode
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.CpuPolicyInfo
import com.anzuku.toolkit.domain.model.GamingAction
import com.anzuku.toolkit.domain.model.ManagedAppOp
import com.anzuku.toolkit.domain.model.PrivilegeMode
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AdvancedViewModel(
    private val repository: AdvancedSettingsRepository,
    private val gamingRepository: GamingBoostRepository,
    private val themeRepository: ThemePreferencesRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AdvancedUiState())
    val uiState: StateFlow<AdvancedUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<AdvancedUiEvent>()
    val events: SharedFlow<AdvancedUiEvent> = _events.asSharedFlow()

    private val initialGovernors = mutableMapOf<String, String>()
    private var initialSwappiness: Int? = null

    init {
        viewModelScope.launch {
            themeRepository.themeSettingsFlow.collect { settings ->
                _uiState.update { it.copy(themeSettings = settings) }
            }
        }
        _uiState.update { it.copy(gamingState = gamingRepository.loadState()) }
        viewModelScope.launch {
            AnzukuCore.activePrivilegeMode.collect { mode ->
                val canShizuku = mode != PrivilegeMode.NONE
                val canRoot = mode.hasRootAccess
                _uiState.update {
                    it.copy(
                        hasShizukuOrRoot = canShizuku,
                        hasRootAccess = canRoot
                    )
                }
                refreshAll(canRoot = canRoot)
            }
        }
    }

    fun refreshAll(canRoot: Boolean = _uiState.value.hasRootAccess) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            coroutineScope {
                val densityDeferred = async { repository.loadDisplayDensity() }
                val resolutionDeferred = async { repository.loadDisplayResolution() }
                val backendDeferred = async {
                    runCatching { AnzukuCore.commandExecutor.resolveActiveBackend() }
                        .getOrDefault(_uiState.value.gamingBackend)
                }
                val animDeferred = async { repository.loadAnimationScales() }
                val refreshDeferred = async { repository.loadRefreshRateInfo() }
                val appsDeferred = async {
                    if (_uiState.value.appChoices.isEmpty()) {
                        repository.loadInstalledAppChoices()
                    } else {
                        _uiState.value.appChoices
                    }
                }
                val cpuDeferred = async {
                    if (canRoot) repository.loadCpuPolicies(initialGovernors) else emptyList()
                }
                val zramDeferred = async {
                    if (canRoot) repository.loadZramInfo(initialSwappiness) else _uiState.value.zramInfo
                }

                val density = densityDeferred.await()
                val resolution = resolutionDeferred.await()
                val backend = backendDeferred.await()
                val anim = animDeferred.await()
                val refresh = refreshDeferred.await()
                val apps = appsDeferred.await()
                val cpu = cpuDeferred.await()
                val zram = zramDeferred.await()

                cpu.forEach { policy ->
                    initialGovernors.putIfAbsent(policy.policyName, policy.initialGovernor)
                }
                if (initialSwappiness == null && zram.initialSwappiness != null) {
                    initialSwappiness = zram.initialSwappiness
                }

                val selectedApp = _uiState.value.selectedApp
                val ops = if (selectedApp != null) {
                    repository.loadAppOps(selectedApp.packageName)
                } else {
                    emptyList()
                }

                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        densityInfo = density,
                        resolutionInfo = resolution,
                        gamingBackend = backend,
                        gamingState = gamingRepository.loadState(),
                        animationScales = anim,
                        refreshRateInfo = refresh,
                        appChoices = apps,
                        appOpsEntries = ops,
                        cpuPolicies = cpu,
                        zramInfo = zram
                    )
                }
            }
        }
    }

    fun applyDpi(dpi: Int) = runAction(
        block = { repository.setDisplayDensity(dpi) },
        onSuccess = {
            val updated = repository.loadDisplayDensity()
            _uiState.update { it.copy(densityInfo = updated) }
        }
    )

    fun resetDpi() = runAction(
        block = { repository.resetDisplayDensity() },
        onSuccess = {
            val updated = repository.loadDisplayDensity()
            _uiState.update { it.copy(densityInfo = updated) }
        }
    )

    fun applyAnimationScales(scales: AnimationScales) = runAction(
        block = { repository.setAnimationScales(scales) },
        onSuccess = {
            val updated = repository.loadAnimationScales()
            _uiState.update { it.copy(animationScales = updated) }
        }
    )

    fun resetAnimationScales() = runAction(
        block = { repository.resetAnimationScales() },
        onSuccess = {
            val updated = repository.loadAnimationScales()
            _uiState.update { it.copy(animationScales = updated) }
        }
    )

    fun applyPeakRefreshRate(hz: Float) = runAction(
        block = { repository.setPeakRefreshRate(hz) },
        onSuccess = {
            val updated = repository.loadRefreshRateInfo()
            _uiState.update { it.copy(refreshRateInfo = updated) }
        }
    )

    fun resetRefreshRate() = runAction(
        block = { repository.resetRefreshRate() },
        onSuccess = {
            val updated = repository.loadRefreshRateInfo()
            _uiState.update { it.copy(refreshRateInfo = updated) }
        }
    )

    fun resetAllShizukuTweaks() = runAction(
        block = { repository.resetAllShizukuTweaks() },
        onSuccess = { refreshAll() }
    )

    // ---------------- Phase 6: App preferences ----------------

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch { themeRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { themeRepository.setDynamicColor(enabled) }
    }

    // ---------------- Phase 6: Built-in display resolution & FPS lock ----------------

    fun applyResolutionScale(percent: Int) = runAction(
        block = {
            repository.setDisplayResolution(
                percent = percent,
                resolution = _uiState.value.resolutionInfo,
                physicalDensity = _uiState.value.densityInfo.physicalDensity
            )
        },
        onSuccess = { reloadDisplay() }
    )

    fun resetResolution() = runAction(
        block = { repository.resetDisplayResolution() },
        onSuccess = { reloadDisplay() }
    )

    fun applyLockedRefreshRate(hz: Float, lock: Boolean) = runAction(
        block = { repository.setLockedRefreshRate(hz, lock) },
        onSuccess = {
            val updated = repository.loadRefreshRateInfo()
            _uiState.update { it.copy(refreshRateInfo = updated) }
        }
    )

    private suspend fun reloadDisplay() {
        val resolution = repository.loadDisplayResolution()
        val density = repository.loadDisplayDensity()
        _uiState.update { it.copy(resolutionInfo = resolution, densityInfo = density) }
    }

    // ---------------- Phase 6: Gaming Optimization (Beta) ----------------

    /** Step 1: collect the exact commands and ask the user to confirm. */
    fun requestGamingAction(action: GamingAction) {
        if (_uiState.value.gamingRunningAction != null || !_uiState.value.hasShizukuOrRoot) return
        viewModelScope.launch {
            val commands = gamingRepository.commandsFor(action)
            _uiState.update { it.copy(pendingGamingConfirm = PendingGamingConfirm(action, commands)) }
        }
    }

    fun dismissGamingConfirm() {
        _uiState.update { it.copy(pendingGamingConfirm = null) }
    }

    /** Step 2: run the confirmed profile, logging each command result. */
    fun confirmGamingAction() {
        val pending = _uiState.value.pendingGamingConfirm ?: return
        _uiState.update { it.copy(pendingGamingConfirm = null, gamingRunningAction = pending.action) }
        viewModelScope.launch {
            val report = gamingRepository.execute(pending.action)
            _uiState.update { state ->
                state.copy(
                    gamingRunningAction = null,
                    gamingBackend = report.backend,
                    gamingState = gamingRepository.loadState(),
                    gamingReports = (listOf(report) + state.gamingReports).take(6)
                )
            }
            if (pending.action == GamingAction.HIGH_FPS || pending.action == GamingAction.RESET) {
                val refresh = repository.loadRefreshRateInfo()
                val anim = repository.loadAnimationScales()
                _uiState.update { it.copy(refreshRateInfo = refresh, animationScales = anim) }
            }
            if (report.appliedCount > 0) {
                _events.emit(AdvancedUiEvent.Applied)
            } else {
                _events.emit(AdvancedUiEvent.Failed(report.steps.firstOrNull()?.output ?: "0 applied"))
            }
        }
    }

    fun selectAppForOps(app: AppChoiceItem) {
        _uiState.update { it.copy(selectedApp = app) }
        viewModelScope.launch {
            val entries = repository.loadAppOps(app.packageName)
            _uiState.update { it.copy(appOpsEntries = entries) }
        }
    }

    fun setAppOp(op: ManagedAppOp, mode: AppOpMode) {
        val pkg = _uiState.value.selectedApp?.packageName ?: return
        runAction(
            block = { repository.setAppOp(pkg, op, mode) },
            onSuccess = {
                val entries = repository.loadAppOps(pkg)
                _uiState.update { it.copy(appOpsEntries = entries) }
            }
        )
    }

    fun resetSelectedAppOps() {
        val pkg = _uiState.value.selectedApp?.packageName ?: return
        runAction(
            block = { repository.resetAppOps(pkg) },
            onSuccess = {
                val entries = repository.loadAppOps(pkg)
                _uiState.update { it.copy(appOpsEntries = entries) }
            }
        )
    }

    fun setCpuGovernor(policy: CpuPolicyInfo, governor: String) = runAction(
        block = { repository.setCpuGovernor(policy.policyName, governor, policy.availableGovernors) },
        onSuccess = {
            val updated = repository.loadCpuPolicies(initialGovernors)
            _uiState.update { it.copy(cpuPolicies = updated) }
        }
    )

    fun resetCpuGovernors() = runAction(
        block = { repository.resetCpuGovernors(_uiState.value.cpuPolicies) },
        onSuccess = {
            val updated = repository.loadCpuPolicies(initialGovernors)
            _uiState.update { it.copy(cpuPolicies = updated) }
        }
    )

    fun updatePropKey(key: String) {
        _uiState.update { it.copy(propKeyInput = key) }
    }

    fun updatePropValue(value: String) {
        _uiState.update { it.copy(propValueInput = value) }
    }

    fun readProp() {
        val key = _uiState.value.propKeyInput.trim()
        if (key.isEmpty() || _uiState.value.isExecuting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExecuting = true) }
            val res = repository.readSystemProperty(key)
            if (res.isSuccess) {
                val value = res.stdout.trim()
                _uiState.update { state ->
                    val updatedOriginals = state.originalPropValues.toMutableMap().apply {
                        putIfAbsent(key, value)
                    }
                    state.copy(
                        isExecuting = false,
                        propValueInput = value,
                        originalPropValues = updatedOriginals
                    )
                }
                _events.emit(AdvancedUiEvent.Applied)
            } else {
                _uiState.update { it.copy(isExecuting = false) }
                _events.emit(
                    AdvancedUiEvent.Failed(res.combinedOutput.ifBlank { "exit ${res.exitCode}" })
                )
            }
        }
    }

    fun applyProp() {
        val key = _uiState.value.propKeyInput.trim()
        val value = _uiState.value.propValueInput.trim()
        if (key.isEmpty()) return
        viewModelScope.launch {
            if (key !in _uiState.value.originalPropValues) {
                val readRes = repository.readSystemProperty(key)
                if (readRes.isSuccess) {
                    _uiState.update { state ->
                        val updatedOriginals = state.originalPropValues.toMutableMap().apply {
                            putIfAbsent(key, readRes.stdout.trim())
                        }
                        state.copy(originalPropValues = updatedOriginals)
                    }
                }
            }
            runAction(
                block = { repository.setSystemProperty(key, value) },
                onSuccess = {
                    val verify = repository.readSystemProperty(key)
                    if (verify.isSuccess) {
                        _uiState.update { it.copy(propValueInput = verify.stdout.trim()) }
                    }
                }
            )
        }
    }

    fun resetProp() {
        val key = _uiState.value.propKeyInput.trim()
        val original = _uiState.value.originalPropValues[key] ?: return
        runAction(
            block = { repository.setSystemProperty(key, original) },
            onSuccess = {
                _uiState.update { it.copy(propValueInput = original) }
            }
        )
    }

    fun applySwappiness(value: Int) = runAction(
        block = { repository.setSwappiness(value) },
        onSuccess = {
            val updated = repository.loadZramInfo(initialSwappiness)
            _uiState.update { it.copy(zramInfo = updated) }
        }
    )

    fun resetSwappiness() = runAction(
        block = { repository.resetSwappiness(initialSwappiness) },
        onSuccess = {
            val updated = repository.loadZramInfo(initialSwappiness)
            _uiState.update { it.copy(zramInfo = updated) }
        }
    )

    private fun runAction(
        block: suspend () -> CommandResult,
        onSuccess: suspend () -> Unit = {}
    ) {
        if (_uiState.value.isExecuting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isExecuting = true) }
            val result = block()
            if (result.isSuccess) {
                onSuccess()
                _uiState.update { it.copy(isExecuting = false) }
                _events.emit(AdvancedUiEvent.Applied)
            } else {
                _uiState.update { it.copy(isExecuting = false) }
                _events.emit(
                    AdvancedUiEvent.Failed(result.combinedOutput.ifBlank { "exit ${result.exitCode}" })
                )
            }
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val appContext = context.applicationContext
            return AdvancedViewModel(
                repository = AdvancedSettingsRepository(appContext),
                gamingRepository = GamingBoostRepository(appContext),
                themeRepository = ThemePreferencesRepository(appContext)
            ) as T
        }
    }
}
