package com.anzuku.toolkit.ui.screens.terminal

import com.anzuku.toolkit.core.terminal.TermuxIntegrationHelper
import com.anzuku.toolkit.domain.model.QuickSnippet
import com.anzuku.toolkit.domain.model.TerminalSettings
import com.anzuku.toolkit.domain.model.TerminalShellMode

data class TerminalUiState(
    val shellMode: TerminalShellMode = TerminalShellMode.NORMAL,
    val settings: TerminalSettings = TerminalSettings(),
    val snippets: List<QuickSnippet> = emptyList(),
    val hasRootAccess: Boolean = false,
    val isShizukuReady: Boolean = false,
    val isTermuxInstalled: Boolean = false,
    val isSessionRunning: Boolean = true,
    val ctrlArmed: Boolean = false,
    val altArmed: Boolean = false,
    val sessionGeneration: Int = 0
)

sealed interface TerminalUiEvent {
    data class ModeUnavailable(val mode: TerminalShellMode) : TerminalUiEvent
    data class SessionRestarted(val mode: TerminalShellMode) : TerminalUiEvent
    data object CopiedToClipboard : TerminalUiEvent
    data class TermuxOutcome(val outcome: TermuxIntegrationHelper.TermuxRunOutcome) : TerminalUiEvent
}
