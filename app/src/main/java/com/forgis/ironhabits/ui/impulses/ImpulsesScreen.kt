package com.forgis.ironhabits.ui.impulses

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.forgis.ironhabits.R
import com.forgis.ironhabits.ui.components.EmptyState

@Composable
fun ImpulsesScreen(modifier: Modifier = Modifier) {
    EmptyState(
        icon = R.drawable.ic_bolt,
        title = stringResource(R.string.impulses_empty_title),
        body = stringResource(R.string.impulses_empty_body),
        modifier = modifier,
    )
}
