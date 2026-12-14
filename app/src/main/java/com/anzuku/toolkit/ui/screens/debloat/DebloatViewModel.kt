package com.anzuku.toolkit.ui.screens.debloat

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.data.debloat.DebloatRepository
import com.anzuku.toolkit.domain.model.AppInstallState
import com.anzuku.toolkit.domain.model.DebloatAppItem
import com.anzuku.toolkit.domain.model.DebloatFilter
import com.anzuku.toolkit.domain.model.DebloatSafetyLevel
import com.anzuku.toolkit.domain.model.PrivilegeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class DebloatViewModel(
    private val repository: DebloatRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(DebloatUiState())
    val uiState: StateFlow<DebloatUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<DebloatUiEvent>()
    val events: SharedFlow<DebloatUiEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            AnzukuCore.activePrivilegeMode.collect { mode ->
                _uiState.update { it.copy(canExecutePrivilegedActions = mode != PrivilegeMode.NONE) }
            }
        }
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val loaded = repository.loadAllPackages()
            applyListAndFilters(loaded)
        }
    }

    fun updateSearchQuery(query: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(searchQuery = query) }
            val current = _uiState.value
            val filtered = filterItems(current.allApps, query, current.selectedFilter)
            _uiState.update { it.copy(filteredApps = filtered) }
        }
    }

    fun selectFilter(filter: DebloatFilter) {
        viewModelScope.launch {
            _uiState.update { it.copy(selectedFilter = filter) }
            val current = _uiState.value
            val filtered = filterItems(current.allApps, current.searchQuery, filter)
            _uiState.update { it.copy(filteredApps = filtered) }
        }
    }

    fun uninstallForUser(item: DebloatAppItem) {
        if (_uiState.value.busyPackageName != null || _uiState.value.isBatchRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyPackageName = item.packageName) }
            val res = repository.uninstallForUser(item.packageName)
            if (res.isSuccess) {
                val updated = repository.loadAllPackages()
                applyListAndFilters(updated)
                _events.emit(DebloatUiEvent.ActionSuccess(item.appName))
            } else {
                _events.emit(
                    DebloatUiEvent.ActionFailed(
                        appName = item.appName,
                        reason = res.combinedOutput.ifBlank { "exit ${res.exitCode}" }
                    )
                )
            }
            _uiState.update { it.copy(busyPackageName = null) }
        }
    }

    fun disablePackage(item: DebloatAppItem) {
        if (_uiState.value.busyPackageName != null || _uiState.value.isBatchRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyPackageName = item.packageName) }
            val res = repository.disablePackage(item.packageName)
            if (res.isSuccess) {
                val updated = repository.loadAllPackages()
                applyListAndFilters(updated)
                _events.emit(DebloatUiEvent.ActionSuccess(item.appName))
            } else {
                _events.emit(
                    DebloatUiEvent.ActionFailed(
                        appName = item.appName,
                        reason = res.combinedOutput.ifBlank { "exit ${res.exitCode}" }
                    )
                )
            }
            _uiState.update { it.copy(busyPackageName = null) }
        }
    }

    fun restorePackage(item: DebloatAppItem) {
        if (_uiState.value.busyPackageName != null || _uiState.value.isBatchRunning) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyPackageName = item.packageName) }
            val res = repository.restorePackage(
                packageName = item.packageName,
                wasUninstalled = item.installState == AppInstallState.UNINSTALLED_FOR_USER
            )
            if (res.isSuccess) {
                val updated = repository.loadAllPackages()
                applyListAndFilters(updated)
                _events.emit(DebloatUiEvent.ActionSuccess(item.appName))
            } else {
                _events.emit(
                    DebloatUiEvent.ActionFailed(
                        appName = item.appName,
                        reason = res.combinedOutput.ifBlank { "exit ${res.exitCode}" }
                    )
                )
            }
            _uiState.update { it.copy(busyPackageName = null) }
        }
    }

    fun hasExportableApps(): Boolean {
        return _uiState.value.allApps.any { it.installState != AppInstallState.ENABLED }
    }

    fun notifyNoExportableApps() {
        viewModelScope.launch {
            _events.emit(DebloatUiEvent.ExportEmpty)
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = repository.exportBackupToUri(uri, _uiState.value.allApps)
            result.onSuccess { count ->
                _events.emit(DebloatUiEvent.Exported(count))
            }.onFailure { err ->
                _events.emit(DebloatUiEvent.BackupError(err.message ?: err.javaClass.simpleName))
            }
        }
    }

    fun loadBackupPreview(uri: Uri) {
        viewModelScope.launch {
            val result = repository.parseBackupFromUri(uri)
            result.onSuccess { backup ->
                _uiState.update { it.copy(pendingBackupPreview = backup) }
            }.onFailure { err ->
                _events.emit(DebloatUiEvent.BackupError(err.message ?: err.javaClass.simpleName))
            }
        }
    }

    fun dismissBackupPreview() {
        _uiState.update { it.copy(pendingBackupPreview = null) }
    }

    fun restoreFromPreviewBackup() {
        val backup = _uiState.value.pendingBackupPreview ?: return
        _uiState.update { it.copy(pendingBackupPreview = null, isBatchRunning = true) }
        viewModelScope.launch {
            val (ok, fail) = repository.restoreBackup(backup)
            val updated = repository.loadAllPackages()
            applyListAndFilters(updated)
            _uiState.update { it.copy(isBatchRunning = false) }
            _events.emit(DebloatUiEvent.BatchCompleted(ok, fail))
        }
    }

    fun reapplyDebloatFromPreviewBackup() {
        val backup = _uiState.value.pendingBackupPreview ?: return
        _uiState.update { it.copy(pendingBackupPreview = null, isBatchRunning = true) }
        viewModelScope.launch {
            val (ok, fail) = repository.applyDebloatBackup(backup)
            val updated = repository.loadAllPackages()
            applyListAndFilters(updated)
            _uiState.update { it.copy(isBatchRunning = false) }
            _events.emit(DebloatUiEvent.BatchCompleted(ok, fail))
        }
    }

    private suspend fun applyListAndFilters(allItems: List<DebloatAppItem>) {
        val current = _uiState.value
        val counts = withContext(Dispatchers.Default) {
            mapOf(
                DebloatFilter.ALL to allItems.size,
                DebloatFilter.SYSTEM to allItems.count { it.isSystemApp },
                DebloatFilter.RECOMMENDED to allItems.count { it.safetyLevel == DebloatSafetyLevel.RECOMMENDED },
                DebloatFilter.CAUTION to allItems.count { it.safetyLevel == DebloatSafetyLevel.CAUTION },
                DebloatFilter.REMOVED_OR_DISABLED to allItems.count { it.installState != AppInstallState.ENABLED }
            )
        }
        val filtered = filterItems(allItems, current.searchQuery, current.selectedFilter)
        _uiState.update {
            it.copy(
                allApps = allItems,
                filteredApps = filtered,
                filterCounts = counts,
                isLoading = false
            )
        }
    }

    private suspend fun filterItems(
        items: List<DebloatAppItem>,
        query: String,
        filter: DebloatFilter
    ): List<DebloatAppItem> = withContext(Dispatchers.Default) {
        val normalizedQuery = query.trim().lowercase()
        items.filter { item ->
            val matchesFilter = when (filter) {
                DebloatFilter.ALL -> true
                DebloatFilter.SYSTEM -> item.isSystemApp
                DebloatFilter.RECOMMENDED -> item.safetyLevel == DebloatSafetyLevel.RECOMMENDED
                DebloatFilter.CAUTION -> item.safetyLevel == DebloatSafetyLevel.CAUTION
                DebloatFilter.REMOVED_OR_DISABLED -> item.installState != AppInstallState.ENABLED
            }
            if (!matchesFilter) return@filter false
            if (normalizedQuery.isEmpty()) return@filter true
            item.appName.lowercase().contains(normalizedQuery) ||
                item.packageName.lowercase().contains(normalizedQuery)
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DebloatViewModel(DebloatRepository(context.applicationContext)) as T
        }
    }
}
