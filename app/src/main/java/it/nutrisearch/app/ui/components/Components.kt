package it.nutrisearch.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.nutrisearch.app.data.SyncState
import it.nutrisearch.app.ui.theme.Nutri

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    accent: Color? = null,
    container: Color = Nutri.accents.card,
    border: Color = Nutri.accents.cardBorder,
    padding: Dp = 18.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = container,
        border = BorderStroke(1.dp, accent?.copy(alpha = 0.35f) ?: border),
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.padding(padding), content = content)
    }
}

/** Intestazione di ogni schermata: titolo colorato + stato cloud + tema. */
@Composable
fun ScreenHeader(
    title: String,
    emoji: String,
    color: Color,
    subtitle: String? = null,
    sync: SyncState,
    dark: Boolean,
    onToggleTheme: () -> Unit,
    onRefresh: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelLarge,
                    color = Nutri.accents.textSoft,
                )
            }
            Text(
                "$title $emoji",
                style = MaterialTheme.typography.headlineMedium,
                color = color,
            )
        }
        val (icon, tint) = when (sync) {
            SyncState.Online -> Icons.Rounded.CloudDone to Nutri.accents.sage
            SyncState.Loading -> Icons.Rounded.CloudSync to Nutri.accents.textSoft
            SyncState.Offline -> Icons.Rounded.CloudOff to Nutri.accents.danger
        }
        RoundIconButton(icon, tint, "Sincronizza", onRefresh)
        Spacer(Modifier.width(8.dp))
        RoundIconButton(
            if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
            MaterialTheme.colorScheme.onSurface,
            "Cambia tema",
            onToggleTheme,
        )
    }
}

@Composable
fun RoundIconButton(icon: ImageVector, tint: Color, desc: String, onClick: () -> Unit, size: Dp = 44.dp) {
    Surface(
        shape = CircleShape,
        color = Nutri.accents.card,
        border = BorderStroke(1.dp, Nutri.accents.cardBorder),
        modifier = Modifier.size(size),
    ) {
        IconButton(onClick = onClick) { Icon(icon, desc, tint = tint, modifier = Modifier.size(22.dp)) }
    }
}

@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = onAccent(color),
    icon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(height),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = color,
            contentColor = contentColor,
            disabledContainerColor = color.copy(alpha = 0.35f),
            disabledContentColor = contentColor.copy(alpha = 0.8f),
        ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Testo bianco su colori scuri, testo scuro su colori chiari (es. pastelli in modalità scura). */
fun onAccent(c: Color): Color = if (c.luminance() > 0.5f) Color(0xFF2A1A20) else Color.White

@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    suffix: String? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    accent: Color = MaterialTheme.colorScheme.primary,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    container: Color = Nutri.accents.card,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = label?.let { { Text(it) } },
        placeholder = placeholder?.let { { Text(it, color = Nutri.accents.textSoft) } },
        singleLine = singleLine,
        minLines = minLines,
        leadingIcon = leading,
        trailingIcon = trailing,
        suffix = suffix?.let { { Text(it, color = Nutri.accents.textSoft, style = MaterialTheme.typography.bodySmall) } },
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        textStyle = textStyle,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = accent,
            unfocusedBorderColor = Nutri.accents.cardBorder,
            focusedLabelColor = accent,
            cursorColor = accent,
            focusedContainerColor = container,
            unfocusedContainerColor = container,
        ),
    )
}

@Composable
fun Chip(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .then(Modifier),
    ) {
        Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(50)) {
            Text(
                text,
                color = color,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
        }
    }
}

@Composable
fun EmptyState(emoji: String, title: String, text: String) {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(emoji, style = MaterialTheme.typography.displaySmall)
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = Nutri.accents.textSoft, textAlign = TextAlign.Center)
    }
}

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    color: Color = MaterialTheme.colorScheme.primary,
    extra: (@Composable () -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = Nutri.accents.card,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text, style = MaterialTheme.typography.bodyMedium)
                extra?.invoke()
            }
        },
        confirmButton = {
            PillButton(confirm, { onConfirm(); onDismiss() }, color = color, height = 44.dp)
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annulla", color = Nutri.accents.textSoft) }
        },
    )
}

/**
 * Campo per testi lunghi (diario, note). Il riquadro cresce con il testo, quindi può essere più alto
 * dello schermo: qui è la riga del cursore, non il riquadro, a essere tenuta sopra la tastiera quando
 * si tocca il campo, quando la tastiera si apre o cambia altezza e mentre si scrive.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppTextArea(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    minLines: Int = 3,
    accent: Color = MaterialTheme.colorScheme.primary,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium,
    container: Color = Nutri.accents.card,
) {
    var saved by remember { mutableStateOf(TextFieldValue(value)) }
    // il testo può cambiare da fuori (es. "Aggiungi a Pranzo"): il cursore resta dov'era, se possibile
    val field = if (saved.text == value) saved else TextFieldValue(value, saved.selection)
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val cursorView = remember { BringIntoViewRequester() }
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var selection by remember { mutableStateOf(field.selection) }
    selection = field.selection
    val density = LocalDensity.current
    val ime = WindowInsets.ime

    LaunchedEffect(focused, density) {
        if (!focused) return@LaunchedEffect
        val margin = with(density) { 24.dp.toPx() }
        snapshotFlow {
            val l = layout
            val keyboard = ime.getBottom(density)
            // niente scorrimento a tastiera chiusa o mentre si sta selezionando del testo
            if (l == null || keyboard == 0 || !selection.collapsed) null
            else keyboard to l.getCursorRect(selection.end.coerceIn(0, l.layoutInput.text.length))
        }.collectLatest { target ->
            val cursor = target?.second ?: return@collectLatest
            // aspetta che lo spazio sopra la tastiera sia stato ricalcolato
            repeat(2) { withFrameNanos { } }
            cursorView.bringIntoView(Rect(cursor.left, cursor.top - margin, cursor.right, cursor.bottom + margin))
        }
    }

    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = accent,
        unfocusedBorderColor = Nutri.accents.cardBorder,
        cursorColor = accent,
        focusedContainerColor = container,
        unfocusedContainerColor = container,
    )
    BasicTextField(
        value = field,
        onValueChange = {
            saved = it
            if (it.text != value) onValueChange(it.text)
        },
        modifier = modifier.fillMaxWidth(),
        textStyle = textStyle.copy(color = MaterialTheme.colorScheme.onSurface),
        minLines = minLines,
        cursorBrush = SolidColor(accent),
        interactionSource = interaction,
        onTextLayout = { layout = it },
        decorationBox = { inner ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = value,
                innerTextField = { Box(Modifier.bringIntoViewRequester(cursorView)) { inner() } },
                enabled = true,
                singleLine = false,
                visualTransformation = VisualTransformation.None,
                interactionSource = interaction,
                placeholder = placeholder?.let { { Text(it, color = Nutri.accents.textSoft, style = textStyle) } },
                colors = colors,
                container = {
                    OutlinedTextFieldDefaults.Container(
                        enabled = true, isError = false, interactionSource = interaction,
                        colors = colors, shape = RoundedCornerShape(18.dp),
                    )
                },
            )
        },
    )
}
