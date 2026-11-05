package com.quickify.app.ui.common

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object AppLocale {
    private val supported = setOf("en", "zu", "af")

    fun apply(language: String?) {
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (needsChange(current, Locale.getDefault().language, language)) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(language))
        }
    }

    fun needsChange(appLocales: String, systemLanguage: String, requested: String?): Boolean {
        if (requested !in supported) return false
        val active = appLocales.substringBefore(',').substringBefore('-').ifEmpty { systemLanguage }
        return active != requested
    }
}
