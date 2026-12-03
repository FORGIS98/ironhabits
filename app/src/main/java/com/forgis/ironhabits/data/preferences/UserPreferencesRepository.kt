package com.forgis.ironhabits.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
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
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton

data class UserPreferences(
    val dayStart: LocalTime = LocalTime.MIDNIGHT,
    val hapticsEnabled: Boolean = true,
)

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

    suspend fun setDayStart(time: LocalTime) {
        dataStore.edit { it[KEY_DAY_START_MINUTE] = time.hour * 60 + time.minute }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_HAPTICS_ENABLED] = enabled }
    }

    private fun decode(prefs: Preferences): UserPreferences {
        val minute = (prefs[KEY_DAY_START_MINUTE] ?: 0).coerceIn(0, MINUTES_PER_DAY - 1)
        return UserPreferences(
            dayStart = LocalTime.of(minute / 60, minute % 60),
            hapticsEnabled = prefs[KEY_HAPTICS_ENABLED] ?: true,
        )
    }

    private companion object {
        const val MINUTES_PER_DAY = 24 * 60
        val KEY_DAY_START_MINUTE = intPreferencesKey("day_start_minute")
        val KEY_HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    }
}
