package com.anzuku.toolkit.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anzuku.toolkit.domain.model.AppThemeMode
import com.anzuku.toolkit.domain.model.ThemeSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.themeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "anzuku_theme_prefs"
)

/**
 * Persists and streams Material 3 theme mode and Dynamic Color settings via DataStore.
 */
class ThemePreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val TOS_ACCEPTED_VERSION = intPreferencesKey("tos_accepted_version")
    }

    /** Emits true once the user has accepted the current Terms of Service version. */
    val hasAcceptedTosFlow: Flow<Boolean> = context.themeDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> (prefs[Keys.TOS_ACCEPTED_VERSION] ?: 0) >= CURRENT_TOS_VERSION }

    suspend fun acceptTermsOfService() {
        context.themeDataStore.edit { prefs ->
            prefs[Keys.TOS_ACCEPTED_VERSION] = CURRENT_TOS_VERSION
        }
    }

    companion object {
        /** Bump this when the Terms of Service text changes materially. */
        const val CURRENT_TOS_VERSION = 1
    }

    val themeSettingsFlow: Flow<ThemeSettings> = context.themeDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val modeName = prefs[Keys.THEME_MODE] ?: AppThemeMode.SYSTEM.name
            val mode = runCatching { AppThemeMode.valueOf(modeName) }
                .getOrDefault(AppThemeMode.SYSTEM)
            val dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true
            ThemeSettings(
                themeMode = mode,
                dynamicColor = dynamicColor
            )
        }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.themeDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.themeDataStore.edit { prefs ->
            prefs[Keys.DYNAMIC_COLOR] = enabled
        }
    }
}
