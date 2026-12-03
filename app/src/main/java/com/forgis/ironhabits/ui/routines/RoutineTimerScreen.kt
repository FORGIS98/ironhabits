package com.forgis.ironhabits.ui.routines

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.forgis.ironhabits.R
import com.forgis.ironhabits.domain.routine.CompletionEvaluator
import com.forgis.ironhabits.ui.components.ConfirmDialog
import com.forgis.ironhabits.ui.format.Formats
import com.forgis.ironhabits.ui.format.durationText
import com.forgis.ironhabits.ui.haptics.HapticEvent
import com.forgis.ironhabits.ui.haptics.LocalHaptics
import com.forgis.ironhabits.ui.theme.SemanticColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoutineTimerScreen(
    onDone: () -> Unit,
    viewModel: RoutineTimerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val haptics = LocalHaptics.current
    var confirmExit by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(viewModel) { viewModel.haptics.collect(haptics::perform) }
    LaunchedEffect(state.finished) { if (state.finished) onDone() }

    // Keep the display on while the stopwatch runs.
    val view = LocalView.current
    DisposableEffect(state.running) {
        view.keepScreenOn = state.running
        onDispose { view.keepScreenOn = false }
    }

    val requestExit = { if (state.sessionMillis >= 1_000) confirmExit = true else viewModel.discard() }
    BackHandler(enabled = !state.finished, onBack = requestExit)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(state.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = requestExit) {
                        Icon(painterResource(R.drawable.ic_close), stringResource(R.string.action_close))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        if (!state.loaded || state.missing) return@Scaffold
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
        ) {
            TimerDial(state)
            Spacer(Modifier.height(40.dp))
            FilledIconButton(
                onClick = {
                    haptics.perform(HapticEvent.SELECTION)
                    if (state.running) viewModel.pause() else viewModel.start()
                },
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(80.dp),
            ) {
                Icon(
                    painterResource(if (state.running) R.drawable.ic_pause else R.drawable.ic_play_arrow),
                    contentDescription = stringResource(if (state.running) R.string.timer_pause else R.string.timer_start),
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = viewModel::finish, enabled = state.sessionMillis >= 1_000) {
                Text(stringResource(R.string.timer_finish))
            }
        }
    }

    if (confirmExit) {
        ConfirmDialog(
            title = stringResource(R.string.timer_exit_title),
            body = stringResource(R.string.timer_exit_body, durationText(state.sessionMillis / 1000.0)),
            confirmLabel = stringResource(R.string.action_save),
            onConfirm = { confirmExit = false; viewModel.finish() },
            onDismiss = { confirmExit = false },
            extraContent = {
                TextButton(onClick = { confirmExit = false; viewModel.discard() }) {
                    Text(stringResource(R.string.action_discard), color = MaterialTheme.colorScheme.error)
                }
            },
        )
    }
}

@Composable
private fun TimerDial(state: TimerUiState) {
    val colors = MaterialTheme.colorScheme
    val ratio = state.ratio
    val reached = CompletionEvaluator.isCompleted(state.totalSeconds, state.targetSeconds)
    val arcColor by animateColorAsState(
        when {
            reached -> SemanticColors.Completed
            ratio > CompletionEvaluator.PARTIAL_THRESHOLD -> SemanticColors.Partial
            else -> colors.primary
        },
        label = "timerArc",
    )
    val sweep by animateFloatAsState((ratio.coerceIn(0.0, 1.0) * 360).toFloat(), label = "timerSweep")
    val track = colors.surfaceContainerHigh
    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(280.dp)) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, useCenter = false, style = stroke)
            drawArc(arcColor, -90f, sweep, useCenter = false, style = stroke)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                Formats.clock(state.sessionMillis / 1000),
                style = MaterialTheme.typography.displayLarge.copy(fontFeatureSettings = "tnum"),
            )
            Text(
                if (reached) {
                    stringResource(R.string.timer_target_reached)
                } else {
                    stringResource(R.string.timer_today_progress, durationText(state.totalSeconds), durationText(state.targetSeconds))
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (reached) SemanticColors.Completed else colors.onSurfaceVariant,
            )
        }
    }
}
