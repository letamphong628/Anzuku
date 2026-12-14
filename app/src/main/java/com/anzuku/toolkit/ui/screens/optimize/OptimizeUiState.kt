package com.anzuku.toolkit.ui.screens.optimize

import com.anzuku.toolkit.domain.model.DeviceHardwareInfo
import com.anzuku.toolkit.domain.model.HardwareRecommendation
import com.anzuku.toolkit.domain.model.OptimizationProfile
import com.anzuku.toolkit.domain.model.OptimizeTaskType

data class OptimizeUiState(
    val hardwareInfo: DeviceHardwareInfo = DeviceHardwareInfo(),
    val recommendation: HardwareRecommendation? = null,
    val selectedProfile: OptimizationProfile = OptimizationProfile.BALANCED,
    val canExecutePrivilegedActions: Boolean = false,
    val isLoadingHardware: Boolean = true,
    val runningTask: OptimizeTaskType? = null,
    val progressFraction: Float? = null,
    val logLines: List<String> = emptyList()
)

sealed interface OptimizeUiEvent {
    data object TaskCompleted : OptimizeUiEvent
    data class TaskWarning(val detail: String) : OptimizeUiEvent
}
