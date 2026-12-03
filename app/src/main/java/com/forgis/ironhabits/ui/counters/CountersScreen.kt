package com.forgis.ironhabits.ui.counters

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.forgis.ironhabits.R
import com.forgis.ironhabits.ui.components.EmptyState

@Composable
fun CountersScreen(modifier: Modifier = Modifier) {
    EmptyState(
        icon = R.drawable.ic_hourglass_empty,
        title = stringResource(R.string.counters_empty_title),
        body = stringResource(R.string.counters_empty_body),
        modifier = modifier,
    )
}
