package com.anzuku.toolkit.ui.screens.advanced

import com.anzuku.toolkit.domain.model.AnimationScales
import com.anzuku.toolkit.domain.model.AppChoiceItem
import com.anzuku.toolkit.domain.model.AppOpEntry
import com.anzuku.toolkit.domain.model.CpuPolicyInfo
import com.anzuku.toolkit.domain.model.DisplayDensityInfo
import com.anzuku.toolkit.domain.model.DisplayResolutionInfo
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.GamingAction
import com.anzuku.toolkit.domain.model.GamingActionReport
import com.anzuku.toolkit.domain.model.GamingBoostState
import com.anzuku.toolkit.domain.model.RefreshRateInfo
import com.anzuku.toolkit.domain.model.ThemeSettings
import com.anzuku.toolkit.domain.model.ZramInfo

data class AdvancedUiState(
    val hasShizukuOrRoot: Boolean = false,
    val hasRootAccess: Boolean = false,
    val isLoading: Boolean = true,
    val isExecuting: Boolean = false,
    val densityInfo: DisplayDensityInfo = DisplayDensityInfo(),
    val animationScales: AnimationScales = AnimationScales(),
    val refreshRateInfo: RefreshRateInfo = RefreshRateInfo(),
    val appChoices: List<AppChoiceItem> = emptyList(),
    val selectedApp: AppChoiceItem? = null,
    val appOpsEntries: List<AppOpEntry> = emptyList(),
    val cpuPolicies: List<CpuPolicyInfo> = emptyList(),
    val zramInfo: ZramInfo = ZramInfo(),
    val propKeyInput: String = "",
    val propValueInput: String = "",
    val originalPropValues: Map<String, String> = emptyMap(),
    // Phase 6 additions
    val themeSettings: ThemeSettings = ThemeSettings(),
    val resolutionInfo: DisplayResolutionInfo = DisplayResolutionInfo(),
    val gamingState: GamingBoostState = GamingBoostState(),
    val gamingBackend: ExecutionBackend = ExecutionBackend.NORMAL,
    val gamingRunningAction: GamingAction? = null,
    val gamingReports: List<GamingActionReport> = emptyList(),
    val pendingGamingConfirm: PendingGamingConfirm? = null
)

/** Commands awaiting user confirmation before a Gaming profile runs. */
data class PendingGamingConfirm(
    val action: GamingAction,
    val commands: List<String>
)

sealed interface AdvancedUiEvent {
    data object Applied : AdvancedUiEvent
    data class Failed(val reason: String) : AdvancedUiEvent
}
