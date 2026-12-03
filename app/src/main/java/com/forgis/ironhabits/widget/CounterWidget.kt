package com.forgis.ironhabits.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.width
import androidx.glance.text.Text
import com.forgis.ironhabits.MainActivity
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.counter.Counter
import com.forgis.ironhabits.ui.format.Formats
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Duration
import java.time.Instant

internal data class CounterWidgetItem(val id: Long, val name: String, val days: String, val detail: String)

/**
 * Selected counters with whole days elapsed. Days only change once a day, so the hourly
 * `updatePeriodMillis` refresh (plus in-app change sync) is plenty.
 */
class CounterWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val deps = context.widgetDeps()
        val items = deps.counters().observeCounters().map { counters -> counters.map { it.toItem(context, deps) } }
        val initial = items.first()
        val title = context.getString(R.string.tab_counters)
        val empty = context.getString(R.string.widget_counters_empty)
        provideContent {
            val all by items.collectAsState(initial)
            val selected = WidgetSelection.decode(currentState(WidgetSelection.KEY))
            val shown = WidgetSelection.resolve(all, selected, MAX_ITEMS) { it.id }.take(MAX_ITEMS)
            WidgetFrame(title, actionStartActivity<MainActivity>()) {
                if (shown.isEmpty()) {
                    WidgetMessage(empty)
                } else {
                    Column {
                        shown.forEachIndexed { index, item ->
                            if (index > 0) Spacer(GlanceModifier.height(8.dp))
                            CounterRow(item)
                        }
                    }
                }
            }
        }
    }

    private fun Counter.toItem(context: Context, deps: WidgetEntryPoint): CounterWidgetItem {
        val now = deps.time().now()
        val res = context.resources
        val days = elapsedDays(startedAt, now)
        val detail = if (resettable) {
            val best = maxOf(bestDurationMillis, Duration.between(startedAt, now).toMillis()) / DAY_MILLIS
            res.getString(R.string.widget_counter_record, res.getQuantityString(R.plurals.days_count, best.toInt(), best.toInt()))
        } else {
            res.getString(R.string.widget_counter_since, Formats.LongDate.format(startedAt.atZone(deps.time().zone())))
        }
        return CounterWidgetItem(id, name, res.getQuantityString(R.plurals.days_count, days, days), detail)
    }

    companion object {
        const val MAX_ITEMS = 3
        private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

        fun elapsedDays(start: Instant, now: Instant): Int =
            Duration.between(start, now).toDays().coerceAtLeast(0).toInt()
    }
}

@Composable
private fun CounterRow(item: CounterWidgetItem) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
        Column(GlanceModifier.defaultWeight()) {
            Text(item.name, style = WidgetStyle.primary, maxLines = 1)
            Text(item.detail, style = WidgetStyle.secondary, maxLines = 1)
        }
        Spacer(GlanceModifier.width(8.dp))
        Text(item.days, style = WidgetStyle.big, maxLines = 1)
    }
}

class CounterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CounterWidget()
}
