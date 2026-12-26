package it.nutrisearch.app.data

/** A cosa si riferiscono i valori nutrizionali di un alimento. */
enum class Basis(val key: String, val label: String) {
    G100("100g", "100 g"),
    ML100("100ml", "100 ml"),
    PIECE("pz", "1 pezzo");

    companion object {
        fun from(key: String?) = entries.firstOrNull { it.key == key } ?: G100
    }
}

data class Food(
    val id: String = "",
    val name: String = "",
    /** Descrizione testuale (per gli alimenti strutturati è generata automaticamente). */
    val desc: String = "",
    val basis: Basis = Basis.G100,
    /** Peso/volume di un pezzo, es. "45 g" (solo se basis = PIECE). */
    val portion: String = "",
    val kcal: Double? = null,
    val fat: Double? = null,
    val satFat: Double? = null,
    val carbs: Double? = null,
    val sugars: Double? = null,
    val fiber: Double? = null,
    val protein: Double? = null,
    val salt: Double? = null,
    val note: String = "",
) {
    val isStructured: Boolean
        get() = listOf(kcal, fat, satFat, carbs, sugars, fiber, protein, salt).any { it != null }

    /** Testo mostrato nella scheda e copiato nel diario. */
    val displayDesc: String
        get() = if (isStructured) NutritionText.describe(this) else desc

    fun toFields(): Map<String, Any?> = buildMap {
        put("name", name)
        put("desc", displayDesc) // la webapp legge ancora "desc"
        put("basis", basis.key)
        put("portion", portion)
        put("kcal", kcal); put("fat", fat); put("satFat", satFat)
        put("carbs", carbs); put("sugars", sugars); put("fiber", fiber)
        put("protein", protein); put("salt", salt)
        put("note", note)
    }

    companion object {
        fun fromDoc(d: Doc): Food {
            val f = d.fields
            fun num(k: String) = (f[k] as? Number)?.toDouble()
            return Food(
                id = d.id,
                name = f["name"] as? String ?: "",
                desc = f["desc"] as? String ?: "",
                basis = Basis.from(f["basis"] as? String),
                portion = f["portion"] as? String ?: "",
                kcal = num("kcal"), fat = num("fat"), satFat = num("satFat"),
                carbs = num("carbs"), sugars = num("sugars"), fiber = num("fiber"),
                protein = num("protein"), salt = num("salt"),
                note = f["note"] as? String ?: "",
            )
        }
    }
}

data class WaterEntry(val amount: Int, val time: String, val id: Long)

data class Daily(
    val diary: String = "",
    val notes: String = "",
    val waterTotal: Int = 0,
    val waterGoal: Int = 2000,
    val waterLog: List<WaterEntry> = emptyList(),
) {
    fun field(key: String): Any? = when (key) {
        K_DIARY -> diary
        K_NOTES -> notes
        K_WATER_TOTAL -> waterTotal.toLong()
        K_WATER_GOAL -> waterGoal.toLong()
        K_WATER_LOG -> waterLog.map { mapOf("amount" to it.amount.toLong(), "time" to it.time, "id" to it.id) }
        else -> null
    }

    /** Sostituisce i campi presenti in [f] (formato Firestore decodificato). */
    fun merge(f: Map<String, Any?>, skip: Set<String> = emptySet()): Daily {
        var d = this
        fun has(k: String) = k in f && k !in skip
        if (has(K_DIARY)) d = d.copy(diary = f[K_DIARY] as? String ?: "")
        if (has(K_NOTES)) d = d.copy(notes = f[K_NOTES] as? String ?: "")
        if (has(K_WATER_TOTAL)) d = d.copy(waterTotal = (f[K_WATER_TOTAL] as? Number)?.toInt() ?: 0)
        if (has(K_WATER_GOAL)) d = d.copy(waterGoal = (f[K_WATER_GOAL] as? Number)?.toInt()?.takeIf { it > 0 } ?: 2000)
        if (has(K_WATER_LOG)) d = d.copy(
            waterLog = (f[K_WATER_LOG] as? List<*>).orEmpty().mapNotNull { e ->
                val m = e as? Map<*, *> ?: return@mapNotNull null
                WaterEntry(
                    amount = (m["amount"] as? Number)?.toInt() ?: 0,
                    time = m["time"] as? String ?: "",
                    id = (m["id"] as? Number)?.toLong() ?: 0L,
                )
            },
        )
        return d
    }

    fun toFields(keys: Collection<String> = ALL_KEYS) = keys.associateWith { field(it) }

    companion object {
        const val K_DIARY = "dailyDiary"
        const val K_NOTES = "notes"
        const val K_WATER_TOTAL = "waterTotal"
        const val K_WATER_GOAL = "waterGoal"
        const val K_WATER_LOG = "waterLog"
        val ALL_KEYS = listOf(K_DIARY, K_NOTES, K_WATER_TOTAL, K_WATER_GOAL, K_WATER_LOG)
    }
}

data class HistoryEntry(
    val id: String,
    val date: String,
    val timestamp: String,
    val water: Int,
    val meals: String,
) {
    fun toFields(): Map<String, Any?> = mapOf(
        "date" to date,
        "timestamp" to Timestamp(timestamp),
        "water" to water.toLong(),
        "meals" to meals,
    )

    companion object {
        fun fromDoc(d: Doc) = HistoryEntry(
            id = d.id,
            date = d.fields["date"] as? String ?: "",
            timestamp = when (val t = d.fields["timestamp"]) {
                is Timestamp -> t.iso
                is String -> t
                else -> ""
            },
            water = (d.fields["water"] as? Number)?.toInt() ?: 0,
            meals = d.fields["meals"] as? String ?: "",
        )
    }
}

enum class Meal(val key: String, val label: String, val emoji: String) {
    COLAZIONE("COLAZIONE", "Colazione", "☕"),
    PRANZO("PRANZO", "Pranzo", "🍝"),
    CENA("CENA", "Cena", "🥗"),
    SPUNTINO("SPUNTINO", "Spuntino", "🍎"),
}

val UNITS = listOf("g", "ml", "pz", "cucchiaio", "cucchiai", "cucchiaino", "cucchiaini", "mestolo", "mestoli")
