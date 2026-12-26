package it.nutrisearch.app

import it.nutrisearch.app.data.Basis
import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.Meal
import it.nutrisearch.app.data.NutritionText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NutritionTextTest {
    private val spirulina = Food(name = "Alga spirulina in pastiglie", kcal = 362.0, carbs = 18.0, fat = 3.3, protein = 61.0)

    @Test fun formatsItalianNumbers() {
        assertEquals("3,3", NutritionText.fmt(3.3))
        assertEquals("61", NutritionText.fmt(61.0))
        assertEquals("0,25", NutritionText.fmt(0.25))
    }

    @Test fun describesStructuredFood() {
        assertEquals(
            "Valori per 100 g: 362 kcal - 3,3 g grassi - 18 g carboidrati - 61 g proteine.",
            spirulina.displayDesc,
        )
        val milk = Food(name = "Latte di soia", basis = Basis.ML100, kcal = 29.0, fat = 1.6, carbs = 0.9, sugars = 0.2, fiber = 0.0, protein = 3.2, note = "Senza zuccheri aggiunti.")
        assertEquals(
            "Valori per 100 ml: 29 kcal - 1,6 g grassi - 0,9 g carboidrati (di cui 0,2 g zuccheri) - 0 g fibre - 3,2 g proteine. Senza zuccheri aggiunti.",
            milk.displayDesc,
        )
        val piece = Food(name = "Wakame", basis = Basis.PIECE, portion = "45 g", kcal = 20.0)
        assertEquals("Valori per 1 pezzo (45 g): 20 kcal.", piece.displayDesc)
    }

    @Test fun legacyFoodKeepsDescription() {
        val f = Food(name = "Anacardi", desc = "valori per 100 g: 600 kcal")
        assertEquals("valori per 100 g: 600 kcal", f.displayDesc)
    }

    @Test fun diaryLineMatchesWebFormat() {
        assertEquals(
            "• 2 g di Alga spirulina in pastiglie | Valori per 100 g: 362 kcal - 3,3 g grassi - 18 g carboidrati - 61 g proteine.",
            NutritionText.diaryLine(spirulina, "2", "g"),
        )
        assertEquals(
            "• Alga spirulina in pastiglie | Valori per 100 g: 362 kcal - 3,3 g grassi - 18 g carboidrati - 61 g proteine.",
            NutritionText.diaryLine(spirulina, "", "g"),
        )
    }

    @Test fun insertsIntoCorrectMealSection() {
        var d = ""
        d = NutritionText.insertInDiary(d, Meal.COLAZIONE, "• a")
        assertEquals("[COLAZIONE]\n• a\n", d)
        d = NutritionText.insertInDiary(d, Meal.PRANZO, "• b")
        assertEquals("[COLAZIONE]\n• a\n\n[PRANZO]\n• b\n", d)
        d = NutritionText.insertInDiary(d, Meal.COLAZIONE, "• c")
        assertEquals("[COLAZIONE]\n• a\n• c\n\n[PRANZO]\n• b\n", d)
        d = NutritionText.insertInDiary(d, Meal.PRANZO, "• e")
        assertEquals("[COLAZIONE]\n• a\n• c\n\n[PRANZO]\n• b\n• e\n", d)
    }

    @Test fun insertKeepsFreeTextAbove() {
        val d = NutritionText.insertInDiary("Cappuccino decaffeinato.", Meal.COLAZIONE, "• a")
        assertEquals("Cappuccino decaffeinato.\n\n[COLAZIONE]\n• a\n", d)
    }

    @Test fun parsesLegacyDescriptions() {
        val a = NutritionText.parseLegacy("valori per 100 g: 362 kcal - 18 g carboidrati - 3,3 g grassi - 61 g proteine.")
        assertEquals(362.0, a.kcal!!, 0.0); assertEquals(18.0, a.carbs!!, 0.0)
        assertEquals(3.3, a.fat!!, 0.0); assertEquals(61.0, a.protein!!, 0.0)
        assertEquals(Basis.G100, a.basis)

        val b = NutritionText.parseLegacy("Valori per 100g: 29 kcal - 1,6g grassi - 0,9 g carboidrati - 0 g fibre - 3,2 g proteine.")
        assertEquals(1.6, b.fat!!, 0.0); assertEquals(0.0, b.fiber!!, 0.0); assertEquals(3.2, b.protein!!, 0.0)

        val c = NutritionText.parseLegacy("125g | 85 kcal, 3.6g Pro")
        assertEquals(85.0, c.kcal!!, 0.0); assertEquals(3.6, c.protein!!, 0.0)

        val d = NutritionText.parseLegacy("Grassi 10 g di cui saturi 2 g, latte 100 ml")
        assertEquals(10.0, d.fat!!, 0.0); assertEquals(2.0, d.satFat!!, 0.0); assertEquals(Basis.ML100, d.basis)
    }

    @Test fun estimatesKcal() {
        assertEquals(7.24, NutritionText.estimateKcal(spirulina, 2.0, "g")!!, 1e-9)
        assertNull(NutritionText.estimateKcal(spirulina, 2.0, "cucchiaio"))
    }
}
