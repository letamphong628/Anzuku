package com.anzuku.toolkit.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Google-inspired Material 3 Seed Palette (Google Blue #1A73E8)
val AnzukuBluePrimaryLight = Color(0xFF1A73E8)
val AnzukuOnPrimaryLight = Color(0xFFFFFFFF)
val AnzukuPrimaryContainerLight = Color(0xFFD3E3FD)
val AnzukuOnPrimaryContainerLight = Color(0xFF041E49)

val AnzukuSecondaryLight = Color(0xFF4F5D78)
val AnzukuOnSecondaryLight = Color(0xFFFFFFFF)
val AnzukuSecondaryContainerLight = Color(0xFFDCE4F7)
val AnzukuOnSecondaryContainerLight = Color(0xFF0E1B32)

val AnzukuTertiaryLight = Color(0xFF0B7A75)
val AnzukuOnTertiaryLight = Color(0xFFFFFFFF)
val AnzukuTertiaryContainerLight = Color(0xFFBDF2EE)
val AnzukuOnTertiaryContainerLight = Color(0xFF00201E)

val AnzukuErrorLight = Color(0xFFB3261E)
val AnzukuOnErrorLight = Color(0xFFFFFFFF)
val AnzukuErrorContainerLight = Color(0xFFF9DEDC)
val AnzukuOnErrorContainerLight = Color(0xFF410E0B)

val AnzukuBackgroundLight = Color(0xFFF8FAFE)
val AnzukuOnBackgroundLight = Color(0xFF1A1C20)
val AnzukuSurfaceLight = Color(0xFFF8FAFE)
val AnzukuOnSurfaceLight = Color(0xFF1A1C20)
val AnzukuSurfaceVariantLight = Color(0xFFE0E6F1)
val AnzukuOnSurfaceVariantLight = Color(0xFF43474E)
val AnzukuOutlineLight = Color(0xFF74777F)
val AnzukuOutlineVariantLight = Color(0xFFC4C7D0)

// Dark Palette
val AnzukuBluePrimaryDark = Color(0xFFA8C7FA)
val AnzukuOnPrimaryDark = Color(0xFF062E6F)
val AnzukuPrimaryContainerDark = Color(0xFF0842A0)
val AnzukuOnPrimaryContainerDark = Color(0xFFD3E3FD)

val AnzukuSecondaryDark = Color(0xFFBDC7DC)
val AnzukuOnSecondaryDark = Color(0xFF273141)
val AnzukuSecondaryContainerDark = Color(0xFF3D4758)
val AnzukuOnSecondaryContainerDark = Color(0xFFDCE4F7)

val AnzukuTertiaryDark = Color(0xFF7CD4CE)
val AnzukuOnTertiaryDark = Color(0xFF003734)
val AnzukuTertiaryContainerDark = Color(0xFF00504C)
val AnzukuOnTertiaryContainerDark = Color(0xFFBDF2EE)

val AnzukuErrorDark = Color(0xFFF2B8B5)
val AnzukuOnErrorDark = Color(0xFF601410)
val AnzukuErrorContainerDark = Color(0xFF8C1D18)
val AnzukuOnErrorContainerDark = Color(0xFFF9DEDC)

val AnzukuBackgroundDark = Color(0xFF111318)
val AnzukuOnBackgroundDark = Color(0xFFE2E2E9)
val AnzukuSurfaceDark = Color(0xFF111318)
val AnzukuOnSurfaceDark = Color(0xFFE2E2E9)
val AnzukuSurfaceVariantDark = Color(0xFF43474E)
val AnzukuOnSurfaceVariantDark = Color(0xFFC4C6D0)
val AnzukuOutlineDark = Color(0xFF8E9099)
val AnzukuOutlineVariantDark = Color(0xFF43474E)

// Semantic Privilege Status Colors
object AnzukuStatusColors {
    val RootLight = Color(0xFF1E8E3E)
    val RootDark = Color(0xFF81C995)
    val TempRootLight = Color(0xFFD56E0C)
    val TempRootDark = Color(0xFFFDD663)
    val ShizukuLight = Color(0xFF1A73E8)
    val ShizukuDark = Color(0xFF8AB4F8)
    val NoneLight = Color(0xFF6E747E)
    val NoneDark = Color(0xFF9AA0A6)
}

val AnzukuLightColorScheme: ColorScheme = lightColorScheme(
    primary = AnzukuBluePrimaryLight,
    onPrimary = AnzukuOnPrimaryLight,
    primaryContainer = AnzukuPrimaryContainerLight,
    onPrimaryContainer = AnzukuOnPrimaryContainerLight,
    secondary = AnzukuSecondaryLight,
    onSecondary = AnzukuOnSecondaryLight,
    secondaryContainer = AnzukuSecondaryContainerLight,
    onSecondaryContainer = AnzukuOnSecondaryContainerLight,
    tertiary = AnzukuTertiaryLight,
    onTertiary = AnzukuOnTertiaryLight,
    tertiaryContainer = AnzukuTertiaryContainerLight,
    onTertiaryContainer = AnzukuOnTertiaryContainerLight,
    error = AnzukuErrorLight,
    onError = AnzukuOnErrorLight,
    errorContainer = AnzukuErrorContainerLight,
    onErrorContainer = AnzukuOnErrorContainerLight,
    background = AnzukuBackgroundLight,
    onBackground = AnzukuOnBackgroundLight,
    surface = AnzukuSurfaceLight,
    onSurface = AnzukuOnSurfaceLight,
    surfaceVariant = AnzukuSurfaceVariantLight,
    onSurfaceVariant = AnzukuOnSurfaceVariantLight,
    outline = AnzukuOutlineLight,
    outlineVariant = AnzukuOutlineVariantLight,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F5FC),
    surfaceContainer = Color(0xFFECF0F9),
    surfaceContainerHigh = Color(0xFFE6EBF5),
    surfaceContainerHighest = Color(0xFFE0E5F0)
)

