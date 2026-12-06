package com.forgis.ironhabits.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import com.forgis.ironhabits.MainActivity
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.impulse.DailyImpulseCount
import com.forgis.ironhabits.domain.impulse.ImpulseDirection
import com.forgis.ironhabits.domain.impulse.ImpulsePolarity
import com.forgis.ironhabits.domain.impulse.ImpulseScoreEngine
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.theme.SemanticColors
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest

internal data class ImpulseWidgetItem(
    val id: Long,
    val name: String,
    val polarity: ImpulsePolarity,
    val today: DailyImpulseCount,
    val score: Double,
)

/** Compact list of selected impulse habits with `+` / `−` buttons that work from the home screen. */
class ImpulseWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val deps = context.widgetDeps()
        deps.rollover().closePendingDays()
        val items = observeItems(deps)
        val initial = items.first()
        val title = context.getString(R.string.tab_impulses)
        val empty = context.getString(R.string.widget_impulses_empty)
        val todayLabel = context.getString(R.string.widget_today)
        provideContent {
            // Collected inside the composition so taps and in-app changes redraw a live session,
            // and the selection is read from Glance state so reconfiguring takes effect at once.
            val all by items.collectAsState(initial)
            val selected = WidgetSelection.decode(currentState(WidgetSelection.KEY))
            val shown = WidgetSelection.resolve(all, selected, MAX_ITEMS) { it.id }.take(MAX_ITEMS)
            WidgetFrame(title, actionStartActivity<MainActivity>()) {
                if (shown.isEmpty()) {
                    WidgetMessage(empty)
                } else {
                    Column {
                        shown.forEachIndexed { index, item ->
                            if (index > 0) Spacer(GlanceModifier.height(6.dp))
                            ImpulseRow(item, todayLabel)
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeItems(deps: WidgetEntryPoint): Flow<List<ImpulseWidgetItem>> =
        deps.dates().observeToday().flatMapLatest { today ->
            combine(
                deps.impulses().observeHabits(),
                deps.impulses().observeCountsBetween(today, today),
                deps.impulses().observeLatestSnapshots(),
                deps.impulses().observeTapsOn(today),
            ) { habits, counts, snapshots, taps ->
                habits.map { habit ->
                    val count = counts[habit.id]?.get(today) ?: DailyImpulseCount.EMPTY
                    val score = ImpulseScoreEngine.currentScore(habit, today, snapshots[habit.id], taps[habit.id].orEmpty())
                    ImpulseWidgetItem(habit.id, habit.name, habit.polarity, count, score)
                }
            }
        }

    companion object {
        const val MAX_ITEMS = 4
    }
}

@Composable
private fun ImpulseRow(item: ImpulseWidgetItem, todayLabel: String) {
    val scoreColor = SemanticColors.scoreColor(item.score)
    Row(verticalAlignment = Alignment.CenterVertically, modifier = GlanceModifier.fillMaxWidth()) {
        WidgetButton(
            label = "−",
            color = scoreColor,
            action = tap(item.id, ImpulseDirection.NEGATIVE).takeIf { item.polarity != ImpulsePolarity.POSITIVE_ONLY },
            contentDescription = "${item.name} \u22121",
        )
        Spacer(GlanceModifier.width(10.dp))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(item.name, style = WidgetStyle.primary, maxLines = 1)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.size(8.dp).cornerRadius(4.dp).background(scoreColor)) {}
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    "${Formats.signedScore(item.score)} · $todayLabel +${item.today.positive} −${item.today.negative}",
                    style = WidgetStyle.secondary,
                    maxLines = 1,
                )
            }
        }
        Spacer(GlanceModifier.width(10.dp))
        WidgetButton(
            label = "+",
            color = scoreColor,
            action = tap(item.id, ImpulseDirection.POSITIVE).takeIf { item.polarity != ImpulsePolarity.NEGATIVE_ONLY },
            contentDescription = "${item.name} +1",
        )
    }
}

private fun tap(habitId: Long, direction: ImpulseDirection) = actionRunCallback<ImpulseTapCallback>(
    actionParametersOf(ImpulseTapCallback.HABIT to habitId, ImpulseTapCallback.DIRECTION to direction.name),
)

/** Records the tap; live widget sessions redraw from the database flow, the rest are refreshed. */
class ImpulseTapCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val habitId = parameters[HABIT] ?: return
        val direction = ImpulseDirection.entries.firstOrNull { it.name == parameters[DIRECTION] } ?: return
        val deps = context.widgetDeps()
        deps.impulses().getHabit(habitId) ?: return
        deps.rollover().closePendingDays()
        deps.impulses().recordTap(habitId, direction)
        deps.refresher().refreshAll()
    }

    companion object {
        val HABIT = ActionParameters.Key<Long>("habit_id")
        val DIRECTION = ActionParameters.Key<String>("direction")
    }
}

class ImpulseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ImpulseWidget()
}
