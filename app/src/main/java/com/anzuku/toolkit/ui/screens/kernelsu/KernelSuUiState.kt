package com.anzuku.toolkit.ui.screens.kernelsu

import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.KernelSuModule
import com.anzuku.toolkit.domain.model.KernelSystemInfo
import com.anzuku.toolkit.domain.model.SuperuserApp

data class KernelSuUiState(
    val kernelInfo: KernelSystemInfo = KernelSystemInfo(),
    val modules: List<KernelSuModule> = emptyList(),
    val superuserApps: List<SuperuserApp> = emptyList(),
    val isLoading: Boolean = true,
    val busyModuleId: String? = null,
    val isInstallingZip: Boolean = false,
    val installLogResult: CommandResult? = null,
    val needsRebootHint: Boolean = false
)

sealed interface KernelSuUiEvent {
    data class ModuleToggled(val moduleName: String) : KernelSuUiEvent
    data class ActionFailed(val reason: String) : KernelSuUiEvent
}
