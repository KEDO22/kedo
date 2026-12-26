package it.nutrisearch.app.data

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.text.Collator
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale

enum class SyncState { Loading, Online, Offline }
enum class ThemeMode { System, Light, Dark }

/** Messaggio per la snackbar, con eventuale azione "Annulla". */
data class UiEvent(val message: String, val undo: (suspend () -> Unit)? = null)

class AppViewModel(app: Application) : AndroidViewModel(app) {

    private val db = Firestore(PROJECT_ID, API_KEY)
    private val prefs = app.getSharedPreferences("nutrisearch", Context.MODE_PRIVATE)
    private val collator = Collator.getInstance(Locale.ITALIAN).apply { strength = Collator.PRIMARY }

    private val _foods = MutableStateFlow(loadFoodsCache())
    val foods: StateFlow<List<Food>> = _foods

    private val _daily = MutableStateFlow(loadDailyCache())
    val daily: StateFlow<Daily> = _daily

    private val _history = MutableStateFlow(loadHistoryCache())
    val history: StateFlow<List<HistoryEntry>> = _history

    private val _sync = MutableStateFlow(SyncState.Loading)
    val sync: StateFlow<SyncState> = _sync

    private val _theme = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString("theme", null) ?: "") }.getOrDefault(ThemeMode.System),
    )
    val theme: StateFlow<ThemeMode> = _theme

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events

    /** Campi di settings/daily modificati in locale e non ancora inviati al cloud. */
    private val pending = prefs.getStringSet("pending", emptySet())!!.toMutableSet()
    private val flushMutex = Mutex()
    private var flushJob: Job? = null

    // ---------------------------------------------------------------- sync

    fun refresh() {
        viewModelScope.launch {
            _sync.value = SyncState.Loading
            try {
                flushNow()
                val f = async { db.list("foods") }
                val h = async { db.list("history") }
                val d = async { db.get("settings/daily") }
                setFoods(f.await().map(Food::fromDoc))
                setHistory(h.await().map(HistoryEntry::fromDoc))
                d.await()?.let { doc ->
                    _daily.update { it.merge(doc.fields, skip = pending.toSet()) }
                    saveDailyCache()
                }
                _sync.value = SyncState.Online
            } catch (e: Exception) {
                _sync.value = SyncState.Offline
            }
        }
    }

    private fun scheduleFlush(delayMs: Long = 700) {
        flushJob?.cancel()
        flushJob = viewModelScope.launch {
            delay(delayMs)
            try {
                flushNow()
                _sync.value = SyncState.Online
            } catch (e: Exception) {
                _sync.value = SyncState.Offline
            }
        }
    }

    private suspend fun flushNow() = flushMutex.withLock {
        if (pending.isEmpty()) return@withLock
        val keys = pending.toList()
        val sent = _daily.value.toFields(keys)
        db.patch("settings/daily", sent, keys)
        val now = _daily.value
        keys.forEach { k -> if (now.field(k) == sent[k]) pending.remove(k) }
        prefs.edit().putStringSet("pending", pending.toSet()).apply()
    }

    private fun updateDaily(vararg keys: String, transform: (Daily) -> Daily) {
        _daily.update(transform)
        pending += keys
        prefs.edit().putStringSet("pending", pending.toSet()).apply()
        saveDailyCache()
        scheduleFlush()
    }

    private fun emit(msg: String, undo: (suspend () -> Unit)? = null) {
        _events.tryEmit(UiEvent(msg, undo))
    }

    private suspend fun <T> online(block: suspend () -> T): T? = try {
        block().also { _sync.value = SyncState.Online }
    } catch (e: Exception) {
        _sync.value = SyncState.Offline
        emit("Connessione assente: riprova tra poco ☁️")
        null
    }

    // ---------------------------------------------------------------- tema

    fun setTheme(mode: ThemeMode) {
        _theme.value = mode
        prefs.edit().putString("theme", mode.name).apply()
    }

    // ---------------------------------------------------------------- diario

    fun setDiary(text: String) = updateDaily(Daily.K_DIARY) { it.copy(diary = text) }

    fun addToDiary(food: Food, qty: String, unit: String, meal: Meal) {
        val before = _daily.value.diary
        val line = NutritionText.diaryLine(food, qty, unit)
        setDiary(NutritionText.insertInDiary(before, meal, line))
        emit("Aggiunto a ${meal.label} ${meal.emoji}") { setDiary(before) }
    }

    fun clearDiary() {
        val before = _daily.value.diary
        if (before.isEmpty()) return
        setDiary("")
        emit("Diario svuotato") { setDiary(before) }
    }

    fun setNotes(text: String) = updateDaily(Daily.K_NOTES) { it.copy(notes = text) }

    fun clearNotes() {
        val before = _daily.value.notes
        if (before.isEmpty()) return
        setNotes("")
        emit("Note cancellate") { setNotes(before) }
    }

    fun notesToDiary() {
        val d = _daily.value
        if (d.notes.isBlank()) return
        val before = d.diary
        var txt = before
        if (txt.isNotEmpty() && !txt.endsWith("\n")) txt += "\n"
        setDiary(txt + d.notes + "\n")
        emit("Note aggiunte al diario") { setDiary(before) }
    }

    // ---------------------------------------------------------------- acqua

    fun addWater(amount: Int) {
        val time = SimpleDateFormat("HH:mm", Locale.ITALIAN).format(Date())
        updateDaily(Daily.K_WATER_TOTAL, Daily.K_WATER_LOG) {
            it.copy(
                waterTotal = (it.waterTotal + amount).coerceAtLeast(0),
                waterLog = listOf(WaterEntry(amount, time, System.currentTimeMillis())) + it.waterLog,
            )
        }
    }

    fun resetWater() {
        val before = _daily.value
        updateDaily(Daily.K_WATER_TOTAL, Daily.K_WATER_LOG) { it.copy(waterTotal = 0, waterLog = emptyList()) }
        emit("Acqua azzerata") {
            updateDaily(Daily.K_WATER_TOTAL, Daily.K_WATER_LOG) {
                it.copy(waterTotal = before.waterTotal, waterLog = before.waterLog)
            }
        }
    }

    fun setWaterGoal(goal: Int) {
        if (goal <= 0) return
        updateDaily(Daily.K_WATER_GOAL) { it.copy(waterGoal = goal) }
    }

    // ---------------------------------------------------------------- alimenti

    /** Salva (crea o aggiorna) un alimento. Ritorna true se è andato a buon fine. */
    suspend fun saveFood(food: Food): Boolean {
        val f = food.copy(name = food.name.trim(), desc = food.displayDesc)
        return if (f.id.isEmpty()) {
            val doc = online { db.create("foods", f.toFields()) } ?: return false
            setFoods(_foods.value + f.copy(id = doc.id))
            emit("Salvato “${f.name}” ✨")
            true
        } else {
            online { db.patch("foods/${f.id}", f.toFields()) } ?: return false
            setFoods(_foods.value.map { if (it.id == f.id) f else it })
            emit("Aggiornato “${f.name}”")
            true
        }
    }

    fun deleteFood(food: Food) {
        viewModelScope.launch {
            online { db.delete("foods/${food.id}") } ?: return@launch
            setFoods(_foods.value.filterNot { it.id == food.id })
            emit("Eliminato “${food.name}”") {
                online { db.create("foods", food.toFields().plus("desc" to food.desc.ifEmpty { food.displayDesc })) }
                    ?.let { doc -> setFoods(_foods.value + food.copy(id = doc.id)) }
            }
        }
    }

    // ---------------------------------------------------------------- storico

    fun closeDay(alsoResetWater: Boolean) {
        viewModelScope.launch {
            val d = _daily.value
            if (d.diary.isBlank() && d.waterTotal == 0) {
                emit("Non c'è nulla da salvare oggi")
                return@launch
            }
            val entry = HistoryEntry(
                id = "",
                date = SimpleDateFormat("EEE dd MMM", Locale.ITALIAN).format(Date()),
                timestamp = Instant.now().toString(),
                water = d.waterTotal,
                meals = d.diary.ifBlank { "Nessun pasto registrato" },
            )
            val doc = online { db.create("history", entry.toFields()) } ?: return@launch
            val saved = entry.copy(id = doc.id)
            setHistory(_history.value + saved)
            setDiary("")
            if (alsoResetWater) {
                updateDaily(Daily.K_WATER_TOTAL, Daily.K_WATER_LOG) { it.copy(waterTotal = 0, waterLog = emptyList()) }
            }
            emit("Giornata archiviata 📖") {
                online { db.delete("history/${saved.id}") }
                setHistory(_history.value.filterNot { it.id == saved.id })
                updateDaily(Daily.K_DIARY, Daily.K_WATER_TOTAL, Daily.K_WATER_LOG) {
                    it.copy(diary = d.diary, waterTotal = d.waterTotal, waterLog = d.waterLog)
                }
            }
        }
    }

    fun deleteHistory(entry: HistoryEntry) {
        viewModelScope.launch {
            online { db.delete("history/${entry.id}") } ?: return@launch
            setHistory(_history.value.filterNot { it.id == entry.id })
            emit("Giornata eliminata") {
                online { db.create("history", entry.toFields()) }
                    ?.let { doc -> setHistory(_history.value + entry.copy(id = doc.id)) }
            }
        }
    }

    // ---------------------------------------------------------------- cache locale

    private fun setFoods(list: List<Food>) {
        _foods.value = list.sortedWith { a, b -> collator.compare(a.name, b.name) }
        prefs.edit().putString("foods", JSONArray(list.map { docJson(it.id, it.toFields().plus("desc" to it.desc)) }).toString()).apply()
    }

    private fun setHistory(list: List<HistoryEntry>) {
        _history.value = list.sortedByDescending { runCatching { Instant.parse(it.timestamp) }.getOrDefault(Instant.EPOCH) }
        prefs.edit().putString("history", JSONArray(list.map { docJson(it.id, it.toFields()) }).toString()).apply()
    }

    private fun saveDailyCache() {
        prefs.edit().putString("daily", Firestore.encodeFields(_daily.value.toFields()).toString()).apply()
    }

    private fun docJson(id: String, fields: Map<String, Any?>) =
        JSONObject().put("name", id).put("fields", Firestore.encodeFields(fields))

    private fun loadDocs(key: String): List<Doc> = runCatching {
        val arr = JSONArray(prefs.getString(key, "[]"))
        (0 until arr.length()).map { Firestore.decodeDoc(arr.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    private fun loadFoodsCache() = loadDocs("foods").map(Food::fromDoc)
        .sortedWith { a, b -> collator.compare(a.name, b.name) }

    private fun loadHistoryCache() = loadDocs("history").map(HistoryEntry::fromDoc)
        .sortedByDescending { runCatching { Instant.parse(it.timestamp) }.getOrDefault(Instant.EPOCH) }

    private fun loadDailyCache(): Daily = runCatching {
        Daily().merge(Firestore.decodeFields(JSONObject(prefs.getString("daily", "{}")!!)))
    }.getOrDefault(Daily())

    companion object {
        // Stesso progetto Firebase della webapp (chiave pubblica del client web).
        const val PROJECT_ID = "nutrisearch-89678"
        const val API_KEY = "AIzaSyDB13pp32Odl93he3e_nDg6Ju6EtcOhZ5c"
    }
}
