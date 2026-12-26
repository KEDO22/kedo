package it.nutrisearch.app.data

import kotlin.math.abs
import kotlin.math.round

/** I campi della tabella nutrizionale, con nome del campo nel modulo. */
enum class LabelField(val key: String) {
    KCAL("kcal"), FAT("fat"), SAT_FAT("satFat"), CARBS("carbs"),
    SUGARS("sugars"), FIBER("fiber"), PROTEIN("protein"), SALT("salt");

    fun get(v: LabelValues): Double? = when (this) {
        KCAL -> v.kcal; FAT -> v.fat; SAT_FAT -> v.satFat; CARBS -> v.carbs
        SUGARS -> v.sugars; FIBER -> v.fiber; PROTEIN -> v.protein; SALT -> v.salt
    }

    fun set(v: LabelValues, x: Double?): LabelValues = when (this) {
        KCAL -> v.copy(kcal = x); FAT -> v.copy(fat = x); SAT_FAT -> v.copy(satFat = x); CARBS -> v.copy(carbs = x)
        SUGARS -> v.copy(sugars = x); FIBER -> v.copy(fiber = x); PROTEIN -> v.copy(protein = x); SALT -> v.copy(salt = x)
    }
}

data class MergedLabel(
    val values: LabelValues,
    /** campi su cui le letture non erano d'accordo, o trovati una volta sola */
    val uncertain: Set<LabelField>,
    /** quante letture hanno trovato almeno un valore */
    val usefulReadings: Int,
)

/**
 * Unisce più letture della stessa etichetta (passaggi diversi della foto, o più foto):
 * per ogni campo vince il valore letto più volte; a parità sceglie quello più coerente
 * con le calorie, e i campi incerti vengono segnalati.
 */
object LabelMerger {

    fun merge(readings: List<LabelValues>): MergedLabel {
        val useful = readings.filter { it.count > 0 }
        if (useful.isEmpty()) return MergedLabel(LabelValues(), emptySet(), 0)

        var result = LabelValues()
        val uncertain = mutableSetOf<LabelField>()
        val ties = mutableMapOf<LabelField, List<Double>>()

        for (f in LabelField.entries) {
            val cands = useful.mapNotNull { f.get(it) }.map { round(it * 100) / 100 }
            if (cands.isEmpty()) continue
            val counts = cands.groupingBy { it }.eachCount()
            val best = counts.values.max()
            val top = counts.filterValues { it == best }.keys.toList()
            if (top.size == 1) result = f.set(result, top[0]) else ties[f] = top
            val disagree = counts.size > 1 && best.toDouble() / cands.size < 0.67
            val weak = best == 1 && useful.size >= 3
            if (disagree || weak || top.size > 1) uncertain += f
        }

        // pareggi: si prova ogni candidato e si tiene quello più coerente con le kcal
        for ((f, cands) in ties) {
            result = f.set(result, cands.minBy { c -> energyError(f.set(result, c)) ?: 0.0 })
        }

        result = LabelParser.sanitize(result)
        val basis = useful.mapNotNull { it.basis }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
        return MergedLabel(result.copy(basis = basis), uncertain.filter { it.get(result) != null }.toSet(), useful.size)
    }

    /** Differenza tra kcal dichiarate e kcal calcolate dai macronutrienti. */
    private fun energyError(v: LabelValues): Double? {
        val k = v.kcal ?: return null
        val c = LabelParser.computedKcal(v) ?: return null
        return abs(k - c)
    }
}
