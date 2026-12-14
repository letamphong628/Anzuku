package com.anzuku.toolkit.ui.screens.debloat

import com.anzuku.toolkit.domain.model.DebloatAppItem
import com.anzuku.toolkit.domain.model.DebloatBackupFile
import com.anzuku.toolkit.domain.model.DebloatFilter

data class DebloatUiState(
    val allApps: List<DebloatAppItem> = emptyList(),
    val filteredApps: List<DebloatAppItem> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: DebloatFilter = DebloatFilter.ALL,
    val filterCounts: Map<DebloatFilter, Int> = emptyMap(),
    val isLoading: Boolean = true,
    val busyPackageName: String? = null,
    val isBatchRunning: Boolean = false,
    val canExecutePrivilegedActions: Boolean = false,
    val pendingBackupPreview: DebloatBackupFile? = null
)

sealed interface DebloatUiEvent {
    data class Exported(val count: Int) : DebloatUiEvent
    data object ExportEmpty : DebloatUiEvent
    data class BackupError(val reason: String) : DebloatUiEvent
    data class ActionSuccess(val appName: String) : DebloatUiEvent
    data class ActionFailed(val appName: String, val reason: String) : DebloatUiEvent
    data class BatchCompleted(val succeeded: Int, val failed: Int) : DebloatUiEvent
}
