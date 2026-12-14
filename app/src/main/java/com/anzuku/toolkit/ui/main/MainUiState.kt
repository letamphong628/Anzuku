package com.anzuku.toolkit.ui.main

import com.anzuku.toolkit.domain.model.PrivilegeMode
import com.anzuku.toolkit.domain.model.ThemeSettings

/** First-launch Terms of Service gate state. */
enum class TosAcceptanceState { LOADING, REQUIRED, ACCEPTED }

data class MainUiState(
    val themeSettings: ThemeSettings = ThemeSettings(),
    val privilegeMode: PrivilegeMode = PrivilegeMode.NONE,
    val isCheckingPrivilege: Boolean = true,
    val tosState: TosAcceptanceState = TosAcceptanceState.LOADING
) {
    val isKernelSuVisible: Boolean
        get() = privilegeMode.hasRootAccess
}
