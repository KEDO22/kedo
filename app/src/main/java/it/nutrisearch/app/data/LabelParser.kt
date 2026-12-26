package it.nutrisearch.app.data

import java.text.Normalizer
import kotlin.math.abs

/** Una riga di testo riconosciuta nella foto, con la sua posizione. */
data class OcrLine(
    val text: String,
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f,
    /** inclinazione della riga in gradi (foto un po' storta) */
    val angle: Float = 0f,
) {
    val centerX get() = (left + right) / 2
    val centerY get() = (top + bottom) / 2
    val height get() = bottom - top
}

data class LabelValues(
    val kcal: Double? = null,
    val fat: Double? = null,
    val satFat: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fiber: Double? = null,
    val protein: Double? = null,
    val salt: Double? = null,
    val basis: Basis? = null,
) {
    val count get() = listOf(kcal, fat, satFat, carbs, sugars, fiber, protein, salt).count { it != null }
}

/**
 * Legge una tabella nutrizionale riconosciuta con l'OCR.
 * Funziona sia con righe "Grassi 3,3 g" sia con tabelle a colonne (etichette a sinistra,
 * valori a destra): per ogni voce prende il primo valore a destra, cioè la colonna "per 100 g".
 * Riconosce le diciture in italiano, inglese, francese, spagnolo e tedesco.
 */
object LabelParser {

    private enum class Key { ENERGY, SAT_FAT, FAT, SUGARS, CARBS, FIBER, PROTEIN, SALT, SODIUM }

    // l'ordine conta: "saturi" prima di "grassi", "zuccheri" prima di "carboidrati".
    // Radici corte, così reggono gli errori dell'OCR ("Protelne", "Carboidratl"…).
    private val patterns = listOf(
        Key.SAT_FAT to Regex("""(?<!in)satur|gesatt|\bsat\b|\bsaturi"""),
        Key.FAT to Regex("""gras|\bfat\b|\bfats\b|lipid|\bfett\b"""),
        Key.SUGARS to Regex("""zucc|zuch|zuce|sugar|sucr|azuc|zucker"""),
        Key.CARBS to Regex("""carbo|carb\b|glucid|hidrat|kohlenh"""),
        Key.FIBER to Regex("""fibr|fiber|ballast"""),
        Key.PROTEIN to Regex("""\bprot|eiwei"""),
        Key.SALT to Regex("""\bsa[li][ef]\b|\bsal\b|\bsalt\b|\bsel\b|\bsalz\b"""),
        Key.SODIUM to Regex("""\bsodi|\bnatrium\b"""),
        Key.ENERGY to Regex("""energ|kcal|calor"""),
    )

    private val IGNORE = Regex("""insatur|monoinsat|polinsat|polioli|polyol|amido|starch|di cui:?\s*$""")
    private val NUMBER = Regex("""(<\s*)?(\d+(?:[.,]\d+)?)\s*(mg|g|q|kcal|kj)?""")
    private val KCAL = Regex("""(\d+(?:[.,]\d+)?)\s*kcal""")
    private val KCAL_AFTER = Regex("""kcal\s*:?\s*(\d+(?:[.,]\d+)?)""")

