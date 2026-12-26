package it.nutrisearch.app

import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.FoodSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoodSearchTest {
    private val names = listOf(
        "Крупа гречана saraceno (Петраківські КРУПИ)",
        "Acqua tonica",
        "Aglio a spicchi sott'olio (Coelsanus)",
        "Albume (Esselunga - bottiglia) 🍳",
        "Albume AIA 🍳 (cartoccio 450g)",
        "Alga spirulina in pastiglie 🪸🐟🌿",
        "Alghe wakame scondite 🪸 (cena al sushi) da 45g",
        "Anacardi",
        "Bambù e funghi saltati 🎍🍄 (cena al sushi)",
        "Caffè decaffeinato",
        "Mela",
        "Pomodoro",
        "Pane con uova e albume",
        "Uova intere",
        "Yogurt Soia Bianco (Primia)",
    )
    private val s = FoodSearch(names.mapIndexed { i, n -> Food(id = "$i", name = n) })
    private fun q(x: String) = s.search(x).map { it.name }

    @Test fun ignoresCaseAccentsAndEmoji() {
        assertEquals("Caffè decaffeinato", q("caffe").first())
        assertEquals("Bambù e funghi saltati 🎍🍄 (cena al sushi)", q("BAMBU").first())
        assertEquals("Alga spirulina in pastiglie 🪸🐟🌿", q("spirulina").single())
    }

    @Test fun apostrophesAndJoinedWords() {
        assertTrue(q("sottolio").contains("Aglio a spicchi sott'olio (Coelsanus)"))
        assertTrue(q("sott olio").contains("Aglio a spicchi sott'olio (Coelsanus)"))
    }

    @Test fun singularPlural() {
        assertTrue(q("mele").contains("Mela"))
        assertTrue(q("pomodori").contains("Pomodoro"))
        assertTrue(q("uovo").contains("Uova intere"))
    }

    @Test fun smallTypos() {
        assertTrue(q("spirulna").contains("Alga spirulina in pastiglie 🪸🐟🌿"))
        assertTrue(q("anacrdi").contains("Anacardi"))
        assertTrue(q("yougrt").isEmpty() || q("yogurtt").contains("Yogurt Soia Bianco (Primia)"))
    }

    @Test fun ranksStartsWithFirst() {
        // "uova": prima l'alimento che inizia con uova, poi quello che la contiene
        assertEquals(listOf("Uova intere", "Pane con uova e albume"), q("uova").take(2))
        assertTrue(q("albume").take(2).all { it.startsWith("Albume") })
        assertEquals("Pane con uova e albume", q("albume").last())
    }

    @Test fun multipleWordsAnyOrder() {
        assertEquals("Albume AIA 🍳 (cartoccio 450g)", q("aia albume").single())
        assertEquals(listOf("Alghe wakame scondite 🪸 (cena al sushi) da 45g", "Bambù e funghi saltati 🎍🍄 (cena al sushi)"), q("sushi").sorted())
    }

    @Test fun otherAlphabets() {
        assertTrue(q("saraceno").first().startsWith("Крупа"))
        assertTrue(q("крупа").first().startsWith("Крупа"))
    }

    @Test fun noFalsePositives() {
        assertTrue(q("pizza").isEmpty())
        assertTrue(q("   ").isEmpty())
    }
}
