package com.forgis.ironhabits.data.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val SETTINGS_DATASTORE_NAME = "settings"

internal val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = SETTINGS_DATASTORE_NAME
)

data class GlobalReminderSettings(
    val isEnabled: Boolean = false,
    val hour: Int = 20,
    val minute: Int = 0
)

data class AppSettings(
    val cutoffMinutes: Int = DEFAULT_CUTOFF_MINUTES,
    val globalReminder: GlobalReminderSettings = GlobalReminderSettings()
)

class SettingsDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    val settings: Flow<AppSettings> = dataStore.data.map { preferences ->
        AppSettings(
            cutoffMinutes = preferences[CUTOFF_MINUTES] ?: DEFAULT_CUTOFF_MINUTES,
            globalReminder = GlobalReminderSettings(
                isEnabled = preferences[GLOBAL_REMINDER_ENABLED] ?: false,
                hour = preferences[GLOBAL_REMINDER_HOUR] ?: DEFAULT_REMINDER_HOUR,
                minute = preferences[GLOBAL_REMINDER_MINUTE] ?: DEFAULT_REMINDER_MINUTE
            )
        )
    }

    suspend fun setCutoffMinutes(minutes: Int) {
        require(minutes in 0..MAX_CUTOFF_MINUTES) {
            "cutoffMinutes must be between 0 and $MAX_CUTOFF_MINUTES"
        }
        dataStore.edit { preferences ->
            preferences[CUTOFF_MINUTES] = minutes
        }
    }

    suspend fun setGlobalReminder(settings: GlobalReminderSettings) {
        require(settings.hour in 0..23) { "Reminder hour must be between 0 and 23" }
        require(settings.minute in 0..59) { "Reminder minute must be between 0 and 59" }
        dataStore.edit { preferences ->
            preferences[GLOBAL_REMINDER_ENABLED] = settings.isEnabled
            preferences[GLOBAL_REMINDER_HOUR] = settings.hour
            preferences[GLOBAL_REMINDER_MINUTE] = settings.minute
        }
    }

    private companion object {
        val CUTOFF_MINUTES = intPreferencesKey("cutoff_minutes")
        val GLOBAL_REMINDER_ENABLED = booleanPreferencesKey("global_reminder_enabled")
        val GLOBAL_REMINDER_HOUR = intPreferencesKey("global_reminder_hour")
        val GLOBAL_REMINDER_MINUTE = intPreferencesKey("global_reminder_minute")

        const val DEFAULT_CUTOFF_MINUTES = 180
        const val MAX_CUTOFF_MINUTES = 1439
        const val DEFAULT_REMINDER_HOUR = 20
        const val DEFAULT_REMINDER_MINUTE = 0
    }
}

private const val DEFAULT_CUTOFF_MINUTES = 180
