package com.forgis.ironhabits.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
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
import com.forgis.ironhabits.ui.format.Formats
import kotlinx.coroutines.flow.first
import java.time.Duration
import java.time.Instant

internal data class CounterWidgetItem(val name: String, val days: String, val detail: String)

/**
 * Selected counters with whole days elapsed. Days only change once a day, so the hourly
 * `updatePeriodMillis` refresh (plus in-app change sync) is plenty.
 */
class CounterWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val items = load(context, id)
        val title = context.getString(R.string.tab_counters)
        val empty = context.getString(R.string.widget_counters_empty)
        provideContent {
            WidgetFrame(title, actionStartActivity<MainActivity>()) {
                if (items.isEmpty()) {
                    WidgetMessage(empty)
                } else {
                    Column {
                        items.forEachIndexed { index, item ->
                            if (index > 0) Spacer(GlanceModifier.height(8.dp))
                            CounterRow(item)
                        }
                    }
                }
            }
        }
    }

    private suspend fun load(context: Context, id: GlanceId): List<CounterWidgetItem> {
        val deps = context.widgetDeps()
        val now = deps.time().now()
        val zone = deps.time().zone()
        val counters = WidgetSelection.resolve(
            deps.counters().observeCounters().first(), WidgetSelection.read(context, id), MAX_ITEMS,
        ) { it.id }.take(MAX_ITEMS)
        val res = context.resources
        return counters.map { counter ->
            val days = elapsedDays(counter.startedAt, now)
            val detail = if (counter.resettable) {
                val best = maxOf(counter.bestDurationMillis, Duration.between(counter.startedAt, now).toMillis()) / DAY_MILLIS
                res.getString(R.string.widget_counter_record, res.getQuantityString(R.plurals.days_count, best.toInt(), best.toInt()))
            } else {
                res.getString(R.string.widget_counter_since, Formats.LongDate.format(counter.startedAt.atZone(zone)))
            }
            CounterWidgetItem(counter.name, res.getQuantityString(R.plurals.days_count, days, days), detail)
        }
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
