package com.forgis.ironhabits.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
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

/** App-wide scalar settings backed by Preferences DataStore. */
@Singleton
class UserPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
    @ApplicationScope scope: CoroutineScope,
) : DayStartSource {

    private val dayStartFlow = dataStore.data
        .map { prefs -> decodeDayStart(prefs[KEY_DAY_START_MINUTE]) }
        .distinctUntilChanged()

    /**
     * The day boundary must be correct from the very first `today()` call (rollover workers run
     * at process start), so the initial value is read synchronously once. It is a one-off read
     * of a tiny file when this singleton is first created.
     */
    override val dayStart: StateFlow<LocalTime> = dayStartFlow.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = runBlocking(Dispatchers.IO) { dayStartFlow.first() },
    )

    suspend fun setDayStart(time: LocalTime) {
        val minute = time.hour * 60 + time.minute
        dataStore.edit { it[KEY_DAY_START_MINUTE] = minute }
    }

    private fun decodeDayStart(minute: Int?): LocalTime {
        val m = (minute ?: 0).coerceIn(0, MINUTES_PER_DAY - 1)
        return LocalTime.of(m / 60, m % 60)
    }

    private companion object {
        const val MINUTES_PER_DAY = 24 * 60
        val KEY_DAY_START_MINUTE = intPreferencesKey("day_start_minute")
    }
}
