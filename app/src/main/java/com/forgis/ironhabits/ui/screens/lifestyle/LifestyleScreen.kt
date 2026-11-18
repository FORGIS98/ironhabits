package com.forgis.ironhabits.ui.screens.lifestyle

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.forgis.ironhabits.data.local.entity.LifestyleEntity
import com.forgis.ironhabits.domain.model.LifestyleWithTodayCount
import com.forgis.ironhabits.ui.util.resolveLifestyleCardColor
import com.forgis.ironhabits.ui.viewmodel.HabitUiState

@Composable
@OptIn(ExperimentalFoundationApi::class)
fun LifestyleScreen(
    state: HabitUiState,
    onSave: (LifestyleEntity?, String, String, () -> Unit) -> Unit,
    onCountChange: (Long, Int) -> Unit,
    onDelete: (LifestyleEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var editing by remember { mutableStateOf<LifestyleEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<LifestyleEntity?>(null) }
    val haptics = LocalHapticFeedback.current
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Estilo de Vida", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Pequeñas acciones, cada día", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { editing = null; showEditor = true }) {
                Icon(Icons.Default.Add, contentDescription = "Añadir estilo de vida")
            }
        }
        if (state.lifestyles.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(Icons.Default.Favorite, contentDescription = null, modifier = Modifier.size(42.dp))
                Spacer(Modifier.height(16.dp))
                Text("Sin estilos de vida aún", style = MaterialTheme.typography.titleMedium)
                Text("Toca + para crear tu primer estilo de vida", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.lifestyles, key = { it.id }) { lifestyle ->
                    val lifestyleWithCount = LifestyleWithTodayCount(lifestyle, state.lifestyleLogs.firstOrNull {
                        it.lifestyleId == lifestyle.id && it.logicalDate == state.today
                    }?.count ?: 0)
                    val count = lifestyleWithCount.todayCount
                    val color by animateColorAsState(resolveLifestyleCardColor(count), label = "lifestyle-color")
                    Card(
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onCountChange(lifestyle.id, 1)
                            },
                            onLongClick = { selected = lifestyle }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = color)
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(lifestyleIcon(lifestyle.iconName), null, modifier = Modifier.size(28.dp))
                            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(lifestyle.name, style = MaterialTheme.typography.titleMedium)
                                Text("Hoy · +$count", style = MaterialTheme.typography.bodySmall)
                            }
                            var menu by remember(lifestyle.id) { mutableStateOf(false) }
                            Box {
                                IconButton(onClick = { menu = true }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
                                }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Restar uno") },
                                        onClick = { onCountChange(lifestyle.id, -1); menu = false }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Editar") },
                                        leadingIcon = { Icon(Icons.Default.Edit, null) },
                                        onClick = {
                                            editing = lifestyle
                                            showEditor = true
                                            menu = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Eliminar") },
                                        leadingIcon = { Icon(Icons.Default.Delete, null) },
                                        onClick = { onDelete(lifestyle); menu = false }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        LifestyleEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false; editing = null },
            onSave = { item, name, icon ->
                onSave(item, name, icon) { showEditor = false; editing = null }
            }
        )
    }
    selected?.let { lifestyle ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text(lifestyle.name) },
            text = { Text("Puedes corregir el contador, editar o eliminar este elemento.") },
            confirmButton = {
                Button(onClick = { onCountChange(lifestyle.id, -1); selected = null }) { Text("Restar 1") }
            },
            dismissButton = {
                OutlinedButton(onClick = { selected = null }) { Text("Cerrar") }
            }
        )
    }
}

@Composable
private fun LifestyleEditorDialog(
    initial: LifestyleEntity?,
    onDismiss: () -> Unit,
    onSave: (LifestyleEntity?, String, String) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var icon by remember(initial?.id) { mutableStateOf(initial?.iconName ?: "Favorite") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Nuevo estilo de vida" else "Editar estilo de vida") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nombre") },
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Favorite", "FitnessCenter", "MenuBook", "WaterDrop", "Spa").forEach { option ->
                        IconButton(onClick = { icon = option }) {
                            Icon(lifestyleIcon(option), contentDescription = option)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(initial, name, icon) }, enabled = name.isNotBlank()) { Text("Guardar") }
        },
        dismissButton = { OutlinedButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

private fun lifestyleIcon(name: String) = when (name) {
    "FitnessCenter" -> Icons.Default.FitnessCenter
    "MenuBook" -> Icons.AutoMirrored.Filled.MenuBook
    "WaterDrop" -> Icons.Default.WaterDrop
    "Spa" -> Icons.Default.Spa
    else -> Icons.Default.Favorite
}
