package it.nutrisearch.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import kotlinx.coroutines.delay
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.nutrisearch.app.data.Basis
import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.FoodSearch
import it.nutrisearch.app.data.Meal
import it.nutrisearch.app.data.NutritionText
import it.nutrisearch.app.data.UNITS
import it.nutrisearch.app.ui.components.AppTextArea
import it.nutrisearch.app.ui.components.AppTextField
import it.nutrisearch.app.ui.components.Chip
import it.nutrisearch.app.ui.components.PillButton
import it.nutrisearch.app.ui.components.SoftCard
import it.nutrisearch.app.ui.components.onAccent
import it.nutrisearch.app.ui.theme.Nutri

/** Ricerca per la sezione Alimenti: con testo vuoto mostra tutto. */
fun searchFoods(foods: List<Food>, query: String): List<Food> =
    if (query.isBlank()) foods else FoodSearch(foods).search(query)

private const val MAX_SUGGESTIONS = 15

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DiaryContent(
    foods: List<Food>,
    daily: Daily,
    onAddToDiary: (Food, String, String, Meal) -> Unit,
    onDiaryChange: (String) -> Unit,
    onCopy: (String) -> Unit,
    onClearDiary: () -> Unit,
    onNotesChange: (String) -> Unit,
    onNotesToDiary: () -> Unit,
    onNotesToFood: () -> Unit,
    onClearNotes: () -> Unit,
    initialSelected: Food? = null,
    loading: Boolean = false,
) {
    val accents = Nutri.accents
    var meal by rememberSaveable { mutableStateOf(Meal.COLAZIONE) }
    var query by rememberSaveable { mutableStateOf(initialSelected?.name ?: "") }
    // si salva l'id, così l'alimento scelto resta selezionato anche se lo schermo ruota
    var selectedId by rememberSaveable { mutableStateOf(initialSelected?.id) }
    val selected = remember(selectedId, foods) {
        selectedId?.let { id -> foods.firstOrNull { it.id == id } ?: initialSelected?.takeIf { it.id == id } }
    }
    val index = remember(foods) { FoodSearch(foods) }
    val searchBlock = remember { BringIntoViewRequester() }
    var searchFocused by remember { mutableStateOf(false) }
    var qty by rememberSaveable { mutableStateOf("") }
    var unit by rememberSaveable { mutableStateOf("g") }
    val focus = LocalFocusManager.current
    val mealColor = accents.meal(meal)

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // ---- scelta del pasto
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Meal.entries.forEach { m ->
                MealChip(m, selected = m == meal, color = accents.meal(m), modifier = Modifier.weight(1f)) { meal = m }
            }
        }

        // ---- ricerca
        fun pick(f: Food) {
            selectedId = f.id
            query = f.name
            qty = ""
            unit = when (f.basis) {
                Basis.ML100 -> "ml"
                Basis.PIECE -> "pz"
                Basis.G100 -> "g"
            }
            focus.clearFocus()
        }
        val searching = selected == null && FoodSearch.isSearchable(query)
        val all = remember(index, query, searching) { if (searching) index.search(query) else emptyList() }
        val results = all.take(MAX_SUGGESTIONS)
        // porta campo e suggerimenti in cima, così la tastiera non li copre
        LaunchedEffect(searchFocused, searching, results.size) {
            if (searchFocused && searching) {
                delay(250)
                searchBlock.bringIntoView()
            }
        }
        Column(
            Modifier.bringIntoViewRequester(searchBlock),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            AppTextField(
                value = query,
                onValueChange = {
                    query = it
                    if (selected != null && it != selected.name) selectedId = null
                },
                placeholder = "Cerca un alimento…",
                leading = { Icon(Icons.Rounded.Search, null, tint = accents.textSoft) },
                trailing = if (query.isNotEmpty()) {
                    { IconButton(onClick = { query = ""; selectedId = null; qty = "" }) { Icon(Icons.Rounded.Close, "Cancella") } }
                } else null,
                accent = mealColor,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Search,
                ),
                keyboardActions = KeyboardActions(onSearch = { results.firstOrNull()?.let(::pick) ?: focus.clearFocus() }),
                modifier = Modifier.onFocusChanged { searchFocused = it.isFocused },
            )
            AnimatedVisibility(searching) {
                SoftCard(padding = 6.dp) {
                    if (results.isEmpty()) {
                        Text(
                            if (loading && foods.isEmpty()) "Sto caricando i tuoi alimenti…"
                            else "Nessun alimento trovato per “${query.trim()}”. Puoi aggiungerlo dalla sezione Alimenti 🌿",
                            style = MaterialTheme.typography.bodyMedium,
                            color = accents.textSoft,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                    results.forEachIndexed { i, f ->
                        if (i > 0) HorizontalDivider(color = accents.cardBorder, modifier = Modifier.padding(horizontal = 12.dp))
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { pick(f) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(f.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            f.kcal?.let { Chip("${NutritionText.fmt(it)} kcal", accents.sage) }
                        }
                    }
                    if (all.size > results.size) {
                        Text(
                            "+${all.size - results.size} altri: scrivi qualche lettera in più per trovarlo",
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.textSoft,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }

        // ---- scheda alimento selezionato (come nella webapp)
        AnimatedVisibility(selected != null) {
            val f = selected ?: return@AnimatedVisibility
            SelectedFoodCard(
                food = f,
                qty = qty,
                unit = unit,
                meal = meal,
                onQty = { qty = it },
                onUnit = { unit = it },
                onAdd = {
                    onAddToDiary(f, qty, unit, meal)
                    selectedId = null
                    query = ""
                    qty = ""
                    focus.clearFocus()
                },
            )
        }

        // ---- diario della giornata
        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("📋  Diario di oggi", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                val count = daily.diary.lines().count { it.trimStart().startsWith("•") }
                if (count > 0) Chip(if (count == 1) "1 voce" else "$count voci", MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(12.dp))
            AppTextArea(
                value = daily.diary,
                onValueChange = onDiaryChange,
                minLines = 7,
                placeholder = "Qui comparirà il riepilogo dei pasti, pronto da copiare per ChatGPT ✨",
                textStyle = MaterialTheme.typography.bodyMedium,
                container = MaterialTheme.colorScheme.surfaceContainerLow,
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PillButton(
                    "Copia", { onCopy(daily.diary) },
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                    icon = Icons.Rounded.ContentCopy,
                    enabled = daily.diary.isNotBlank(),
                )
                PillButton(
                    "Svuota", onClearDiary,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = Icons.Rounded.DeleteOutline,
                    enabled = daily.diary.isNotEmpty(),
                )
            }
        }

        // ---- note personali
        SoftCard(container = accents.notes, border = accents.notesBorder) {
            Text("📝  Note personali", style = MaterialTheme.typography.titleMedium, color = accents.gold)
            Spacer(Modifier.height(10.dp))
            AppTextArea(
                value = daily.notes,
                onValueChange = onNotesChange,
                minLines = 3,
                placeholder = "Appunti fissi, liste della spesa, promemoria…",
                accent = accents.gold,
                textStyle = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PillButton(
                    "Al diario", onNotesToDiary, Modifier.weight(1f),
                    color = accents.gold, icon = Icons.Rounded.PostAdd, height = 46.dp,
                    enabled = daily.notes.isNotBlank(),
                )
                PillButton(
                    "Alimento", onNotesToFood, Modifier.weight(1f),
                    color = accents.sage, icon = Icons.Rounded.Add, height = 46.dp,
                    enabled = daily.notes.isNotBlank(),
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size(46.dp),
                ) {
                    IconButton(onClick = onClearNotes) {
                        Icon(Icons.Rounded.DeleteOutline, "Cancella note", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun MealChip(m: Meal, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color else Nutri.accents.card, label = "meal")
    val fg = if (selected) onAccent(color) else MaterialTheme.colorScheme.onSurface
    Surface(
        modifier = modifier.clip(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        color = bg,
        border = BorderStroke(1.5.dp, if (selected) color else Nutri.accents.cardBorder),
        shadowElevation = if (selected) 3.dp else 0.dp,
    ) {
        Column(Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(m.emoji, style = MaterialTheme.typography.titleLarge)
            Text(
                m.label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun SelectedFoodCard(
    food: Food,
    qty: String,
    unit: String,
    meal: Meal,
    onQty: (String) -> Unit,
    onUnit: (String) -> Unit,
    onAdd: () -> Unit,
) {
    val accents = Nutri.accents
    val mealColor = accents.meal(meal)
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = accents.card,
        border = BorderStroke(1.dp, accents.sage.copy(alpha = 0.35f)),
        shadowElevation = 3.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(6.dp).fillMaxHeight().background(accents.sage))
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(food.name, style = MaterialTheme.typography.titleLarge, color = accents.sage)
                val d = food.displayDesc
                if (d.isNotBlank()) {
                    Text(d, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (food.isStructured) MacroRow(food)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    AppTextField(
                        value = qty,
                        onValueChange = { v -> onQty(v.filter { it.isDigit() || it == ',' || it == '.' }) },
                        placeholder = "Qtà",
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.3f),
                        accent = mealColor,
                    )
                    UnitPicker(unit, onUnit, Modifier.weight(1f))
                }
                val est = NutritionText.estimateKcal(food, NutritionText.parseNumber(qty), unit)
                if (est != null) {
                    Text(
                        "≈ ${NutritionText.fmt(Math.round(est).toDouble())} kcal per questa porzione",
                        style = MaterialTheme.typography.bodySmall,
                        color = accents.textSoft,
                    )
                }
                PillButton(
                    "Aggiungi a ${meal.label} ${meal.emoji}",
                    onAdd,
                    modifier = Modifier.fillMaxWidth(),
                    color = mealColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MacroRow(food: Food) {
    val a = Nutri.accents
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        food.kcal?.let { Chip("${NutritionText.fmt(it)} kcal", a.rose) }
        food.protein?.let { Chip("P ${NutritionText.fmt(it)}", a.sage) }
        food.carbs?.let { Chip("C ${NutritionText.fmt(it)}", a.peach) }
        food.fat?.let { Chip("G ${NutritionText.fmt(it)}", a.lavender) }
    }
}

@Composable
private fun UnitPicker(unit: String, onUnit: (String) -> Unit, modifier: Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Nutri.accents.card,
            border = BorderStroke(1.dp, Nutri.accents.cardBorder),
            modifier = Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(18.dp)).clickable { open = true },
        ) {
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(unit, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.ExpandMore, null, tint = Nutri.accents.textSoft)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            UNITS.forEach { u ->
                DropdownMenuItem(text = { Text(u) }, onClick = { onUnit(u); open = false })
            }
        }
    }
}
