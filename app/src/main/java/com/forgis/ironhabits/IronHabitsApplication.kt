package com.forgis.ironhabits

import android.app.Application
import android.app.LocaleManager
import android.os.LocaleList
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class IronHabitsApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        pinSpanishLocale()
    }

    /**
     * The UI is Spanish-only. Pinning the per-app locale makes framework widgets (date/time pickers,
     * plurals, month names) match the app strings regardless of the system language.
     */
    private fun pinSpanishLocale() {
        val localeManager = getSystemService(LocaleManager::class.java) ?: return
        if (localeManager.applicationLocales.isEmpty) {
            localeManager.applicationLocales = LocaleList.forLanguageTags(SPANISH_SPAIN)
        }
    }

    private companion object {
        const val SPANISH_SPAIN = "es-ES"
    }
}
