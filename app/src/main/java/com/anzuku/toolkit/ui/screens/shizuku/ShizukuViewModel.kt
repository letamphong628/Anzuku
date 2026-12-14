package com.anzuku.toolkit.ui.screens.shizuku

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.ExecutionBackend
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel for Tab 1 (Shizuku): observes Shizuku + Root status, triggers permission requests,
 * and exercises the unified [com.anzuku.toolkit.core.shell.CommandExecutor].
 */
class ShizukuViewModel : ViewModel() {

    private data class ActionState(
        val isRefreshing: Boolean = false,
        val isTestingCommand: Boolean = false,
        val lastTestResult: CommandResult? = null
    )

    private val actionState = MutableStateFlow(ActionState())

    val uiState: StateFlow<ShizukuUiState> = combine(
        AnzukuCore.shizukuManager.shizukuInfo,
        AnzukuCore.rootDetector.rootInfo,
        actionState
    ) { shizukuInfo, rootInfo, action ->
        val activeBackend = when {
            rootInfo.hasRoot -> ExecutionBackend.ROOT
            shizukuInfo.isReady -> ExecutionBackend.SHIZUKU
            else -> ExecutionBackend.NORMAL
        }
        ShizukuUiState(
            shizukuInfo = shizukuInfo,
            rootInfo = rootInfo,
            activeBackend = activeBackend,
            isRefreshing = action.isRefreshing,
            isTestingCommand = action.isTestingCommand,
            lastTestResult = action.lastTestResult
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ShizukuUiState()
    )

    fun refreshStatus() {
        if (actionState.value.isRefreshing) return
        viewModelScope.launch {
            actionState.value = actionState.value.copy(isRefreshing = true)
            runCatching {
                AnzukuCore.refreshAllPrivileges()
                if (AnzukuCore.shizukuManager.shizukuInfo.value.isReady) {
                    AnzukuCore.shizukuManager.getOrBindShellService()
                }
            }
            actionState.value = actionState.value.copy(isRefreshing = false)
        }
    }

    fun requestShizukuPermission(): Boolean {
        return AnzukuCore.shizukuManager.requestPermission()
    }

    fun runShellSelfTest() {
        if (actionState.value.isTestingCommand) return
        viewModelScope.launch {
            actionState.value = actionState.value.copy(isTestingCommand = true)
            val result = AnzukuCore.commandExecutor.execute(
                command = "id && uname -rs",
                timeoutMs = 10_000L
            )
            actionState.value = actionState.value.copy(
                isTestingCommand = false,
                lastTestResult = result
            )
        }
    }
}
