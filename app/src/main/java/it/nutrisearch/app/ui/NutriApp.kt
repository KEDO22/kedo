package it.nutrisearch.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.nutrisearch.app.data.AppViewModel
import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.HistoryEntry
import it.nutrisearch.app.data.Meal
import it.nutrisearch.app.data.SyncState
import it.nutrisearch.app.data.ThemeMode
import it.nutrisearch.app.ui.components.ScreenHeader
import it.nutrisearch.app.ui.screens.CloseDayCard
import it.nutrisearch.app.ui.screens.DiaryContent
import it.nutrisearch.app.ui.screens.FoodForm
import it.nutrisearch.app.ui.screens.FoodFormState
import it.nutrisearch.app.ui.screens.FoodRow
import it.nutrisearch.app.ui.screens.FoodSearchField
import it.nutrisearch.app.ui.screens.HistoryCard
import it.nutrisearch.app.ui.screens.HistoryEmpty
import it.nutrisearch.app.ui.screens.WaterContent
import it.nutrisearch.app.ui.screens.searchFoods
import it.nutrisearch.app.ui.theme.Nutri
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class Tab(val label: String, val icon: ImageVector) {
    Diario("Diario", Icons.Rounded.Restaurant),
    Acqua("Acqua", Icons.Rounded.WaterDrop),
    Storico("Storico", Icons.Rounded.AutoStories),
    Alimenti("Alimenti", Icons.Rounded.Eco),
}

/** Tutte le azioni dell'interfaccia (implementate dal ViewModel, finte nei test). */
interface AppActions {
    fun refresh() {}
    fun toggleTheme() {}
    fun addToDiary(food: Food, qty: String, unit: String, meal: Meal) {}
    fun setDiary(text: String) {}
    fun clearDiary() {}
    fun setNotes(text: String) {}
    fun notesToDiary() {}
    fun clearNotes() {}
    fun addWater(amount: Int) {}
    fun resetWater() {}
    fun setWaterGoal(goal: Int) {}
    fun closeDay(resetWater: Boolean) {}
    fun deleteHistory(entry: HistoryEntry) {}
    suspend fun saveFood(food: Food): Boolean = true
    fun deleteFood(food: Food) {}
}

@Composable
fun NutriApp(vm: AppViewModel, dark: Boolean) {
    val foods by vm.foods.collectAsStateWithLifecycle()
    val daily by vm.daily.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val sync by vm.sync.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(vm) {
        vm.events.collect { ev ->
            scope.launch {
                snackbar.currentSnackbarData?.dismiss()
                val res = snackbar.showSnackbar(
                    ev.message,
                    actionLabel = if (ev.undo != null) "Annulla" else null,
                    duration = SnackbarDuration.Short,
                )
                if (res == SnackbarResult.ActionPerformed) ev.undo?.invoke()
            }
        }
    }

    val actions = remember(vm, dark) {
        object : AppActions {
            override fun refresh() = vm.refresh()
            override fun toggleTheme() = vm.setTheme(if (dark) ThemeMode.Light else ThemeMode.Dark)
            override fun addToDiary(food: Food, qty: String, unit: String, meal: Meal) = vm.addToDiary(food, qty, unit, meal)
            override fun setDiary(text: String) = vm.setDiary(text)
            override fun clearDiary() = vm.clearDiary()
            override fun setNotes(text: String) = vm.setNotes(text)
            override fun notesToDiary() = vm.notesToDiary()
            override fun clearNotes() = vm.clearNotes()
            override fun addWater(amount: Int) = vm.addWater(amount)
            override fun resetWater() = vm.resetWater()
            override fun setWaterGoal(goal: Int) = vm.setWaterGoal(goal)
            override fun closeDay(resetWater: Boolean) = vm.closeDay(resetWater)
            override fun deleteHistory(entry: HistoryEntry) = vm.deleteHistory(entry)
            override suspend fun saveFood(food: Food) = vm.saveFood(food)
            override fun deleteFood(food: Food) = vm.deleteFood(food)
        }
    }

    NutriScaffold(foods, daily, history, sync, dark, actions, snackbar)
}

