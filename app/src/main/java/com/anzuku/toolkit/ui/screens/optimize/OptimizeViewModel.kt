package com.anzuku.toolkit.ui.screens.optimize

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.data.optimize.OptimizeRepository
import com.anzuku.toolkit.domain.model.OptimizationProfile
import com.anzuku.toolkit.domain.model.OptimizeTaskType
import com.anzuku.toolkit.domain.model.PrivilegeMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OptimizeViewModel(
    private val repository: OptimizeRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(OptimizeUiState())
    val uiState: StateFlow<OptimizeUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<OptimizeUiEvent>()
    val events: SharedFlow<OptimizeUiEvent> = _events.asSharedFlow()

    private var activeTaskJob: Job? = null
    private var initialProfileSynced = false

    init {
        viewModelScope.launch {
            AnzukuCore.activePrivilegeMode.collect { mode ->
                _uiState.update { it.copy(canExecutePrivilegedActions = mode != PrivilegeMode.NONE) }
            }
        }
        refreshHardwareInfo()
    }

    fun refreshHardwareInfo() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingHardware = true) }
            val info = repository.readDeviceHardwareInfo()
            val rec = repository.computeRecommendation(info)
            _uiState.update { state ->
                val selected = if (!initialProfileSynced) {
                    initialProfileSynced = true
                    rec.recommendedProfile
                } else {
                    state.selectedProfile
                }
                state.copy(
                    hardwareInfo = info,
                    recommendation = rec,
                    selectedProfile = selected,
                    isLoadingHardware = false
                )
            }
        }
    }

    fun selectProfile(profile: OptimizationProfile) {
        _uiState.update { it.copy(selectedProfile = profile) }
    }

    fun applySelectedProfile() {
        if (_uiState.value.runningTask != null) return
        val profile = _uiState.value.selectedProfile
        activeTaskJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    runningTask = OptimizeTaskType.APPLY_PROFILE,
                    progressFraction = null
                )
            }
            var stepIndex = 0
            val totalSteps = if (profile == OptimizationProfile.BATTERY) 4f else 3f
            try {
                repository.streamApplyProfile(profile).collect { line ->
                    if (line.startsWith("[")) {
                        stepIndex++
                    }
                    appendLogLine(line)
                    val progress = (stepIndex / totalSteps).coerceIn(0.05f, 0.95f)
                    _uiState.update { it.copy(progressFraction = progress) }
                }
                _uiState.update { it.copy(progressFraction = 1f) }
                refreshHardwareInfo()
                _events.emit(OptimizeUiEvent.TaskCompleted)
            } catch (_: CancellationException) {
                appendLogLine("[Stopped by user]")
            } catch (t: Throwable) {
                val msg = t.message ?: t.javaClass.simpleName
                appendLogLine("[Error] $msg")
                _events.emit(OptimizeUiEvent.TaskWarning(msg))
            } finally {
                _uiState.update { it.copy(runningTask = null, progressFraction = null) }
            }
        }
    }

    fun runDexoptCompile() {
        if (_uiState.value.runningTask != null) return
        activeTaskJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    runningTask = OptimizeTaskType.DEXOPT_COMPILE,
                    progressFraction = null
                )
            }
            try {
                repository.streamDexoptCompile("speed-profile").collect { line ->
                    appendLogLine(line)
                }
                appendLogLine("exit=0 (dexopt finished)")
                refreshHardwareInfo()
                _events.emit(OptimizeUiEvent.TaskCompleted)
            } catch (_: CancellationException) {
                appendLogLine("[Stopped by user]")
            } catch (t: Throwable) {
                val msg = t.message ?: t.javaClass.simpleName
                appendLogLine("[Error] $msg")
                _events.emit(OptimizeUiEvent.TaskWarning(msg))
            } finally {
                _uiState.update { it.copy(runningTask = null, progressFraction = null) }
            }
        }
    }

    fun runTrimCaches() {
        if (_uiState.value.runningTask != null) return
        activeTaskJob = viewModelScope.launch {
            _uiState.update { it.copy(runningTask = OptimizeTaskType.TRIM_CACHES) }
            appendLogLine("$ pm trim-caches 999999999999")
            val res = repository.trimSystemCaches()
            val out = res.combinedOutput.ifBlank { "exit=${res.exitCode} (${res.durationMs} ms)" }
            out.lineSequence().forEach { appendLogLine(it) }
            refreshHardwareInfo()
            _uiState.update { it.copy(runningTask = null) }
            if (res.isSuccess) {
                _events.emit(OptimizeUiEvent.TaskCompleted)
            } else {
                _events.emit(OptimizeUiEvent.TaskWarning(out))
            }
        }
    }

    fun runKillBackground() {
        if (_uiState.value.runningTask != null) return
        activeTaskJob = viewModelScope.launch {
            _uiState.update { it.copy(runningTask = OptimizeTaskType.KILL_BACKGROUND) }
            appendLogLine("$ am kill-all")
            val res = repository.killBackgroundApps()
            val out = res.combinedOutput.ifBlank { "exit=${res.exitCode} (${res.durationMs} ms)" }
            out.lineSequence().forEach { appendLogLine(it) }
            refreshHardwareInfo()
            _uiState.update { it.copy(runningTask = null) }
            if (res.isSuccess) {
                _events.emit(OptimizeUiEvent.TaskCompleted)
            } else {
                _events.emit(OptimizeUiEvent.TaskWarning(out))
            }
        }
    }

    fun cancelRunningTask() {
        activeTaskJob?.cancel()
        activeTaskJob = null
    }

    fun clearLog() {
        _uiState.update { it.copy(logLines = emptyList()) }
    }

    private fun appendLogLine(line: String) {
        if (line.isBlank()) return
        _uiState.update { state ->
            val updated = (state.logLines + line).takeLast(MAX_LOG_LINES)
            state.copy(logLines = updated)
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OptimizeViewModel(OptimizeRepository(context.applicationContext)) as T
        }
    }

    companion object {
        private const val MAX_LOG_LINES = 250
    }
}
