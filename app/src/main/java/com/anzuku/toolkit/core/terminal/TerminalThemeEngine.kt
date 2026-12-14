package com.anzuku.toolkit.core.terminal

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import com.anzuku.toolkit.domain.model.TerminalColorTheme
import com.anzuku.toolkit.domain.model.TerminalFontOption
import com.termux.terminal.TerminalColors
import com.termux.terminal.TerminalSession
import java.util.Properties

/**
 * Maps Anzuku's 5 terminal color palettes and 3 monospace font choices onto Termux's
 * [TerminalColors] and [com.termux.view.TerminalView].
 */
object TerminalThemeEngine {

    fun resolveBackgroundColor(
        theme: TerminalColorTheme,
        dynamicScheme: ColorScheme
    ): Color = when (theme) {
        TerminalColorTheme.MATERIAL_YOU -> dynamicScheme.surfaceContainerLowest
        TerminalColorTheme.DRACULA -> Color(0xFF282A36)
        TerminalColorTheme.ONE_DARK -> Color(0xFF282C34)
        TerminalColorTheme.SOLARIZED -> Color(0xFF002B36)
        TerminalColorTheme.AMOLED_BLACK -> Color(0xFF000000)
    }

    fun applyColorTheme(
        theme: TerminalColorTheme,
        dynamicScheme: ColorScheme,
        session: TerminalSession?
    ) {
        val props = buildColorProperties(theme, dynamicScheme)
        TerminalColors.COLOR_SCHEME.updateWith(props)
        runCatching {
            session?.emulator?.mColors?.reset()
        }
    }

    fun buildColorProperties(
        theme: TerminalColorTheme,
        dynamicScheme: ColorScheme
    ): Properties {
        val props = Properties()
        when (theme) {
            TerminalColorTheme.MATERIAL_YOU -> {
                val bg = dynamicScheme.surfaceContainerLowest
                val fg = dynamicScheme.onSurface
                val cursor = dynamicScheme.primary
                val isDarkBg = bg.luminance() < 0.5f

                props["background"] = bg.toHexRgb()
                props["foreground"] = fg.toHexRgb()
                props["cursor"] = cursor.toHexRgb()
                if (isDarkBg) {
                    setPalette(
                        props,
                        "#1C1E26", "#F28B82", "#81C995", "#FDD663",
                        "#8AB4F8", "#C58AF9", "#78D9EC", "#E2E2E9",
                        "#5F6368", "#F6AEA9", "#A8DAB5", "#FDE293",
                        "#AECBFA", "#D7AEFB", "#A1E4F2", "#FFFFFF"
                    )
                } else {
                    setPalette(
                        props,
                        "#202124", "#C5221F", "#137333", "#B06000",
                        "#1A73E8", "#8430CE", "#007B83", "#E8EAED",
                        "#5F6368", "#EA4335", "#34A853", "#F9AB00",
                        "#4285F4", "#A142F4", "#24C1E0", "#FFFFFF"
                    )
                }
            }

            TerminalColorTheme.DRACULA -> {
                props["background"] = "#282A36"
                props["foreground"] = "#F8F8F2"
                props["cursor"] = "#FF79C6"
                setPalette(
                    props,
                    "#21222C", "#FF5555", "#50FA7B", "#F1FA8C",
                    "#BD93F9", "#FF79C6", "#8BE9FD", "#F8F8F2",
                    "#6272A4", "#FF6E6E", "#69FF94", "#FFFFA5",
                    "#D6ACFF", "#FF92DF", "#A4FFFF", "#FFFFFF"
                )
            }

            TerminalColorTheme.ONE_DARK -> {
                props["background"] = "#282C34"
                props["foreground"] = "#ABB2BF"
                props["cursor"] = "#528BFF"
                setPalette(
                    props,
                    "#1E2127", "#E06C75", "#98C379", "#E5C07B",
                    "#61AFEF", "#C678DD", "#56B6C2", "#ABB2BF",
                    "#5C6370", "#E06C75", "#98C379", "#E5C07B",
                    "#61AFEF", "#C678DD", "#56B6C2", "#FFFFFF"
                )
            }

            TerminalColorTheme.SOLARIZED -> {
                props["background"] = "#002B36"
                props["foreground"] = "#93A1A1"
                props["cursor"] = "#2AA198"
                setPalette(
                    props,
                    "#073642", "#DC322F", "#859900", "#B58900",
                    "#268BD2", "#D33682", "#2AA198", "#EEE8D5",
                    "#586E75", "#CB4B16", "#586E75", "#657B83",
                    "#839496", "#6C71C4", "#93A1A1", "#FDF6E3"
                )
            }

            TerminalColorTheme.AMOLED_BLACK -> {
                props["background"] = "#000000"
                props["foreground"] = "#EDEDED"
                props["cursor"] = "#8AB4F8"
                setPalette(
                    props,
                    "#121212", "#FF6B6B", "#6BCB77", "#FFD93D",
                    "#4D96FF", "#C77DFF", "#4CC9F0", "#DCDCDC",
                    "#666666", "#FF8787", "#8CE99A", "#FFE066",
                    "#74C0FC", "#DA77F2", "#66D9E8", "#FFFFFF"
                )
            }
        }
        return props
    }

    @SuppressLint("DiscouragedApi")
    fun resolveMonospaceTypeface(
        context: Context,
        fontOption: TerminalFontOption
    ): Typeface {
        val candidateNames = when (fontOption) {
            TerminalFontOption.JETBRAINS_MONO -> listOf("jetbrains_mono_regular", "jetbrains_mono")
            TerminalFontOption.CASCADIA_CODE -> listOf("cascadia_code_regular", "cascadia_code")
            TerminalFontOption.ROBOTO_MONO -> listOf("roboto_mono_regular", "roboto_mono")
        }

        for (name in candidateNames) {
            val resId = context.resources.getIdentifier(name, "font", context.packageName)
            if (resId != 0) {
                val loaded = runCatching { ResourcesCompat.getFont(context, resId) }.getOrNull()
                if (loaded != null) return loaded
            }
        }

        return when (fontOption) {
            TerminalFontOption.JETBRAINS_MONO -> runCatching {
                Typeface.create("jetbrains-mono", Typeface.NORMAL)
            }.getOrDefault(Typeface.MONOSPACE)
            TerminalFontOption.CASCADIA_CODE -> runCatching {
                Typeface.create("cascadia-mono", Typeface.NORMAL)
            }.getOrDefault(Typeface.MONOSPACE)
            TerminalFontOption.ROBOTO_MONO -> runCatching {
                Typeface.create("roboto-mono", Typeface.NORMAL)
            }.getOrDefault(Typeface.MONOSPACE)
        }
    }

    private fun setPalette(props: Properties, vararg colors: String) {
        colors.forEachIndexed { index, hex ->
            props["color$index"] = hex
        }
    }

    private fun Color.toHexRgb(): String {
        return String.format("#%06X", 0xFFFFFF and toArgb())
    }
}
