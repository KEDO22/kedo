package it.nutrisearch.app.data

import java.text.Normalizer

/**
 * Ricerca degli alimenti tollerante: ignora maiuscole, accenti, apostrofi e punteggiatura,
 * accetta singolare/plurale ("mele" trova "Mela") e un piccolo errore di battitura,
 * e ordina i risultati per pertinenza invece che alfabeticamente.
 */
class FoodSearch(foods: List<Food>) {

    private class Entry(
        val food: Food,
        val text: String,
        val words: List<String>,
        val compact: String,
        val emojis: Set<String>,
    )

    private val entries = foods.map { f ->
        val t = normalize(f.name)
        Entry(f, t, t.split(' ').filter { it.isNotEmpty() }, t.replace(" ", ""), emojis(f.name).toSet())
    }

    fun search(query: String): List<Food> {
        val q = normalize(query)
        val qWords = q.split(' ').filter { it.isNotEmpty() }
        // emoji cercate (es. 🇫🇷): devono essere tutte presenti nel nome
        val qEmojis = emojis(query)
        if (qWords.isEmpty() && qEmojis.isEmpty()) return emptyList()
        val qCompact = q.replace(" ", "")
        return entries.mapNotNull { e ->
            if (!e.emojis.containsAll(qEmojis)) return@mapNotNull null
            val sc = if (qWords.isEmpty()) 2 else score(e, q, qWords, qCompact)
            sc?.let { e to it }
        }
            .sortedWith(compareBy({ it.second }, { it.first.text.length }, { it.first.text }))
            .map { it.first.food }
    }

    /** Punteggio più basso = più pertinente; null = non corrisponde. */
    private fun score(e: Entry, q: String, qWords: List<String>, qCompact: String): Int? {
        if (e.text == q) return 0
        if (e.text.startsWith(q)) return 1
        var worst = 0
        for (w in qWords) {
            val s = wordScore(e, w) ?: return if (qCompact.length >= 4 && qCompact in e.compact) 6 else null
            worst = maxOf(worst, s)
        }
        // bonus se la prima parola dell'alimento inizia con la prima parola cercata
        val firstBonus = if (e.words.firstOrNull()?.startsWith(qWords.first()) == true) 0 else 1
        return 2 + worst * 2 + firstBonus
    }

    private fun wordScore(e: Entry, w: String): Int? {
        if (e.words.any { it.startsWith(w) }) return 0
        if (w in e.text) return 1
        val st = stem(w)
        if (st.length >= 3 && e.words.any { stem(it).startsWith(st) || it.startsWith(st) }) return 1
        if (w.length >= 5 && e.words.any { closeEnough(w, it) }) return 2
        return null
    }

    companion object {
        /** Si può cercare con almeno 2 lettere, oppure con una o più emoji. */
        fun isSearchable(query: String): Boolean =
            normalize(query).replace(" ", "").length >= 2 || emojis(query).isNotEmpty()

        /**
         * Divide il testo nelle sue emoji, tenendo insieme quelle composte:
         * bandiere (🇫🇷 = due lettere regionali), famiglie e mestieri uniti da ZWJ,
         * toni della pelle, tasti numerati (1️⃣) e bandiere regionali (🏴󠁧󠁢󠁳󠁣󠁴󠁿).
         * Le varianti "testo"/"emoji" dello stesso simbolo (❤ e ❤️) sono considerate uguali.
         */
        fun emojis(s: String): List<String> {
            val cps = s.codePoints().toArray()
            val out = mutableListOf<String>()
            var i = 0
            while (i < cps.size) {
                val c = cps[i]
                if (!isEmojiStart(c, cps.getOrNull(i + 1))) { i++; continue }
                val sb = StringBuilder().appendCodePoint(c)
                var j = i + 1
                if (isRegional(c)) {
                    if (j < cps.size && isRegional(cps[j])) { sb.appendCodePoint(cps[j]); j++ }
                } else {
                    while (j < cps.size) {
                        val n = cps[j]
                        when {
                            n == 0xFE0F || n == 0xFE0E -> j++ // selettore di variante: ignorato
                            n in 0x1F3FB..0x1F3FF || n == 0x20E3 || n in 0xE0020..0xE007F -> { sb.appendCodePoint(n); j++ }
                            n == 0x200D && j + 1 < cps.size -> { sb.appendCodePoint(n).appendCodePoint(cps[j + 1]); j += 2 }
                            else -> break
                        }
                    }
                }
                out += sb.toString()
                i = j
            }
            return out
        }

        private fun isRegional(c: Int) = c in 0x1F1E6..0x1F1FF

        private fun isEmojiStart(c: Int, next: Int?): Boolean = when {
            c in 0x1F000..0x1FAFF -> true                          // emoji, bandiere, cibo, simboli
            c in 0x2600..0x27BF -> true                            // simboli vari (☕ ❤ ✨ ⭐…)
            c in 0x2B00..0x2BFF || c in 0x2300..0x23FF -> true     // ⭐ ⬛ ⌚ ⏰…
            c == 0x00A9 || c == 0x00AE || c == 0x3030 || c == 0x303D -> next == 0xFE0F
            (c in 0x30..0x39 || c == 0x23 || c == 0x2A) -> next == 0x20E3 || (next == 0xFE0F) // 1️⃣ #️⃣
            else -> false
        }

        private val MARKS = Regex("\\p{M}+")
        private val NON_WORD = Regex("[^\\p{L}\\p{N}]+")

        /** minuscolo, senza accenti, punteggiatura/emoji -> spazi singoli */
        fun normalize(s: String): String =
            Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
                .replace(MARKS, "")
                .replace("'", "")
                .replace("’", "")
                .replace(NON_WORD, " ")
                .trim()

        /** Toglie la vocale finale: mela/mele -> mel, pomodori -> pomodor. */
        fun stem(w: String): String =
            if (w.length >= 4 && w.last() in "aeiou") w.dropLast(1) else w

        /** Al massimo un errore (lettera sbagliata, mancante, in più o due lettere scambiate). */
        fun closeEnough(q: String, word: String): Boolean {
            // confronta con la parola intera o con il suo inizio (si sta ancora scrivendo)
            val candidates = listOf(word, word.take(q.length), word.take(q.length + 1), word.take(q.length - 1))
            return candidates.any { it.length >= 4 && distance(q, it) <= 1 }
        }

        private fun distance(a: String, b: String): Int {
            if (kotlin.math.abs(a.length - b.length) > 1) return 2
            val d = Array(a.length + 1) { IntArray(b.length + 1) }
            for (i in 0..a.length) d[i][0] = i
            for (j in 0..b.length) d[0][j] = j
            for (i in 1..a.length) for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
                }
            }
            return d[a.length][b.length]
        }
    }
}
