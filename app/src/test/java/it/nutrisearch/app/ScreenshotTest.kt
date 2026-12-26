package it.nutrisearch.app

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTextInput
import com.github.takahirom.roborazzi.captureRoboImage
import it.nutrisearch.app.data.Basis
import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.HistoryEntry
import it.nutrisearch.app.data.SyncState
import it.nutrisearch.app.data.WaterEntry
import it.nutrisearch.app.ui.AppActions
import it.nutrisearch.app.ui.NutriScaffold
import it.nutrisearch.app.ui.Tab
import it.nutrisearch.app.ui.theme.NutriTheme
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Genera le anteprime delle schermate in app/build/screenshots (dati di esempio). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h1500dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()

    private val foods = listOf(
        Food("1", "Alga spirulina in pastiglie 🪸🐟🌿", kcal = 362.0, carbs = 18.0, fat = 3.3, protein = 61.0),
        Food("2", "Albume AIA 🍳 (cartoccio 450g)", basis = Basis.G100, kcal = 45.0, protein = 10.5, fat = 0.2, carbs = 0.7),
        Food("3", "Anacardi", desc = "valori per 100 g: 553 kcal - 30 g carboidrati - 44 g grassi - 18 g proteine."),
        Food("4", "Latte di Soia (Vivo Meglio)", basis = Basis.ML100, kcal = 29.0, fat = 1.6, carbs = 0.9, fiber = 0.0, protein = 3.2),
        Food("5", "Alghe wakame (cena al sushi) 🪸", basis = Basis.PIECE, portion = "45 g", kcal = 30.0, carbs = 4.0),
    )
    private val daily = Daily(
        diary = "[COLAZIONE]\n• 300 ml di Latte di Soia (Vivo Meglio) | Valori per 100 ml: 29 kcal - 1,6 g grassi - 0,9 g carboidrati - 0 g fibre - 3,2 g proteine.\nUn caffè e due biscotti.\n",
        notes = "Comprare mele e yogurt. Provare la ricetta della zuppa.",
        waterTotal = 1200, waterGoal = 2000,
        waterLog = listOf(WaterEntry(500, "11:24", 2), WaterEntry(200, "10:47", 1), WaterEntry(500, "08:30", 0)),
    )
    private val history = listOf(
        HistoryEntry("h1", "ven 13 nov", "2026-11-13T20:00:00Z", 2300, "Cena: Zuppa di verdure.\nUna fetta di pane.\nUna mela."),
        HistoryEntry("h2", "gio 12 nov", "2026-11-12T20:00:00Z", 2200, "[COLAZIONE]\n• 300 ml di Latte di Soia (Vivo Meglio) | Valori per 100g: 29 kcal - 1,6g grassi - 0,9 g carboidrati - 0 g fibre - 3,2 g proteine.\nUn tè verde."),
    )
    private val noop = object : AppActions {}

    private fun shot(name: String, tab: Tab, dark: Boolean = false, selected: Food? = null) {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NutriTheme(dark = dark) {
                NutriScaffold(foods, daily, history, SyncState.Online, dark, noop, initialTab = tab, initialSelectedFood = selected)
            }
        }
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun diario() = shot("1_diario", Tab.Diario)
    @Test fun diarioSelezione() = shot("2_diario_selezione", Tab.Diario, selected = foods[0])
    @Test fun acqua() = shot("3_acqua", Tab.Acqua)
    @Test fun storico() = shot("4_storico", Tab.Storico)
    @Test fun alimenti() = shot("5_alimenti", Tab.Alimenti)
    @Test fun diarioScuro() = shot("6_diario_scuro", Tab.Diario, dark = true, selected = foods[3])
    @Test fun diarioRicerca() {
        rule.mainClock.autoAdvance = false
        rule.setContent {
            NutriTheme { NutriScaffold(foods, daily, history, SyncState.Online, false, noop) }
        }
        rule.onAllNodes(androidx.compose.ui.test.hasSetTextAction())[0].performTextInput("alg")
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage("build/screenshots/8_diario_ricerca.png")
    }

    @Test fun moduloDaFoto() {
        val form = it.nutrisearch.app.ui.screens.FoodFormState()
        val good = it.nutrisearch.app.data.LabelValues(kcal = 465.0, fat = 20.0, satFat = 9.8, carbs = 61.0, sugars = 24.0, fiber = 3.2, protein = 6.9, salt = 0.58)
        form.addScan(listOf(good, good.copy(fat = 2.0), good.copy(fat = 28.0, sugars = null), good.copy(salt = 0.5), good))
        rule.setContent {
            NutriTheme {
                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.padding(16.dp)) {
                    it.nutrisearch.app.ui.screens.FoodForm(form) {}
                }
            }
        }
        rule.onRoot().captureRoboImage("build/screenshots/9_modulo_da_foto.png")
    }

    @Test fun acquaScuro() = shot("7_acqua_scuro", Tab.Acqua, dark = true)
}
