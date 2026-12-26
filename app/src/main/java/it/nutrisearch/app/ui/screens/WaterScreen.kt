package it.nutrisearch.app.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.ui.components.AppTextField
import it.nutrisearch.app.ui.components.Chip
import it.nutrisearch.app.ui.components.ConfirmDialog
import it.nutrisearch.app.ui.components.PillButton
import it.nutrisearch.app.ui.components.SoftCard
import it.nutrisearch.app.ui.theme.Nutri
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun WaterContent(
    daily: Daily,
    onAdd: (Int) -> Unit,
    onReset: () -> Unit,
    onGoal: (Int) -> Unit,
    animate: Boolean = true,
) {
    val a = Nutri.accents
    var editGoal by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val ratio = if (daily.waterGoal > 0) daily.waterTotal.toFloat() / daily.waterGoal else 0f

    Column(verticalArrangement = Arrangement.spacedBy(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        WaterBubble(ratio.coerceIn(0f, 1f), animate) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "${daily.waterTotal}",
                    style = MaterialTheme.typography.displayMedium.copy(fontSize = 58.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    Modifier.clip(RoundedCornerShape(50)).clickable { editGoal = true }.padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("di ${daily.waterGoal} ml 🎯", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                    Spacer(Modifier.size(4.dp))
                    Icon(Icons.Rounded.Edit, "Modifica obiettivo", Modifier.size(15.dp), tint = a.textSoft)
                }
            }
        }
        val pct = (ratio * 100).toInt()
        Chip(
            when {
                pct >= 100 -> "Obiettivo raggiunto! Bravissima 💙"
                pct >= 70 -> "$pct% — ci sei quasi! ✨"
                pct > 0 -> "$pct% dell'obiettivo"
                else -> "Inizia con un bel bicchiere 🥛"
            },
            a.water,
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(50, 100, 200).forEach { WaterButton("+$it", a.water, Modifier.weight(1f)) { onAdd(it) } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(250, 500).forEach { WaterButton("+$it", a.water, Modifier.weight(1f)) { onAdd(it) } }
                WaterButton("−50", a.danger, Modifier.weight(1f)) { onAdd(-50) }
            }
        }

        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🕒  Cronologia di oggi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                TextButton(onClick = { confirmReset = true }) {
                    Icon(Icons.Rounded.RestartAlt, null, tint = a.textSoft, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(4.dp))
                    Text("Azzera", color = a.textSoft)
                }
            }
            if (daily.waterLog.isEmpty()) {
                Text(
                    "Ancora nessun bicchiere registrato.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = a.textSoft,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            daily.waterLog.take(30).forEachIndexed { i, e ->
                if (i > 0) HorizontalDivider(color = a.cardBorder)
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (e.amount > 0) "💧" else "↩️", modifier = Modifier.padding(end = 10.dp))
                    Text(e.time, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Text(
                        (if (e.amount > 0) "+" else "") + "${e.amount} ml",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (e.amount > 0) a.water else a.danger,
                    )
                }
            }
        }
    }

    if (editGoal) {
        var txt by remember { mutableStateOf(daily.waterGoal.toString()) }
        ConfirmDialog(
            title = "Obiettivo giornaliero",
            text = "Quanti ml vuoi bere al giorno?",
            confirm = "Salva",
            color = a.water,
            onConfirm = { txt.toIntOrNull()?.let(onGoal) },
            onDismiss = { editGoal = false },
            extra = {
                AppTextField(
                    value = txt,
                    onValueChange = { v -> txt = v.filter(Char::isDigit).take(5) },
                    suffix = "ml",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    accent = a.water,
                )
            },
        )
    }
    if (confirmReset) {
        ConfirmDialog(
            title = "Azzerare l'acqua?",
            text = "Il contatore e la cronologia di oggi torneranno a zero.",
            confirm = "Azzera",
            color = a.danger,
            onConfirm = onReset,
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun WaterButton(label: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier, onClick: () -> Unit) {
    PillButton(label, onClick, modifier, color = color, height = 54.dp)
}

/** Cerchio che si riempie d'acqua con un'onda animata. */
@Composable
private fun WaterBubble(fill: Float, animate: Boolean, content: @Composable () -> Unit) {
    val a = Nutri.accents
    val level by animateFloatAsState(fill, tween(900), label = "level")
    val phase = if (animate) {
        val t = rememberInfiniteTransition(label = "wave")
        t.animateFloat(0f, 2f * PI.toFloat(), infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart), label = "phase").value
    } else 0.8f
    val bg = a.water.copy(alpha = 0.10f)
    val ring = a.water.copy(alpha = 0.35f)
    Box(Modifier.size(250.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2
            val c = Offset(size.width / 2, size.height / 2)
            drawCircle(bg, r, c)
            val circle = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r - 8.dp.toPx())) }
            clipPath(circle) {
                val inner = r - 8.dp.toPx()
                val top = c.y + inner - (2 * inner) * level
                val amp = if (level in 0.01f..0.99f) 9.dp.toPx() else 0f
                fun wave(shift: Float, alpha: Float) {
                    val p = Path()
                    p.moveTo(0f, size.height)
                    var x = 0f
                    while (x <= size.width) {
                        p.lineTo(x, top + amp * sin((x / size.width) * 2f * PI.toFloat() + phase + shift))
                        x += 6f
                    }
                    p.lineTo(size.width, size.height)
                    p.close()
                    drawPath(
                        p,
                        Brush.verticalGradient(
                            listOf(a.water.copy(alpha = alpha * 0.7f), a.water.copy(alpha = alpha)),
                            startY = top, endY = size.height,
                        ),
                    )
                }
                wave(PI.toFloat(), 0.35f)
                wave(0f, 0.55f)
            }
            drawCircle(ring, r - 2.dp.toPx(), c, style = Stroke(width = 3.dp.toPx()))
        }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { content() }
    }
}
