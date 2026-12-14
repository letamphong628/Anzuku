package com.anzuku.toolkit.domain.model

import kotlinx.serialization.Serializable

enum class TerminalShellMode {
    NORMAL,
    SHIZUKU,
    ROOT
}

enum class TerminalColorTheme {
    MATERIAL_YOU,
    DRACULA,
    ONE_DARK,
    SOLARIZED,
    AMOLED_BLACK
}

enum class TerminalFontOption {
    JETBRAINS_MONO,
    CASCADIA_CODE,
    ROBOTO_MONO
}

data class TerminalSettings(
    val colorTheme: TerminalColorTheme = TerminalColorTheme.MATERIAL_YOU,
    val fontSizeSp: Int = 14,
    val fontOption: TerminalFontOption = TerminalFontOption.JETBRAINS_MONO,
    val showExtraKeys: Boolean = true
)

@Serializable
data class QuickSnippet(
    val id: String,
    val title: String,
    val command: String
)
