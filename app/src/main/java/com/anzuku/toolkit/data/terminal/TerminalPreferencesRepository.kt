package com.anzuku.toolkit.data.terminal

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anzuku.toolkit.domain.model.QuickSnippet
import com.anzuku.toolkit.domain.model.TerminalColorTheme
import com.anzuku.toolkit.domain.model.TerminalFontOption
import com.anzuku.toolkit.domain.model.TerminalSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException
import java.util.UUID

private val Context.terminalDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "anzuku_terminal_prefs"
)

/**
 * Persists terminal appearance settings and user-customizable Quick Snippets in DataStore.
 */
class TerminalPreferencesRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val FONT_SIZE_SP = intPreferencesKey("font_size_sp")
        val FONT_OPTION = stringPreferencesKey("font_option")
        val SHOW_EXTRA_KEYS = booleanPreferencesKey("show_extra_keys")
        val SNIPPETS_JSON = stringPreferencesKey("snippets_json")
    }

    val settingsFlow: Flow<TerminalSettings> = context.terminalDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            val themeName = prefs[Keys.COLOR_THEME] ?: TerminalColorTheme.MATERIAL_YOU.name
            val theme = runCatching { TerminalColorTheme.valueOf(themeName) }
                .getOrDefault(TerminalColorTheme.MATERIAL_YOU)

            val fontName = prefs[Keys.FONT_OPTION] ?: TerminalFontOption.JETBRAINS_MONO.name
            val font = runCatching { TerminalFontOption.valueOf(fontName) }
                .getOrDefault(TerminalFontOption.JETBRAINS_MONO)

            val fontSize = (prefs[Keys.FONT_SIZE_SP] ?: 14).coerceIn(MIN_FONT_SP, MAX_FONT_SP)
            val showExtraKeys = prefs[Keys.SHOW_EXTRA_KEYS] ?: true

            TerminalSettings(
                colorTheme = theme,
                fontSizeSp = fontSize,
                fontOption = font,
                showExtraKeys = showExtraKeys
            )
        }

    val snippetsFlow: Flow<List<QuickSnippet>> = context.terminalDataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs ->
            val raw = prefs[Keys.SNIPPETS_JSON]
            if (raw == null) {
                defaultSnippets()
            } else {
                runCatching { json.decodeFromString<List<QuickSnippet>>(raw) }
                    .getOrDefault(defaultSnippets())
            }
        }

    suspend fun setColorTheme(theme: TerminalColorTheme) {
        context.terminalDataStore.edit { it[Keys.COLOR_THEME] = theme.name }
    }

    suspend fun setFontSizeSp(sizeSp: Int) {
        context.terminalDataStore.edit { it[Keys.FONT_SIZE_SP] = sizeSp.coerceIn(MIN_FONT_SP, MAX_FONT_SP) }
    }

    suspend fun setFontOption(fontOption: TerminalFontOption) {
        context.terminalDataStore.edit { it[Keys.FONT_OPTION] = fontOption.name }
    }

    suspend fun setShowExtraKeys(enabled: Boolean) {
        context.terminalDataStore.edit { it[Keys.SHOW_EXTRA_KEYS] = enabled }
    }

    suspend fun addSnippet(title: String, command: String) {
        val cleanTitle = title.trim()
        val cleanCmd = command.trim()
        if (cleanTitle.isEmpty() || cleanCmd.isEmpty()) return

        context.terminalDataStore.edit { prefs ->
            val current = decodeOrDefaults(prefs[Keys.SNIPPETS_JSON])
            val updated = current + QuickSnippet(
                id = UUID.randomUUID().toString(),
                title = cleanTitle,
                command = cleanCmd
            )
            prefs[Keys.SNIPPETS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun updateSnippet(id: String, title: String, command: String) {
        val cleanTitle = title.trim()
        val cleanCmd = command.trim()
        if (cleanTitle.isEmpty() || cleanCmd.isEmpty()) return

        context.terminalDataStore.edit { prefs ->
            val current = decodeOrDefaults(prefs[Keys.SNIPPETS_JSON])
            val updated = current.map { item ->
                if (item.id == id) item.copy(title = cleanTitle, command = cleanCmd) else item
            }
            prefs[Keys.SNIPPETS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun deleteSnippet(id: String) {
        context.terminalDataStore.edit { prefs ->
            val current = decodeOrDefaults(prefs[Keys.SNIPPETS_JSON])
            val updated = current.filterNot { it.id == id }
            prefs[Keys.SNIPPETS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun resetDefaultSnippets() {
        context.terminalDataStore.edit { prefs ->
            prefs[Keys.SNIPPETS_JSON] = json.encodeToString(defaultSnippets())
        }
    }

    private fun decodeOrDefaults(raw: String?): List<QuickSnippet> {
        if (raw == null) return defaultSnippets()
        return runCatching { json.decodeFromString<List<QuickSnippet>>(raw) }
            .getOrDefault(defaultSnippets())
    }

    companion object {
        const val MIN_FONT_SP = 10
        const val MAX_FONT_SP = 26

        fun defaultSnippets(): List<QuickSnippet> = listOf(
            QuickSnippet("def_pkg", "List Packages", "pm list packages"),
            QuickSnippet("def_dpi", "Reset Display DPI", "wm density reset"),
            QuickSnippet("def_prop", "Android Version", "getprop ro.build.version.release"),
            QuickSnippet("def_top", "Top Processes", "top -n 1 -b | head -n 25"),
            QuickSnippet("def_id", "UID & Kernel Info", "id && uname -a"),
            QuickSnippet("def_df", "Storage Usage", "df -h /data")
        )
    }
}
