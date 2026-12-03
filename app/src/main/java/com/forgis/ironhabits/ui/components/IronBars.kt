package com.forgis.ironhabits.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.R
import com.forgis.ironhabits.ui.navigation.TopLevelDestination
import com.forgis.ironhabits.ui.theme.IronHabitsTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IronTopBar(
    @StringRes title: Int,
    @StringRes addLabel: Int?,
    onAdd: () -> Unit,
    onSettings: () -> Unit,
) {
    TopAppBar(
        title = { Text(stringResource(title), style = MaterialTheme.typography.headlineMedium) },
        actions = {
            if (addLabel != null) {
                FilledTonalIconButton(onClick = onAdd) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = stringResource(addLabel))
                }
            }
            IconButton(onClick = onSettings) {
                Icon(
                    painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.action_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background,
            titleContentColor = MaterialTheme.colorScheme.onBackground,
        ),
    )
}

@Composable
fun IronBottomBar(
    selected: TopLevelDestination,
    onSelect: (TopLevelDestination) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column {
        HorizontalDivider(color = colors.outlineVariant)
        NavigationBar(containerColor = colors.surfaceContainerLow, tonalElevation = 0.dp) {
            TopLevelDestination.entries.forEach { tab ->
                NavigationBarItem(
                    selected = tab == selected,
                    onClick = { onSelect(tab) },
                    icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                    label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium) },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = colors.primary,
                        selectedTextColor = colors.onSurface,
                        indicatorColor = colors.primaryContainer,
                        unselectedIconColor = colors.onSurfaceVariant,
                        unselectedTextColor = colors.onSurfaceVariant,
                    ),
                )
            }
        }
    }
}

@Preview
@Composable
private fun BarsPreview() {
    IronHabitsTheme {
        Column {
            IronTopBar(R.string.tab_routines, R.string.action_add_routine, {}, {})
            IronBottomBar(TopLevelDestination.ROUTINES) {}
        }
    }
}
