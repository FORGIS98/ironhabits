package com.forgis.ironhabits.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.lifecycle.lifecycleScope
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.counter.CounterRepository
import com.forgis.ironhabits.domain.impulse.ImpulseRepository
import com.forgis.ironhabits.ui.components.EditorScaffold
import com.forgis.ironhabits.ui.components.EmptyState
import com.forgis.ironhabits.ui.components.IronCard
import com.forgis.ironhabits.ui.haptics.Haptics
import com.forgis.ironhabits.ui.theme.IronHabitsTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

private data class WidgetOption(val id: Long, val name: String)

/** Lets the user choose which impulses / counters a widget shows (on placement or reconfigure). */
@AndroidEntryPoint
class WidgetConfigActivity : ComponentActivity() {

    @Inject lateinit var impulses: ImpulseRepository
    @Inject lateinit var counters: CounterRepository
    @Inject lateinit var haptics: Haptics

    private val appWidgetId by lazy {
        intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Backing out must not leave a half-configured widget behind.
        setResult(RESULT_CANCELED, resultIntent())
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return finish()
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        val isCounters = provider == CounterWidgetReceiver::class.java.name
        val max = if (isCounters) CounterWidget.MAX_ITEMS else ImpulseWidget.MAX_ITEMS

        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            IronHabitsTheme(haptics = haptics) {
                val loaded by produceState<Pair<List<WidgetOption>, List<Long>>?>(null) {
                    val glanceId = GlanceAppWidgetManager(this@WidgetConfigActivity).getGlanceIdBy(appWidgetId)
                    val all = if (isCounters) {
                        counters.observeCounters().first().map { WidgetOption(it.id, it.name) }
                    } else {
                        impulses.observeHabits().first().map { WidgetOption(it.id, it.name) }
                    }
                    val stored = WidgetSelection.read(this@WidgetConfigActivity, glanceId)
                        .filter { id -> all.any { it.id == id } }
                    value = all to stored.ifEmpty { all.take(max).map { it.id } }
                }
                loaded?.let { (options, initial) ->
                    ConfigContent(
                        title = stringResource(if (isCounters) R.string.widget_config_counters else R.string.widget_config_impulses),
                        options = options,
                        initial = initial,
                        max = max,
                        onClose = ::finish,
                        onSave = ::save,
                    )
                }
            }
        }
    }

    private fun save(ids: List<Long>) {
        lifecycleScope.launch {
            val manager = GlanceAppWidgetManager(this@WidgetConfigActivity)
            val glanceId = manager.getGlanceIdBy(appWidgetId)
            updateAppWidgetState(this@WidgetConfigActivity, glanceId) { it[WidgetSelection.KEY] = WidgetSelection.encode(ids) }
            ImpulseWidget().update(this@WidgetConfigActivity, glanceId)
            CounterWidget().update(this@WidgetConfigActivity, glanceId)
            setResult(RESULT_OK, resultIntent())
            finish()
        }
    }

    private fun resultIntent() = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
}

@Composable
private fun ConfigContent(
    title: String,
    options: List<WidgetOption>,
    initial: List<Long>,
    max: Int,
    onClose: () -> Unit,
    onSave: (List<Long>) -> Unit,
) {
    val selected = remember { mutableStateListOf<Long>().apply { addAll(initial) } }
    EditorScaffold(
        title = title,
        canSave = selected.isNotEmpty(),
        onClose = onClose,
        // Keep list order, not tap order.
        onSave = { onSave(options.map { it.id }.filter { it in selected }) },
    ) {
        if (options.isEmpty()) {
            EmptyState(
                icon = R.drawable.ic_add,
                title = stringResource(R.string.widget_config_empty_title),
                body = stringResource(R.string.widget_config_empty_body),
            )
            return@EditorScaffold
        }
        Text(
            stringResource(R.string.widget_config_hint, max),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IronCard(Modifier.fillMaxWidth()) {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    val checked = option.id in selected
                    val enabled = checked || selected.size < max
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .toggleable(value = checked, enabled = enabled, role = Role.Checkbox) { on ->
                                if (on) selected += option.id else selected -= option.id
                            }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                            enabled = enabled,
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            option.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }
    }
}