@Composable
fun NutriScaffold(
    foods: List<Food>,
    daily: Daily,
    history: List<HistoryEntry>,
    sync: SyncState,
    dark: Boolean,
    actions: AppActions,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    initialTab: Tab = Tab.Diario,
    initialSelectedFood: Food? = null,
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    val form = remember { FoodFormState() }
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    val a = Nutri.accents

    fun copy(text: String) {
        clipboard.setText(AnnotatedString(text))
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar("Copiato! Ora puoi incollarlo in ChatGPT 💬")
        }
    }

    fun tabColor(t: Tab): Color = when (t) {
        Tab.Diario -> a.rose
        Tab.Acqua -> a.water
        Tab.Storico -> a.lavender
        Tab.Alimenti -> a.sage
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            SnackbarHost(snackbar) { data ->
                Snackbar(
                    data,
                    shape = MaterialTheme.shapes.large,
                    containerColor = MaterialTheme.colorScheme.onSurface,
                    contentColor = MaterialTheme.colorScheme.surface,
                    actionColor = a.rose,
                )
            }
        },
        bottomBar = {
            NavigationBar(containerColor = a.card, tonalElevation = 0.dp) {
                Tab.entries.forEach { t ->
                    val c = tabColor(t)
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, null) },
                        label = { Text(t.label, style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = c,
                            selectedTextColor = c,
                            indicatorColor = c.copy(alpha = 0.16f),
                            unselectedIconColor = a.textSoft,
                            unselectedTextColor = a.textSoft,
                        ),
                    )
                }
            }
        },
    ) { inner ->
        // consumeWindowInsets: la barra in basso è già sotto la tastiera, non va contata due volte
        Box(Modifier.fillMaxSize().padding(inner).consumeWindowInsets(inner).imePadding()) {
            val header: @Composable (String, String, Color, String?) -> Unit = { title, emoji, color, sub ->
                ScreenHeader(title, emoji, color, sub, sync, dark, actions::toggleTheme, actions::refresh)
            }
            val pad = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 28.dp)
            val spacing = Arrangement.spacedBy(16.dp)
            when (tab) {
                Tab.Diario -> LazyColumn(contentPadding = pad, verticalArrangement = spacing) {
                    item {
                        val today = SimpleDateFormat("EEEE d MMMM", Locale.ITALIAN).format(Date())
                        header("Diario", "🍓", a.rose, today.replaceFirstChar { it.uppercase() })
                    }
                    item {
                        DiaryContent(
                            foods = foods,
                            daily = daily,
                            onAddToDiary = actions::addToDiary,
                            onDiaryChange = actions::setDiary,
                            onCopy = ::copy,
                            onClearDiary = actions::clearDiary,
                            onNotesChange = actions::setNotes,
                            onNotesToDiary = actions::notesToDiary,
                            onNotesToFood = {
                                form.clear()
                                form.note = daily.notes.trim()
                                tab = Tab.Alimenti
                            },
                            onClearNotes = actions::clearNotes,
                            initialSelected = initialSelectedFood,
                            loading = sync == SyncState.Loading,
                        )
                    }
                }

                Tab.Acqua -> LazyColumn(contentPadding = pad, verticalArrangement = spacing) {
                    item { header("Acqua", "💧", a.water, "Resta idratata!") }
                    item { WaterContent(daily, actions::addWater, actions::resetWater, actions::setWaterGoal) }
                }

                Tab.Storico -> LazyColumn(contentPadding = pad, verticalArrangement = spacing) {
                    item { header("Storico", "📖", a.lavender, "Le tue giornate") }
                    item { CloseDayCard(daily, actions::closeDay) }
                    if (history.isEmpty()) item { HistoryEmpty() }
                    items(history, key = { it.id }) { HistoryCard(it, ::copy, actions::deleteHistory) }
                }

                Tab.Alimenti -> {
                    var query by rememberSaveable { mutableStateOf("") }
                    val list = remember(foods, query) { searchFoods(foods, query) }
                    val listState = rememberLazyListState()
                    LazyColumn(state = listState, contentPadding = pad, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        item { header("Alimenti", "🌿", a.sage, "Il tuo database") }
                        item {
                            FoodForm(form) {
                                scope.launch {
                                    if (actions.saveFood(form.toFood())) form.clear()
                                }
                            }
                        }
                        item { Box(Modifier.padding(top = 10.dp)) { FoodSearchField(query, { query = it }, foods.size) } }
                        items(list, key = { it.id.ifEmpty { it.name } }) { f ->
                            FoodRow(
                                f,
                                onEdit = {
                                    form.load(it)
                                    scope.launch { listState.animateScrollToItem(1) }
                                },
                                onDelete = actions::deleteFood,
                            )
                        }
                        if (list.isEmpty()) item {
                            it.nutrisearch.app.ui.components.EmptyState(
                                "🥑",
                                if (foods.isEmpty()) "Nessun alimento ancora" else "Nessun risultato",
                                if (foods.isEmpty()) "Aggiungi il primo qui sopra!" else "Prova con un'altra parola.",
                            )
                        }
                    }
                }
            }
        }
    }
}
