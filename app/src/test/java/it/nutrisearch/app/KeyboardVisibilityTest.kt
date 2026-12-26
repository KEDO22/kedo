package it.nutrisearch.app

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextInputSelection
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import it.nutrisearch.app.data.Daily
import it.nutrisearch.app.data.SyncState
import it.nutrisearch.app.ui.AppActions
import it.nutrisearch.app.ui.NutriScaffold
import it.nutrisearch.app.ui.theme.NutriTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Con la tastiera aperta la riga in cui si scrive deve restare visibile. */
@OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h850dp-xhdpi")
class KeyboardVisibilityTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private var daily by mutableStateOf(Daily())
    private val keyboard = 320 * 2 // px

    private fun launch(diary: String, notes: String = "") {
        daily = Daily(diary = diary, notes = notes)
        rule.runOnUiThread { rule.activity.enableEdgeToEdge() }
        rule.setContent {
            NutriTheme {
                NutriScaffold(emptyList(), daily, emptyList(), SyncState.Online, false, object : AppActions {
                    override fun setDiary(text: String) { daily = daily.copy(diary = text) }
                    override fun setNotes(text: String) { daily = daily.copy(notes = text) }
                })
            }
        }
        showKeyboard(0)
    }

    private fun showKeyboard(px: Int) {
        rule.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, 48, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, px))
                .setVisible(WindowInsetsCompat.Type.ime(), px > 0)
                .build()
            ViewCompat.dispatchApplyWindowInsets(rule.activity.window.decorView, insets)
        }
        rule.waitForIdle()
    }

    private fun field(text: String) = rule.onNode(hasSetTextAction() and hasText(text, substring = true))

    private fun assertCursorVisible(field: SemanticsNodeInteraction, offset: Int) {
        rule.waitForIdle()
        val layouts = mutableListOf<TextLayoutResult>()
        field.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val cursor = layouts.first().getCursorRect(offset)
        val top = field.fetchSemanticsNode().positionInRoot.y + 16 * 2 // margine interno del campo
        val screen = rule.activity.window.decorView.height
        val visible = 48f..(screen - keyboard).toFloat()
        assertTrue(
            "cursore ${top + cursor.top}..${top + cursor.bottom} fuori da $visible",
            top + cursor.top >= visible.start && top + cursor.bottom <= visible.endInclusive,
        )
    }

    private val longDiary = (1..40).joinToString("\n") { "Riga $it del diario" }

    @Test fun cursorAtEndStaysVisibleWhenKeyboardOpens() {
        launch(longDiary)
        val f = field("Riga 1 del")
        f.performScrollTo()
        f.performSemanticsAction(SemanticsActions.RequestFocus)
        f.performTextInputSelection(TextRange(longDiary.length))
        showKeyboard(keyboard)
        assertCursorVisible(f, longDiary.length)
    }

    @Test fun cursorInTheMiddleStaysVisible() {
        launch(longDiary)
        val f = field("Riga 1 del")
        f.performSemanticsAction(SemanticsActions.RequestFocus)
        val mid = longDiary.indexOf("Riga 22")
        f.performTextInputSelection(TextRange(mid))
        showKeyboard(keyboard)
        assertCursorVisible(f, mid)
    }

    @Test fun cursorFollowsWhileTypingNewLines() {
        launch("Pranzo")
        val f = field("Pranzo")
        f.performSemanticsAction(SemanticsActions.RequestFocus)
        f.performTextInputSelection(TextRange(6))
        showKeyboard(keyboard)
        repeat(25) { i ->
            field("Pranzo").performTextInput("\nalimento $i")
            assertCursorVisible(field("Pranzo"), daily.diary.length)
        }
        assertTrue(daily.diary.endsWith("alimento 24"))
    }

    @Test fun notesCursorVisible() {
        val notes = (1..20).joinToString("\n") { "Nota $it" }
        launch(longDiary, notes)
        val f = field("Nota 1")
        f.performSemanticsAction(SemanticsActions.RequestFocus)
        f.performTextInputSelection(TextRange(notes.length))
        showKeyboard(keyboard)
        assertCursorVisible(f, notes.length)
    }

    /** Il testo cambiato da fuori (es. "Aggiungi a Pranzo") deve comparire nel campo. */
    @Test fun externalChangesAreShown() {
        launch("Pranzo")
        field("Pranzo").performClick()
        rule.runOnUiThread { daily = daily.copy(diary = "[CENA]\n• Mela") }
        rule.waitForIdle()
        field("[CENA]").performTextInputSelection(TextRange(0))
        field("[CENA]").performTextInput("X")
        assertEquals("X[CENA]\n• Mela", daily.diary)
    }
}
