package it.nutrisearch.app

import it.nutrisearch.app.data.Basis
import it.nutrisearch.app.data.LabelParser
import it.nutrisearch.app.data.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LabelParserTest {
    private fun inline(vararg l: String) = l.mapIndexed { i, t -> OcrLine(t, 0f, i * 40f, 600f, i * 40f + 30f) }

    /** Tabella a colonne: etichette in un blocco a sinistra, valori (100 g | porzione) a destra. */
    private fun table(rows: List<Triple<String, String, String>>): List<OcrLine> {
        val out = mutableListOf<OcrLine>()
        rows.forEachIndexed { i, (label, v100, vPor) ->
            val y = 100f + i * 50f
            out += OcrLine(label, 20f, y, 300f, y + 30f)
            if (v100.isNotEmpty()) out += OcrLine(v100, 400f, y + 3f, 520f, y + 31f)
            if (vPor.isNotEmpty()) out += OcrLine(vPor, 600f, y - 2f, 720f, y + 27f)
        }
        // l'OCR spesso restituisce prima tutta la colonna delle etichette e poi quella dei valori
        return out.sortedBy { it.left }
    }

    @Test fun simpleItalianLines() {
        val v = LabelParser.parse(inline(
            "Valori nutrizionali medi per 100 g",
            "Energia 1515 kJ / 362 kcal",
            "Grassi 3,3 g",
            "di cui acidi grassi saturi 1,1 g",
            "Carboidrati 18 g",
            "di cui zuccheri 2,5 g",
            "Fibre 3,6 g",
            "Proteine 61 g",
            "Sale 0,10 g",
        ))
        assertEquals(362.0, v.kcal); assertEquals(3.3, v.fat); assertEquals(1.1, v.satFat)
        assertEquals(18.0, v.carbs); assertEquals(2.5, v.sugars); assertEquals(3.6, v.fiber)
        assertEquals(61.0, v.protein); assertEquals(0.1, v.salt); assertEquals(Basis.G100, v.basis)
        assertEquals(8, v.count)
    }

    @Test fun columnTableTakesPer100Column() {
        val v = LabelParser.parse(table(listOf(
            Triple("Energia", "1946 kJ", "584 kJ"),
            Triple("", "465 kcal", "140 kcal"),
            Triple("Grassi", "20 g", "6,0 g"),
            Triple("di cui acidi grassi saturi", "9,8 g", "2,9 g"),
            Triple("di cui acidi grassi monoinsaturi", "6,1 g", "1,8 g"),
            Triple("Carboidrati", "61 g", "18 g"),
            Triple("di cui zuccheri", "24 g", "7,2 g"),
            Triple("Fibre", "3,2 g", "1,0 g"),
            Triple("Proteine", "6,9 g", "2,1 g"),
            Triple("Sale", "0,58 g", "0,17 g"),
        )))
        assertEquals(465.0, v.kcal); assertEquals(20.0, v.fat); assertEquals(9.8, v.satFat)
        assertEquals(61.0, v.carbs); assertEquals(24.0, v.sugars); assertEquals(3.2, v.fiber)
        assertEquals(6.9, v.protein); assertEquals(0.58, v.salt)
    }

    @Test fun drinkPer100mlWithKjKcalPairAndTraces() {
        val v = LabelParser.parse(inline(
            "Dichiarazione nutrizionale per 100 ml",
            "Energia kJ/kcal 121/29",
            "Grassi 1,6 g",
            "di cui saturi 0,3 g",
            "Carboidrati 0,9 g",
            "di cui zuccheri <0,5 g",
            "Fibre 0 g",
            "Proteine 3,2 g",
            "Sale 0,1O g",
        ))
        assertEquals(29.0, v.kcal); assertEquals(Basis.ML100, v.basis)
        assertEquals(0.5, v.sugars); assertEquals(0.0, v.fiber); assertEquals(0.1, v.salt)
    }

    @Test fun multilingualAndSodium() {
        val v = LabelParser.parse(inline(
            "Nutrition / Valeurs nutritionnelles per 100g",
            "Energy 2200 kJ 526 kcal",
            "Fat / Grassi 30 g",
            "of which saturates 4 g",
            "Carbohydrate 55 g",
            "of which sugars 3 g",
            "Protein 7 g",
            "Sodium 400 mg",
        ))
        assertEquals(526.0, v.kcal); assertEquals(30.0, v.fat); assertEquals(4.0, v.satFat)
        assertEquals(55.0, v.carbs); assertEquals(3.0, v.sugars); assertEquals(7.0, v.protein)
        assertEquals(1.0, v.salt)
    }

    @Test fun kcalOnlyAsKj() {
        val v = LabelParser.parse(inline("Energia 1046 kJ", "Proteine 10 g"))
        assertEquals(250.0, v.kcal)
    }

    @Test fun nothingFound() {
        val v = LabelParser.parse(inline("Ingredienti: farina, acqua, sale.", "Da consumarsi entro"))
        assertEquals(0, v.count); assertNull(v.kcal)
    }
}
