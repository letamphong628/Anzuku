package com.anzuku.toolkit.ui.main

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.anzuku.toolkit.core.shell.AnzukuCore
import com.anzuku.toolkit.data.preferences.ThemePreferencesRepository
import com.anzuku.toolkit.domain.model.AppThemeMode
import com.anzuku.toolkit.domain.model.PrivilegeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Coordinates global application shell state: theme settings and privilege-driven tab visibility.
 */
class MainViewModel(
    private val themeRepository: ThemePreferencesRepository
) : ViewModel() {

    private val isCheckingPrivilege = MutableStateFlow(true)

    val uiState: StateFlow<MainUiState> = combine(
        themeRepository.themeSettingsFlow,
        AnzukuCore.rootDetector.rootInfo,
        AnzukuCore.shizukuManager.shizukuInfo,
        isCheckingPrivilege,
        themeRepository.hasAcceptedTosFlow
    ) { themeSettings, rootInfo, shizukuInfo, checking, tosAccepted ->
        val mode = when {
            rootInfo.hasRoot -> rootInfo.privilegeMode
            shizukuInfo.isReady -> PrivilegeMode.SHIZUKU
            else -> PrivilegeMode.NONE
        }
        MainUiState(
            themeSettings = themeSettings,
            privilegeMode = mode,
            isCheckingPrivilege = checking,
            tosState = if (tosAccepted) TosAcceptanceState.ACCEPTED else TosAcceptanceState.REQUIRED
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = MainUiState()
    )

    init {
        refreshPrivileges()
    }

    fun refreshPrivileges() {
        viewModelScope.launch {
            isCheckingPrivilege.value = true
            runCatching {
                AnzukuCore.refreshAllPrivileges()
            }
            isCheckingPrivilege.value = false
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            themeRepository.setThemeMode(mode)
        }
    }

    fun acceptTermsOfService() {
        viewModelScope.launch {
            themeRepository.acceptTermsOfService()
        }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch {
            themeRepository.setDynamicColor(enabled)
        }
    }

    class Factory(private val context: Context) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val repository = ThemePreferencesRepository(context.applicationContext)
            return MainViewModel(repository) as T
        }
    }
}