val AnzukuDarkColorScheme: ColorScheme = darkColorScheme(
    primary = AnzukuBluePrimaryDark,
    onPrimary = AnzukuOnPrimaryDark,
    primaryContainer = AnzukuPrimaryContainerDark,
    onPrimaryContainer = AnzukuOnPrimaryContainerDark,
    secondary = AnzukuSecondaryDark,
    onSecondary = AnzukuOnSecondaryDark,
    secondaryContainer = AnzukuSecondaryContainerDark,
    onSecondaryContainer = AnzukuOnSecondaryContainerDark,
    tertiary = AnzukuTertiaryDark,
    onTertiary = AnzukuOnTertiaryDark,
    tertiaryContainer = AnzukuTertiaryContainerDark,
    onTertiaryContainer = AnzukuOnTertiaryContainerDark,
    error = AnzukuErrorDark,
    onError = AnzukuOnErrorDark,
    errorContainer = AnzukuErrorContainerDark,
    onErrorContainer = AnzukuOnErrorContainerDark,
    background = AnzukuBackgroundDark,
    onBackground = AnzukuOnBackgroundDark,
    surface = AnzukuSurfaceDark,
    onSurface = AnzukuOnSurfaceDark,
    surfaceVariant = AnzukuSurfaceVariantDark,
    onSurfaceVariant = AnzukuOnSurfaceVariantDark,
    outline = AnzukuOutlineDark,
    outlineVariant = AnzukuOutlineVariantDark,
    surfaceContainerLowest = Color(0xFF0C0E13),
    surfaceContainerLow = Color(0xFF191C22),
    surfaceContainer = Color(0xFF1E2128),
    surfaceContainerHigh = Color(0xFF282B33),
    surfaceContainerHighest = Color(0xFF33363F)
)

/**
 * Converts any dark color scheme (static or Dynamic Color) into a pure-black AMOLED variant
 * while preserving subtle card hierarchy via elevated dark surface container tones.
 */
fun ColorScheme.toAmoledScheme(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0C10),
    surfaceContainer = Color(0xFF101319),
    surfaceContainerHigh = Color(0xFF171B23),
    surfaceContainerHighest = Color(0xFF20252F),
    outlineVariant = Color(0xFF2D323E)
)
