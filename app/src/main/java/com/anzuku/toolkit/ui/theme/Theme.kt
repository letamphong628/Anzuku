package com.anzuku.toolkit.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.anzuku.toolkit.domain.model.AppThemeMode
import com.anzuku.toolkit.domain.model.ThemeSettings

val LocalIsAmoledTheme = compositionLocalOf { false }

@Composable
fun AnzukuTheme(
    themeSettings: ThemeSettings = ThemeSettings(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()

    val isAmoled = themeSettings.themeMode == AppThemeMode.AMOLED
    val isDark = when (themeSettings.themeMode) {
        AppThemeMode.SYSTEM -> systemDark
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK, AppThemeMode.AMOLED -> true
    }

    val useDynamicColor = themeSettings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val baseScheme = when {
        useDynamicColor && isDark -> dynamicDarkColorScheme(context)
        useDynamicColor && !isDark -> dynamicLightColorScheme(context)
        isDark -> AnzukuDarkColorScheme
        else -> AnzukuLightColorScheme
    }

    val colorScheme = if (isAmoled) baseScheme.toAmoledScheme() else baseScheme

    val googleSansFamily = remember(context.applicationContext) {
        resolveGoogleSansFontFamily(context)
    }
    val typography = remember(googleSansFamily) {
        createAnzukuTypography(googleSansFamily)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(LocalIsAmoledTheme provides isAmoled) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AnzukuShapes,
            content = content
        )
    }
}
