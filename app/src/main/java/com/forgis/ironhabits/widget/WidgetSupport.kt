package com.forgis.ironhabits.widget

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.state.PreferencesGlanceStateDefinition
import com.forgis.ironhabits.di.ApplicationScope
import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRolloverUseCase
import com.forgis.ironhabits.domain.time.LogicalDateProvider
import com.forgis.ironhabits.domain.time.TimeSource
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetEntryPoint {
    fun impulses(): ImpulseRepository
    fun counters(): CounterRepository
    fun dates(): LogicalDateProvider
    fun time(): TimeSource
    fun rollover(): ImpulseRolloverUseCase
    fun refresher(): WidgetRefresher
}

internal fun Context.widgetDeps(): WidgetEntryPoint =
    EntryPointAccessors.fromApplication(applicationContext, WidgetEntryPoint::class.java)

/** Per-widget selection of items, stored in the widget's own Glance state. */
internal object WidgetSelection {
    val KEY = stringPreferencesKey("selected_ids")

    fun encode(ids: List<Long>): String = ids.joinToString(",")
    fun decode(value: String?): List<Long> = value?.split(',')?.mapNotNull { it.trim().toLongOrNull() }.orEmpty()

    suspend fun read(context: Context, id: GlanceId): List<Long> {
        val prefs: Preferences = getAppWidgetState(context, PreferencesGlanceStateDefinition, id)
        return decode(prefs[KEY])
    }

    /**
     * Items to show: the stored selection in list order, or the first [default] ones when nothing
     * was chosen (widgets can be placed without configuration) or the chosen items were deleted.
     */
    fun <T> resolve(all: List<T>, selected: List<Long>, default: Int, id: (T) -> Long): List<T> {
        val chosen = all.filter { id(it) in selected }
        return chosen.ifEmpty { all.take(default) }
    }
}

@Singleton
class WidgetRefresher @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun refreshAll() {
        ImpulseWidget().updateAll(context)
        CounterWidget().updateAll(context)
    }
}

/** While the process is alive, pushes data changes made in the app to the home-screen widgets. */
@Singleton
class WidgetSync @Inject constructor(
    private val impulses: ImpulseRepository,
    private val counters: CounterRepository,
    private val dates: LogicalDateProvider,
    private val refresher: WidgetRefresher,
    @ApplicationScope private val scope: CoroutineScope,
) {
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    fun start() {
        scope.launch {
            dates.observeToday()
                .flatMapLatest { today ->
                    combine(
                        impulses.observeHabits(),
                        impulses.observeCountsBetween(today, today),
                        impulses.observeLatestSnapshots(),
                        counters.observeCounters(),
                    ) { habits, counts, snapshots, list -> listOf(habits, counts, snapshots, list) }
                }
                .drop(1)
                .debounce(DEBOUNCE_MS)
                .collect { refresher.refreshAll() }
        }
    }

    private companion object {
        const val DEBOUNCE_MS = 400L
    }
}
