package it.nutrisearch.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.data.HistoryEntry
import it.nutrisearch.app.ui.components.Chip
import it.nutrisearch.app.ui.components.ConfirmDialog
import it.nutrisearch.app.ui.components.EmptyState
import it.nutrisearch.app.ui.components.PillButton
import it.nutrisearch.app.ui.components.SoftCard
import it.nutrisearch.app.ui.theme.Nutri

@Composable
fun CloseDayCard(daily: Daily, onCloseDay: (Boolean) -> Unit) {
    val a = Nutri.accents
    var confirm by remember { mutableStateOf(false) }
    SoftCard(accent = a.lavender) {
        Text("Fine giornata? 🌙", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        val entries = daily.diary.lines().count { it.trimStart().startsWith("•") }
        Text(
            "Oggi: $entries ${if (entries == 1) "alimento" else "alimenti"} nel diario · ${daily.waterTotal} ml d'acqua",
            style = MaterialTheme.typography.bodyMedium,
            color = a.textSoft,
        )
        Spacer(Modifier.height(14.dp))
        PillButton(
            "Salva e chiudi giornata",
            { confirm = true },
            modifier = Modifier.fillMaxWidth(),
            color = a.lavender,
            icon = Icons.Rounded.Archive,
        )
    }
    if (confirm) {
        var resetWater by remember { mutableStateOf(false) }
        ConfirmDialog(
            title = "Archiviare la giornata?",
            text = "Il diario di oggi verrà salvato nello storico e svuotato.",
            confirm = "Archivia",
            color = a.lavender,
            onConfirm = { onCloseDay(resetWater) },
            onDismiss = { confirm = false },
            extra = {
                Row(
                    Modifier.clip(RoundedCornerShape(12.dp)).clickable { resetWater = !resetWater },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        resetWater, { resetWater = it },
                        colors = CheckboxDefaults.colors(checkedColor = a.lavender),
                    )
                    Text("Azzera anche l'acqua", style = MaterialTheme.typography.bodyMedium)
                }
            },
        )
    }
}

@Composable
fun HistoryCard(entry: HistoryEntry, onCopy: (String) -> Unit, onDelete: (HistoryEntry) -> Unit) {
    val a = Nutri.accents
    var expanded by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = a.card,
        border = BorderStroke(1.dp, a.cardBorder),
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(a.lavender))
            Column(Modifier.padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.date.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.titleLarge,
                        color = a.lavender,
                        modifier = Modifier.weight(1f),
                    )
                    PillButton(
                        "Copia", { onCopy(entry.meals) },
                        color = a.water, icon = Icons.Rounded.ContentCopy, height = 38.dp,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Chip("💧 ${entry.water} ml bevuti", a.water)
                HorizontalDivider(color = a.cardBorder, modifier = Modifier.padding(vertical = 12.dp))
                SelectionContainer {
                    Text(
                        entry.meals,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = if (expanded) Int.MAX_VALUE else 9,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val long = entry.meals.lines().size > 9 || entry.meals.length > 500
                    if (long) {
                        TextButton(onClick = { expanded = !expanded }) {
                            Text(if (expanded) "Mostra meno" else "Mostra tutto", color = a.lavender)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { confirm = true }) {
                        Icon(Icons.Rounded.DeleteOutline, "Elimina", tint = a.danger, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = "Eliminare questa giornata?",
            text = "La scheda di ${entry.date} verrà rimossa dallo storico.",
            confirm = "Elimina",
            color = a.danger,
            onConfirm = { onDelete(entry) },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
fun HistoryEmpty() = EmptyState("📖", "Lo storico è vuoto", "Quando chiudi una giornata la ritrovi qui, pronta da ricopiare.")
