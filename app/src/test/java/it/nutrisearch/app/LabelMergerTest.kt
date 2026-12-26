package it.nutrisearch.app

import it.nutrisearch.app.data.Basis
import it.nutrisearch.app.data.ImageOps
import it.nutrisearch.app.data.LabelField
import it.nutrisearch.app.data.LabelMerger
import it.nutrisearch.app.data.LabelParser
import it.nutrisearch.app.data.LabelValues
import it.nutrisearch.app.data.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LabelMergerTest {
    private val good = LabelValues(kcal = 362.0, fat = 3.3, satFat = 1.1, carbs = 18.0, sugars = 2.5, fiber = 3.6, protein = 61.0, salt = 0.1, basis = Basis.G100)

    @Test fun majorityWinsAndFillsGaps() {
        val m = LabelMerger.merge(listOf(
            good,
            good.copy(fat = 3.39, salt = null),        // "3,3g" letto "3,39"
            good.copy(protein = null, sugars = 25.0),  // proteine mancanti, zuccheri sbagliati
            good.copy(kcal = null),
            LabelValues(),                              // passaggio senza risultati
        ))
        assertEquals(good, m.values)
        assertEquals(4, m.usefulReadings)
        assertTrue(LabelField.SALT !in m.uncertain)
    }

    @Test fun disagreementIsFlagged() {
        val m = LabelMerger.merge(listOf(good, good.copy(fat = 8.0), good.copy(fat = 33.0)))
        assertTrue(LabelField.FAT in m.uncertain)
        assertTrue(LabelField.KCAL !in m.uncertain)
    }

    @Test fun tieBrokenByCalories() {
        // 18*4 + 61*4 + 3,3*9 + 3,6*2 ≈ 353 ≈ 362 kcal: 3,3 è coerente, 33 no
        val m = LabelMerger.merge(listOf(good.copy(fat = 33.0), good))
        assertEquals(3.3, m.values.fat)
        assertTrue(LabelField.FAT in m.uncertain)
    }

    @Test fun valueSeenOnceInManyPassesIsFlagged() {
        val m = LabelMerger.merge(listOf(good.copy(fiber = null), good.copy(fiber = null), good))
        assertEquals(3.6, m.values.fiber)
        assertTrue(LabelField.FIBER in m.uncertain)
    }

    @Test fun impossibleValuesRemoved() {
        val v = LabelParser.sanitize(LabelValues(carbs = 10.0, sugars = 40.0, fat = 2.0, satFat = 5.0))
        assertNull(v.sugars); assertNull(v.satFat)
    }

    @Test fun ocrNoiseInLabels() {
        fun l(vararg t: String) = t.mapIndexed { i, s -> OcrLine(s, 0f, i * 40f, 600f, i * 40f + 30f) }
        val v = LabelParser.parse(l(
            "Energia 1515 kJ / 362 kcai",
            "Grass1 3,3 q",
            "d1 cui ac1di grassi satur1 1,1 g",
            "Carboidratl 18 g",
            "dl cui zuccherl 2,5 g",
            "Flbre 3,6 g",
            "Protelne 61 g",
            "Sa1e 0,1O g",
        ))
        assertEquals(362.0, v.kcal); assertEquals(3.3, v.fat); assertEquals(1.1, v.satFat)
        assertEquals(18.0, v.carbs); assertEquals(2.5, v.sugars); assertEquals(3.6, v.fiber)
        assertEquals(61.0, v.protein); assertEquals(0.1, v.salt)
    }

    @Test fun columnsWithUnevenHeightsAndTightRows() {
        // etichette alte 40px, valori alti 26px e un po' spostati: non deve prendere la riga sotto
        val lines = listOf(
            OcrLine("Grassi", 10f, 100f, 200f, 140f), OcrLine("12 g", 400f, 112f, 470f, 138f),
            OcrLine("di cui saturi", 10f, 150f, 260f, 190f), OcrLine("4,5 g", 400f, 158f, 470f, 184f),
            OcrLine("Carboidrati", 10f, 200f, 230f, 240f), OcrLine("50 g", 400f, 206f, 470f, 232f),
            OcrLine("di cui zuccheri", 10f, 250f, 280f, 290f), OcrLine("7 g", 400f, 262f, 470f, 288f),
        ).shuffled(java.util.Random(1))
        val v = LabelParser.parse(lines)
        assertEquals(12.0, v.fat); assertEquals(4.5, v.satFat); assertEquals(50.0, v.carbs); assertEquals(7.0, v.sugars)
    }

    @Test fun imageOps() {
        val gray = IntArray(100) { if (it % 10 < 5) 90 else 110 }
        val s = ImageOps.stretch(gray)
        assertEquals(0, s.min()); assertEquals(255, s.max())
        assertEquals(255 - s[0], ImageOps.invert(s)[0])
        // testo scuro (40) su sfondo chiaro (200) con un'ombra a destra (sfondo 120)
        val w = 60; val h = 40
        val img = IntArray(w * h) { i ->
            val x = i % w; val y = i / w
            val bg = if (x > 30) 120 else 200
            if (y in 18..21 && x % 6 < 3) bg - 80 else bg
        }
        val bin = ImageOps.adaptiveThreshold(img, w, h)
        assertEquals(0, bin[19 * w + 1]); assertEquals(0, bin[19 * w + 37])     // testo nero ovunque
        assertEquals(255, bin[5 * w + 5]); assertEquals(255, bin[5 * w + 50])   // sfondo bianco anche in ombra
        assertEquals(0xFF808080.toInt(), ImageOps.grayToArgb(intArrayOf(128))[0])
        assertEquals(76, ImageOps.toGray(intArrayOf(0xFFFF0000.toInt()))[0])
    }
}
