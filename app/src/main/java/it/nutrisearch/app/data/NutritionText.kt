package it.nutrisearch.app.data

import java.math.BigDecimal
import java.math.RoundingMode

/** Generazione e lettura dei testi nutrizionali (formato che lei incolla in ChatGPT). */
object NutritionText {

    /** 3.30 -> "3,3", 61.0 -> "61" */
    fun fmt(v: Double): String {
        val bd = BigDecimal(v).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString().replace('.', ',')
    }

    fun header(f: Food): String = when (f.basis) {
        Basis.PIECE -> "Valori per 1 pezzo" + (f.portion.trim().takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: "")
        else -> "Valori per ${f.basis.label}"
    }

    fun describe(f: Food): String {
        val parts = buildList {
            f.kcal?.let { add("${fmt(it)} kcal") }
            f.fat?.let { fat ->
                add("${fmt(fat)} g grassi" + (f.satFat?.let { " (di cui ${fmt(it)} g saturi)" } ?: ""))
            } ?: f.satFat?.let { add("${fmt(it)} g grassi saturi") }
            f.carbs?.let { c ->
                add("${fmt(c)} g carboidrati" + (f.sugars?.let { " (di cui ${fmt(it)} g zuccheri)" } ?: ""))
            } ?: f.sugars?.let { add("${fmt(it)} g zuccheri") }
            f.fiber?.let { add("${fmt(it)} g fibre") }
            f.protein?.let { add("${fmt(it)} g proteine") }
            f.salt?.let { add("${fmt(it)} g sale") }
        }
        val note = f.note.trim()
        return buildString {
            append(header(f)).append(": ").append(parts.joinToString(" - ")).append('.')
            if (note.isNotEmpty()) append(' ').append(note)
        }
    }

    fun parseNumber(s: String): Double? =
        s.trim().replace(',', '.').takeIf { it.isNotEmpty() }?.toDoubleOrNull()?.takeIf { it >= 0 }

    private const val NUM = """(\d+(?:[.,]\d+)?)"""

    /**
     * Prova a leggere i valori da una descrizione scritta a mano
     * (es. "valori per 100 g: 362 kcal - 18 g carboidrati - 3,3 g grassi - 61 g proteine").
     * Serve solo a precompilare i campi quando si modifica un alimento vecchio.
     */
    fun parseLegacy(desc: String): Food {
        val t = desc.lowercase()
        fun find(vararg names: String): Double? {
            for (n in names) {
                Regex("""$NUM\s*g\s*(?:di\s+)?$n""").find(t)?.let { return parseNumber(it.groupValues[1]) }
                Regex("""$n\s*:?\s*$NUM\s*g""").find(t)?.let { return parseNumber(it.groupValues[1]) }
            }
            return null
        }
        val kcal = Regex("""$NUM\s*kcal""").find(t)?.let { parseNumber(it.groupValues[1]) }
            ?: Regex("""kcal\s*:?\s*$NUM""").find(t)?.let { parseNumber(it.groupValues[1]) }
        val basis = when {
            Regex("""100\s*ml""").containsMatchIn(t) -> Basis.ML100
            Regex("""100\s*g""").containsMatchIn(t) -> Basis.G100
            Regex("""(?:pezzo|porzione|pz|confezione)""").containsMatchIn(t) -> Basis.PIECE
            else -> Basis.G100
        }
        return Food(
            basis = basis,
            kcal = kcal,
            fat = find("grassi(?!\\s*saturi)", "lipidi"),
            satFat = find("(?:grassi\\s+)?saturi"),
            carbs = find("carboidrati", "carbo"),
            sugars = find("zuccheri"),
            fiber = find("fibre", "fibra"),
            protein = find("proteine", "pro\\b", "prot"),
            salt = find("sale"),
        )
    }

    /** Stima delle kcal per la quantità scelta, se le unità sono compatibili. */
    fun estimateKcal(f: Food, qty: Double?, unit: String): Double? {
        val k = f.kcal ?: return null
        if (qty == null || qty <= 0) return null
        return when {
            f.basis == Basis.G100 && unit == "g" -> k * qty / 100
            f.basis == Basis.ML100 && unit == "ml" -> k * qty / 100
            f.basis == Basis.PIECE && unit == "pz" -> k * qty
            else -> null
        }
    }

    /** Riga del diario, nello stesso formato della webapp. */
    fun diaryLine(f: Food, qty: String, unit: String): String {
        val q = qty.trim()
        val amount = if (q.isNotEmpty()) "$q $unit di " else ""
        val d = f.displayDesc.trim()
        return "• $amount${f.name}" + (if (d.isNotEmpty()) " | $d" else "")
    }

    /**
     * Inserisce [line] nella sezione [meal] del diario: se la sezione esiste la riga va
     * in fondo a quella sezione, altrimenti viene creata una nuova sezione in coda.
     */
    fun insertInDiary(diary: String, meal: Meal, line: String): String {
        val header = "[${meal.key}]"
        val lines = diary.trimEnd().lines().toMutableList().let { if (it.size == 1 && it[0].isEmpty()) mutableListOf() else it }
        val hIdx = lines.indexOfFirst { it.trim().equals(header, ignoreCase = true) }
        if (hIdx < 0) {
            if (lines.isNotEmpty()) lines += ""
            lines += header
            lines += line
            return lines.joinToString("\n") + "\n"
        }
        var next = lines.size
        for (i in hIdx + 1 until lines.size) {
            if (Regex("""^\s*\[[A-ZÀ-Ü ]+]\s*$""").matches(lines[i])) { next = i; break }
        }
        var insertAt = next
        while (insertAt > hIdx + 1 && lines[insertAt - 1].isBlank()) insertAt--
        lines.add(insertAt, line)
        return lines.joinToString("\n") + "\n"
    }
}
