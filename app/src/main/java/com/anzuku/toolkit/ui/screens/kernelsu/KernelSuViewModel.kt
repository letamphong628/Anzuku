package com.anzuku.toolkit.ui.screens.kernelsu

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.data.kernelsu.KernelSuRepository
import com.anzuku.toolkit.domain.model.KernelSuModule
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

class KernelSuViewModel(
    private val repository: KernelSuRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(KernelSuUiState())
    val uiState: StateFlow<KernelSuUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<KernelSuUiEvent>()
    val events: SharedFlow<KernelSuUiEvent> = _events.asSharedFlow()

    init {
        loadAll(rescanPrivilege = false)
    }

    fun loadAll(rescanPrivilege: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            if (rescanPrivilege) {
                runCatching { AnzukuCore.refreshAllPrivileges() }
            }
            coroutineScope {
                val infoDeferred = async { repository.loadKernelSystemInfo() }
                val modulesDeferred = async { repository.loadModules() }
                val superuserDeferred = async { repository.loadSuperuserApps() }

                val info = infoDeferred.await()
                val modules = modulesDeferred.await()
                val superuser = superuserDeferred.await()

                _uiState.update { state ->
                    state.copy(
                        kernelInfo = info,
                        modules = modules,
                        superuserApps = superuser,
                        isLoading = false,
                        needsRebootHint = state.needsRebootHint ||
                            modules.any { it.isMarkedForRemoval || it.isUpdatedPendingReboot }
                    )
                }
            }
        }
    }

    fun toggleModule(module: KernelSuModule, enabled: Boolean) {
        if (_uiState.value.busyModuleId != null || _uiState.value.isInstallingZip) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyModuleId = module.id) }
            val result = repository.setModuleEnabled(module.id, enabled)
            if (result.isSuccess) {
                val updatedModules = repository.loadModules()
                _uiState.update {
                    it.copy(
                        modules = updatedModules,
                        busyModuleId = null,
                        needsRebootHint = true
                    )
                }
                _events.emit(KernelSuUiEvent.ModuleToggled(module.name))
            } else {
                _uiState.update { it.copy(busyModuleId = null) }
                _events.emit(
                    KernelSuUiEvent.ActionFailed(
                        result.combinedOutput.ifBlank { "exit ${result.exitCode}" }
                    )
                )
            }
        }
    }

    fun toggleModuleRemoval(module: KernelSuModule) {
        if (_uiState.value.busyModuleId != null || _uiState.value.isInstallingZip) return
        viewModelScope.launch {
            _uiState.update { it.copy(busyModuleId = module.id) }
            val markRemove = !module.isMarkedForRemoval
            val result = repository.setModuleMarkedForRemoval(module.id, markRemove)
            if (result.isSuccess) {
                val updatedModules = repository.loadModules()
                _uiState.update {
                    it.copy(
                        modules = updatedModules,
                        busyModuleId = null,
                        needsRebootHint = true
                    )
                }
                _events.emit(KernelSuUiEvent.ModuleToggled(module.name))
            } else {
                _uiState.update { it.copy(busyModuleId = null) }
                _events.emit(
                    KernelSuUiEvent.ActionFailed(
                        result.combinedOutput.ifBlank { "exit ${result.exitCode}" }
                    )
                )
            }
        }
    }

    fun installModuleZip(uri: Uri) {
        if (_uiState.value.isInstallingZip) return
        viewModelScope.launch {
            _uiState.update { it.copy(isInstallingZip = true) }
            val result = repository.installModuleZip(uri, _uiState.value.kernelInfo.ksudPath)
            val updatedModules = if (result.isSuccess) repository.loadModules() else _uiState.value.modules
            _uiState.update { state ->
                state.copy(
                    modules = updatedModules,
                    isInstallingZip = false,
                    installLogResult = result,
                    needsRebootHint = state.needsRebootHint || result.isSuccess
                )
            }
        }
    }

    fun dismissInstallLog() {
        _uiState.update { it.copy(installLogResult = null) }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KernelSuViewModel(KernelSuRepository(context.applicationContext)) as T
        }
    }
}