    fun normalize(s: String): String =
        Normalizer.normalize(s.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace('ß', 's')
            // "kcai", "kca1", "k cal" -> kcal ; "k j" -> kj
            .replace(Regex("""k\s?c\s?a\s?[l1i|]"""), "kcal")
            .replace(Regex("""\bk\s?j\b"""), "kj")
            // nelle parole: 1, l, | e ! scambiati con i ; 0 scambiato con o
            .replace(Regex("""(?<=\p{L})[1|!](?=\p{L})"""), "i")
            .replace(Regex("""(?<=\p{L}{2})[1|](?=\s|$)"""), "i")
            .replace(Regex("""(?<=\p{L})0(?=\p{L})"""), "o")
            // nei numeri: O al posto di 0, spazi intorno alla virgola
            .replace(Regex("""(?<=\d)o|o(?=[.,]\d)"""), "0")
            .replace(Regex("""(\d)\s*,\s*(\d)"""), "$1,$2")
            .replace(Regex("""(\d)\s+\.\s*(\d)"""), "$1.$2")

    /** Versione della riga usata per riconoscere l'etichetta: "protelne" -> "proteine". */
    private fun labelText(t: String) = t.replace(Regex("""(?<=\p{L})l(?=n)"""), "i")

    fun parse(raw: List<OcrLine>): LabelValues {
        val lines = raw.map { it.copy(text = normalize(it.text)) }.filter { it.text.isNotBlank() }
        val all = lines.joinToString("\n") { it.text }
        val found = mutableMapOf<Key, Double>()

        for (line in lines) {
            if (IGNORE.containsMatchIn(line.text)) continue
            // prima com'è, poi con le "l" lette al posto delle "i" ("Flbre", "Carboidratl")
            val (key, match) = listOf(labelText(line.text), line.text.replace('l', 'i')).firstNotNullOfOrNull { lt ->
                patterns.firstNotNullOfOrNull { (k, r) -> r.find(lt)?.let { k to it } }
            } ?: continue
            if (key in found) continue
            if (key == Key.ENERGY) {
                energy(line, lines, all)?.let { found[key] = it }
                continue
            }
            val after = line.text.substring(match.range.last + 1)
            val value = firstValue(after) ?: firstValue(rowText(line, lines)) ?: continue
            found[key] = value
        }

        if (Key.ENERGY !in found) {
            KCAL.find(all)?.let { num(it.groupValues[1]) }?.let { found[Key.ENERGY] = it }
        }

        fun ok(v: Double?, max: Double) = v?.takeIf { it in 0.0..max }
        val salt = found[Key.SALT] ?: found[Key.SODIUM]?.let { it * 2.5 }
        return sanitize(LabelValues(
            kcal = ok(found[Key.ENERGY], 950.0),
            fat = ok(found[Key.FAT], 100.0),
            satFat = ok(found[Key.SAT_FAT], 100.0),
            carbs = ok(found[Key.CARBS], 100.0),
            sugars = ok(found[Key.SUGARS], 100.0),
            fiber = ok(found[Key.FIBER], 100.0),
            protein = ok(found[Key.PROTEIN], 100.0),
            salt = ok(salt?.let { Math.round(it * 100) / 100.0 }, 100.0),
            basis = basis(all),
        ))
    }

    /** Scarta i valori impossibili (zuccheri > carboidrati, saturi > grassi, somma > 100 g). */
    fun sanitize(v: LabelValues): LabelValues {
        var r = v
        if (r.sugars != null && r.carbs != null && r.sugars!! > r.carbs!! + 0.05) r = r.copy(sugars = null)
        if (r.satFat != null && r.fat != null && r.satFat!! > r.fat!! + 0.05) r = r.copy(satFat = null)
        if (r.salt != null && r.salt!! > 30) r = r.copy(salt = null)
        return r
    }

    /** Kcal calcolate dai macronutrienti (4 carboidrati e proteine, 9 grassi, 2 fibre). */
    fun computedKcal(v: LabelValues): Double? {
        if (v.fat == null && v.carbs == null && v.protein == null) return null
        return 4 * (v.carbs ?: 0.0) + 4 * (v.protein ?: 0.0) + 9 * (v.fat ?: 0.0) + 2 * (v.fiber ?: 0.0)
    }

    /**
     * Testo delle righe che stanno alla stessa altezza, a destra dell'etichetta.
     * Per ogni colonna tiene solo la riga più allineata, così non si mescolano righe vicine.
     */
    private fun rowText(label: OcrLine, lines: List<OcrLine>): String {
        if (label.height <= 0f) return ""
        val slope = Math.tan(Math.toRadians(label.angle.toDouble())).toFloat()
        // altezza attesa della riga alla posizione x, se la foto è inclinata
        fun expectedY(x: Float) = label.centerY + slope * (x - label.centerX)
        val candidates = lines.filter {
            it !== label && it.left >= label.right - label.height &&
                abs(it.centerY - expectedY(it.centerX)) <= 0.7f * maxOf(label.height, it.height)
        }
        // righe che si sovrappongono in orizzontale = stessa colonna: si tiene la più vicina in altezza
        val chosen = mutableListOf<OcrLine>()
        for (c in candidates.sortedBy { abs(it.centerY - expectedY(it.centerX)) }) {
            if (chosen.none { it.left < c.right && c.left < it.right }) chosen += c
        }
        return chosen.sortedBy { it.left }.joinToString(" ") { it.text }
    }

    private fun firstValue(s: String): Double? {
        for (m in NUMBER.findAll(s)) {
            val unit = m.groupValues[3]
            if (unit == "kcal" || unit == "kj") continue
            val v = num(m.groupValues[2]) ?: continue
            // salta "100 g" o "100 ml" eventualmente rimasti dall'intestazione
            if (v == 100.0 && s.substring(m.range.last + 1).trimStart().startsWith("ml")) continue
            // "q" è quasi sempre una "g" letta male
            return if (unit == "mg") v / 1000 else v
        }
        return null
    }

    private fun energy(line: OcrLine, lines: List<OcrLine>, all: String): Double? {
        val row = line.text + " " + rowText(line, lines)
        KCAL.find(row)?.let { m -> num(m.groupValues[1])?.let { return it } }
        // "Energia kJ/kcal 1515/362": cerca la coppia kJ ≈ 4,18 × kcal
        val nums = Regex("""\d+(?:[.,]\d+)?""").findAll(row).mapNotNull { num(it.value) }.filter { it > 0 }.toList()
        for (i in 0 until nums.size - 1) {
            val r = nums[i] / nums[i + 1]
            if (r in 4.0..4.35) return nums[i + 1]
        }
        KCAL_AFTER.find(row)?.let { m -> num(m.groupValues[1])?.let { return it } }
        // kcal scritte su un'altra riga della tabella
        KCAL.find(all)?.let { m -> num(m.groupValues[1])?.let { return it } }
        // solo kJ: converte
        Regex("""(\d+(?:[.,]\d+)?)\s*kj""").find(row)?.let { m -> num(m.groupValues[1])?.let { return Math.round(it / 4.184).toDouble() } }
        return null
    }

    private fun basis(all: String): Basis {
        val ml = Regex("""100\s*ml""").find(all)?.range?.first
        val g = Regex("""100\s*g(?!r)""").find(all)?.range?.first
        return if (ml != null && (g == null || ml < g)) Basis.ML100 else Basis.G100
    }

    private fun num(s: String): Double? = s.replace(',', '.').toDoubleOrNull()
}
