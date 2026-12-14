package com.anzuku.toolkit.core.locale

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Supported application display languages with corresponding BCP-47 tags.
 */
enum class AppLanguage(
    val tag: String,
    val badgeLabel: String
) {
    VI(tag = "vi", badgeLabel = "VN"),
    EN(tag = "en", badgeLabel = "EN");

    fun next(): AppLanguage = when (this) {
        VI -> EN
        EN -> VI
    }
}

/**
 * Manages runtime bilingual switching (Vietnamese / English) via AppCompat per-app locales.
 */
object LocaleManager {

    fun getCurrentLanguage(context: Context): AppLanguage {
        val appLocales = AppCompatDelegate.getApplicationLocales()
        val activeLocale = if (!appLocales.isEmpty) {
            appLocales[0]
        } else {
            context.resources.configuration.locales[0]
        }
        return if (activeLocale?.language?.startsWith("vi", ignoreCase = true) == true) {
            AppLanguage.VI
        } else {
            AppLanguage.EN
        }
    }

    fun setLanguage(language: AppLanguage) {
        val localeList = LocaleListCompat.forLanguageTags(language.tag)
        AppCompatDelegate.setApplicationLocales(localeList)
    }

    fun toggleLanguage(context: Context): AppLanguage {
        val next = getCurrentLanguage(context).next()
        setLanguage(next)
        return next
    }
}
