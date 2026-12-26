package it.nutrisearch.app

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.Meal
import it.nutrisearch.app.ui.screens.DiaryContent
import it.nutrisearch.app.ui.theme.NutriTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w400dp-h900dp-xxhdpi")
class DiarySearchUiTest {
    @get:Rule val rule = createComposeRule()

    private val foods = listOf(
        Food("1", "Alga spirulina in pastiglie", kcal = 362.0, carbs = 18.0, fat = 3.3, protein = 61.0),
        Food("2", "Mela", kcal = 52.0),
        Food("3", "Uova intere", kcal = 143.0),
    ) + (1..30).map { Food("x$it", "Albume variante $it") }
    private val added = mutableListOf<String>()

    private fun launch(loading: Boolean = false, list: List<Food> = foods) = rule.setContent {
        NutriTheme {
            LazyColumn(Modifier.padding(16.dp)) {
                item {
                    DiaryContent(
                        foods = list, daily = Daily(),
                        onAddToDiary = { f, q, u, m: Meal -> added += "${m.key}|$q $u|${f.name}" },
                        onDiaryChange = {}, onCopy = {}, onClearDiary = {}, onNotesChange = {},
                        onNotesToDiary = {}, onNotesToFood = {}, onClearNotes = {}, loading = loading,
                    )
                }
            }
        }
    }

    private fun field() = rule.onAllNodes(hasSetTextAction()).onFirst()

    @Test fun typeSelectAndAdd() {
        launch()
        field().performTextInput("mele")
        rule.onNodeWithText("Mela").performClick()
        rule.onNodeWithText("Aggiungi a Colazione ☕").assertIsDisplayed()
        rule.onNodeWithText("Valori per 100 g: 52 kcal.").assertIsDisplayed()
        rule.onAllNodes(hasSetTextAction())[1].performTextInput("150")
        rule.onNodeWithText("≈ 78 kcal per questa porzione").assertIsDisplayed()
        rule.onNodeWithText("Aggiungi a Colazione ☕").performClick()
        assertEquals(listOf("COLAZIONE|150 g|Mela"), added)
    }

    @Test fun enterPicksFirstResult() {
        launch()
        field().performTextInput("spirulna")
        field().performImeAction()
        rule.onNodeWithText("Aggiungi a Colazione ☕").assertIsDisplayed()
    }

    @Test fun manyResultsShowMoreHint() {
        launch()
        field().performTextInput("albume")
        rule.onNodeWithText("+15 altri: scrivi qualche lettera in più per trovarlo").assertExists()
        field().performTextReplacement("albume 27")
        rule.onNodeWithText("Albume variante 27").assertIsDisplayed()
    }

    @Test fun editingAfterSelectionSearchesAgain() {
        launch()
        field().performTextInput("uova")
        rule.onNodeWithText("Uova intere").performClick()
        field().performTextReplacement("mel")
        rule.onNodeWithText("Mela").assertIsDisplayed()
        rule.onAllNodesWithText("Aggiungi a Colazione ☕").assertCountEquals(0)
    }

    @Test fun searchByFlagEmoji() {
        launch(list = foods + listOf(Food("fr1", "Brie 🇫🇷🧀"), Food("it1", "Parmigiano 🇮🇹🧀")))
        field().performTextInput("🇫🇷")
        rule.onNodeWithText("Brie 🇫🇷🧀").assertIsDisplayed()
        rule.onAllNodesWithText("Parmigiano 🇮🇹🧀").assertCountEquals(0)
        rule.onNodeWithText("Brie 🇫🇷🧀").performClick()
        rule.onNodeWithText("Aggiungi a Colazione ☕").assertIsDisplayed()
    }

    @Test fun loadingMessageWhileFoodsArrive() {
        launch(loading = true, list = emptyList())
        field().performTextInput("mela")
        rule.onNodeWithText("Sto caricando i tuoi alimenti…").assertIsDisplayed()
    }
}
