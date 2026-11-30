package com.dentarune.player.ui.i18n

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

object SystemLocaleBridge {

    fun detectSystemLanguage(): AppLanguage {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val localeList = LocaleList.getDefault()
            for (i in 0 until localeList.size()) {
                val matched = matchLocaleToAppLanguage(localeList[i])
                if (matched != null) return matched
            }
        } else {
            @Suppress("DEPRECATION")
            val matched = matchLocaleToAppLanguage(Locale.getDefault())
            if (matched != null) return matched
        }
        return AppLanguage.EN
    }

    fun matchLocaleToAppLanguage(locale: Locale?): AppLanguage? {
        if (locale == null) return null
        val lang = locale.language.lowercase(Locale.ROOT)
        return when (lang) {
            "ru" -> AppLanguage.RU
            "en" -> AppLanguage.EN
            "zh" -> AppLanguage.ZH_TW
            "ja" -> AppLanguage.JA
            "de" -> AppLanguage.DE
            "es" -> AppLanguage.ES
            "fr" -> AppLanguage.FR
            "id", "in" -> AppLanguage.ID
            "it" -> AppLanguage.IT
            "pl" -> AppLanguage.PL
            "pt" -> AppLanguage.PT
            "ko" -> AppLanguage.KO
            else -> null
        }
    }

    fun getSystemPerAppLanguage(context: Context): AppLanguage? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val localeManager = context.getSystemService(LocaleManager::class.java) ?: return null
            val appLocales = localeManager.applicationLocales
            if (!appLocales.isEmpty) {
                for (i in 0 until appLocales.size()) {
                    val matched = matchLocaleToAppLanguage(appLocales[i])
                    if (matched != null) return matched
                }
            }
        } else {
            val compatLocales = AppCompatDelegate.getApplicationLocales()
            if (!compatLocales.isEmpty) {
                for (i in 0 until compatLocales.size()) {
                    val matched = matchLocaleToAppLanguage(compatLocales[i])
                    if (matched != null) return matched
                }
            }
        }
        return null
    }

    fun resolveCurrentLanguage(context: Context): AppLanguage {
        val prefs = context.getSharedPreferences("dentarune_settings_v2", Context.MODE_PRIVATE)
        val savedCode = prefs.getString("app_language_code", null)
        return if (!savedCode.isNullOrBlank()) {
            val resolved = AppLanguage.fromCode(savedCode)
            if (!savedCode.equals(resolved.code, ignoreCase = true)) {
                prefs.edit().putString("app_language_code", resolved.code).apply()
            }
            resolved
        } else {
            getSystemPerAppLanguage(context) ?: detectSystemLanguage()
        }
    }

    fun applySystemPerAppLanguage(context: Context, language: AppLanguage) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                val localeManager = context.getSystemService(LocaleManager::class.java)
                val targetList = LocaleList.forLanguageTags(language.code)
                if (localeManager != null && localeManager.applicationLocales != targetList) {
                    localeManager.applicationLocales = targetList
                }
            }
        } else {
            runCatching {
                val targetCompat = LocaleListCompat.forLanguageTags(language.code)
                if (AppCompatDelegate.getApplicationLocales() != targetCompat) {
                    AppCompatDelegate.setApplicationLocales(targetCompat)
                }
            }
        }
    }
}
