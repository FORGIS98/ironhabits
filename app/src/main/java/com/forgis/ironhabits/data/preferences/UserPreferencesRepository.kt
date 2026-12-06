package com.forgis.ironhabits.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.forgis.ironhabits.di.ApplicationScope
import com.forgis.ironhabits.domain.time.DayStartSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

/** How often the SAF auto-backup runs. */
enum class AutoBackupInterval(val days: Long) { DAILY(1), WEEKLY(7) }

/** Result of the last automatic backup attempt. */
enum class AutoBackupResult { SUCCESS, FOLDER_UNAVAILABLE, WRITE_FAILED }

data class AutoBackupSettings(
    val enabled: Boolean = false,
    /** Persisted SAF tree URI (`content://...`), `null` until the user picks a folder. */
    val folderUri: String? = null,
    val interval: AutoBackupInterval = AutoBackupInterval.DAILY,
    val lastRunAt: Instant? = null,
    val lastResult: AutoBackupResult? = null,
)

data class UserPreferences(
    val dayStart: LocalTime = LocalTime.MIDNIGHT,
    val hapticsEnabled: Boolean = true,
    val checkInEnabled: Boolean = false,
    val checkInTime: LocalTime = DEFAULT_CHECK_IN,
    val autoBackup: AutoBackupSettings = AutoBackupSettings(),
) {
    companion object {
        val DEFAULT_CHECK_IN: LocalTime = LocalTime.of(21, 0)
    }
}

/** App-wide scalar settings backed by Preferences DataStore. */
@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @ApplicationScope scope: CoroutineScope,
) : DayStartSource {

    private val preferencesFlow = dataStore.data.map(::decode).distinctUntilChanged()

    /**
     * The day boundary must be correct from the very first `today()` call (rollover workers run
     * at process start), so the initial value is read synchronously once. It is a one-off read
     * of a tiny file when this singleton is first created.
     */
    val preferences: StateFlow<UserPreferences> = preferencesFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = runBlocking(Dispatchers.IO) { preferencesFlow.first() },
    )

    override val dayStart: StateFlow<LocalTime> = preferences
        .map { it.dayStart }
        .stateIn(scope, SharingStarted.Eagerly, preferences.value.dayStart)

    /** Fresh read, for workers and receivers that may run before the StateFlow catches up. */
    suspend fun current(): UserPreferences = preferencesFlow.first()

    suspend fun setDayStart(time: LocalTime) = edit { it[KEY_DAY_START_MINUTE] = time.toMinute() }

    suspend fun setHapticsEnabled(enabled: Boolean) = edit { it[KEY_HAPTICS_ENABLED] = enabled }

    suspend fun setCheckIn(enabled: Boolean, time: LocalTime) = edit {
        it[KEY_CHECK_IN_ENABLED] = enabled
        it[KEY_CHECK_IN_MINUTE] = time.toMinute()
    }

    suspend fun setAutoBackupFolder(uri: String?) = edit {
        if (uri == null) it.remove(KEY_BACKUP_FOLDER) else it[KEY_BACKUP_FOLDER] = uri
        it.remove(KEY_BACKUP_LAST_RESULT)
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) = edit { it[KEY_BACKUP_ENABLED] = enabled }

    suspend fun setAutoBackupInterval(interval: AutoBackupInterval) = edit { it[KEY_BACKUP_INTERVAL] = interval.name }

    suspend fun recordAutoBackup(at: Instant, result: AutoBackupResult) = edit {
        it[KEY_BACKUP_LAST_RUN] = at.toEpochMilli()
        it[KEY_BACKUP_LAST_RESULT] = result.name
    }

    /** Settings that travel inside a JSON backup (device-specific ones like the folder do not). */
    suspend fun restorePortable(dayStart: LocalTime, haptics: Boolean, checkInEnabled: Boolean, checkInTime: LocalTime) = edit {
        it[KEY_DAY_START_MINUTE] = dayStart.toMinute()
        it[KEY_HAPTICS_ENABLED] = haptics
        it[KEY_CHECK_IN_ENABLED] = checkInEnabled
        it[KEY_CHECK_IN_MINUTE] = checkInTime.toMinute()
    }

    /** Back to factory settings. */
    suspend fun clear() = edit { it.clear() }

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        dataStore.edit(block)
    }

    private fun decode(prefs: Preferences) = UserPreferences(
        dayStart = minuteToTime(prefs[KEY_DAY_START_MINUTE] ?: 0),
        hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
        checkInEnabled = prefs[KEY_CHECK_IN_ENABLED] ?: false,
        checkInTime = prefs[KEY_CHECK_IN_MINUTE]?.let(::minuteToTime) ?: UserPreferences.DEFAULT_CHECK_IN,
        autoBackup = AutoBackupSettings(
            enabled = prefs[KEY_BACKUP_ENABLED] ?: false,
            folderUri = prefs[KEY_BACKUP_FOLDER],
            interval = enumOrNull<AutoBackupInterval>(prefs[KEY_BACKUP_INTERVAL]) ?: AutoBackupInterval.DAILY,
            lastRunAt = prefs[KEY_BACKUP_LAST_RUN]?.let(Instant::ofEpochMilli),
            lastResult = enumOrNull<AutoBackupResult>(prefs[KEY_BACKUP_LAST_RESULT]),
        ),
    )

    private companion object {
        const val MINUTES_PER_DAY = 24 * 60
        val KEY_DAY_START_MINUTE = intPreferencesKey("day_start_minute")
        val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val KEY_CHECK_IN_ENABLED = booleanPreferencesKey("check_in_enabled")
        val KEY_CHECK_IN_MINUTE = intPreferencesKey("check_in_minute")
        val KEY_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val KEY_BACKUP_FOLDER = stringPreferencesKey("auto_backup_folder")
        val KEY_BACKUP_INTERVAL = stringPreferencesKey("auto_backup_interval")
        val KEY_BACKUP_LAST_RUN = longPreferencesKey("auto_backup_last_run")
        val KEY_BACKUP_LAST_RESULT = stringPreferencesKey("auto_backup_last_result")

        fun LocalTime.toMinute() = hour * 60 + minute

        fun minuteToTime(minute: Int): LocalTime {
            val m = minute.coerceIn(0, MINUTES_PER_DAY - 1)
            return LocalTime.of(m / 60, m % 60)
        }

        inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
            name?.let { n -> enumValues<E>().firstOrNull { it.name == n } }
    }
}
