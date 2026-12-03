package com.forgis.ironhabits

import android.app.Application
import android.app.LocaleManager
import android.os.LocaleList
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.forgis.ironhabits.di.ApplicationScope
import com.forgis.ironhabits.domain.reminder.ReminderScheduler
import com.forgis.ironhabits.notifications.NotificationChannels
import com.forgis.ironhabits.widget.WidgetSync
import com.forgis.ironhabits.work.BackgroundWork
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class IronHabitsApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var reminders: ReminderScheduler
    @Inject lateinit var backgroundWork: BackgroundWork
    @Inject lateinit var widgetSync: WidgetSync
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    /** WorkManager is initialised on demand with Hilt's factory (default initializer removed in the manifest). */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        pinSpanishLocale()
        NotificationChannels.register(this)
        widgetSync.start()
        scope.launch {
            // Alarms are wiped by "force stop" and app updates; re-arming is cheap and idempotent.
            reminders.rescheduleAll()
            backgroundWork.ensureScheduled()
        }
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
