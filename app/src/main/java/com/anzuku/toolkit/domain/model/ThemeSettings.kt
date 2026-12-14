package com.anzuku.toolkit.domain.model

/**
 * Persisted user appearance preferences.
 */
data class ThemeSettings(
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val dynamicColor: Boolean = true
)
