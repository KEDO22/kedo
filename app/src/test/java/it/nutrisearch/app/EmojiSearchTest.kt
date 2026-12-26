package it.nutrisearch.app

import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.FoodSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiSearchTest {
    private val names = listOf(
        "Brie 🇫🇷🧀",
        "Croissant al burro 🇫🇷🥐",
        "Parmigiano 🇮🇹🧀",
        "Albume AIA 🍳 (cartoccio 450g)",
        "Alga spirulina in pastiglie 🪸🐟🌿",
        "Pasta 🇮🇹🇫🇷",            // due bandiere attaccate
        "Feta 🇬🇷",
        "Tè verde ☕️ 🍵",           // ☕ con selettore di variante
        "Barretta ❤",               // cuore senza selettore
        "Pane della nonna 👩‍🍳",      // emoji composta con ZWJ
        "Uova bio 1️⃣",
        "Mela",
    )
    private val s = FoodSearch(names.mapIndexed { i, n -> Food(id = "$i", name = n) })
    private fun q(x: String) = s.search(x).map { it.name }.toSet()

    @Test fun flagFindsAllFoodsWithThatFlag() {
        assertEquals(setOf("Brie 🇫🇷🧀", "Croissant al burro 🇫🇷🥐", "Pasta 🇮🇹🇫🇷"), q("🇫🇷"))
        assertEquals(setOf("Parmigiano 🇮🇹🧀", "Pasta 🇮🇹🇫🇷"), q("🇮🇹"))
    }

    @Test fun adjacentFlagsDoNotCreateFalseFlags() {
        // 🇮🇹🇫🇷 contiene in mezzo le lettere T e F: non deve trovare la bandiera 🇹🇫
        assertTrue(q("🇹🇫").isEmpty())
        // 🇬🇷 (Grecia) non deve trovare 🇫🇷 né viceversa
        assertEquals(setOf("Feta 🇬🇷"), q("🇬🇷"))
    }

    @Test fun emojiAndWordsTogether() {
        assertEquals(setOf("Brie 🇫🇷🧀"), q("🇫🇷 brie"))
        assertEquals(setOf("Brie 🇫🇷🧀"), q("brie🇫🇷"))
        assertEquals(setOf("Brie 🇫🇷🧀", "Parmigiano 🇮🇹🧀"), q("🧀"))
        assertEquals(setOf("Brie 🇫🇷🧀"), q("🧀🇫🇷"))   // più emoji: tutte devono esserci, in qualsiasi ordine
        assertTrue(q("🇫🇷 mela").isEmpty())
    }

    @Test fun variantsAndComposedEmoji() {
        assertEquals(setOf("Tè verde ☕️ 🍵"), q("☕"))
        assertEquals(setOf("Barretta ❤"), q("❤️"))
        assertEquals(setOf("Pane della nonna 👩‍🍳"), q("👩‍🍳"))
        assertEquals(setOf("Uova bio 1️⃣"), q("1️⃣"))
        assertEquals(setOf("Alga spirulina in pastiglie 🪸🐟🌿"), q("🐟"))
    }

    @Test fun searchableWithSingleEmoji() {
        assertTrue(FoodSearch.isSearchable("🇫🇷"))
        assertTrue(FoodSearch.isSearchable("🧀"))
        assertTrue(FoodSearch.isSearchable("me"))
        assertFalse(FoodSearch.isSearchable("m"))
        assertFalse(FoodSearch.isSearchable("  "))
    }

    @Test fun splitsClusters() {
        assertEquals(listOf("🇮🇹", "🇫🇷"), FoodSearch.emojis("Pasta 🇮🇹🇫🇷"))
        assertEquals(listOf("👩‍🍳"), FoodSearch.emojis("👩‍🍳"))
        assertEquals(listOf("👍🏽"), FoodSearch.emojis("ok 👍🏽"))
        assertTrue(FoodSearch.emojis("Albume (Esselunga) 450g 100% – sott'olio").isEmpty())
    }
}
