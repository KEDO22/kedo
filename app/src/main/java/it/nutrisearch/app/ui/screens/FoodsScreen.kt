package it.nutrisearch.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import it.nutrisearch.app.data.LabelMerger
import it.nutrisearch.app.data.MergedLabel
import it.nutrisearch.app.data.LabelScanner
import it.nutrisearch.app.data.LabelValues
import java.io.File
import kotlinx.coroutines.launch
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.nutrisearch.app.data.Basis
import it.nutrisearch.app.data.Food
import it.nutrisearch.app.data.NutritionText
import it.nutrisearch.app.ui.components.AppTextField
import it.nutrisearch.app.ui.components.Chip
import it.nutrisearch.app.ui.components.ConfirmDialog
import it.nutrisearch.app.ui.components.PillButton
import it.nutrisearch.app.ui.components.SoftCard
import it.nutrisearch.app.ui.components.onAccent
import it.nutrisearch.app.ui.theme.Nutri

/** Stato del modulo "aggiungi/modifica alimento" (i numeri restano testo finché non si salva). */
@Stable
class FoodFormState {
    var id by mutableStateOf("")
    var name by mutableStateOf("")
    var basis by mutableStateOf(Basis.G100)
    var portion by mutableStateOf("")
    var kcal by mutableStateOf("")
    var protein by mutableStateOf("")
    var carbs by mutableStateOf("")
    var sugars by mutableStateOf("")
    var fat by mutableStateOf("")
    var satFat by mutableStateOf("")
    var fiber by mutableStateOf("")
    var salt by mutableStateOf("")
    var note by mutableStateOf("")
    /** Descrizione originale scritta a mano (alimenti creati con la vecchia webapp). */
    var legacyDesc by mutableStateOf("")
    /** Letture delle foto dell'etichetta (tutti i passaggi di tutte le foto scattate). */
    var scanReadings by mutableStateOf<List<LabelValues>>(emptyList())
    /** Campi letti dalla foto su cui le letture non erano d'accordo: da controllare. */
    var uncertain by mutableStateOf<Set<String>>(emptySet())

    val isEditing get() = id.isNotEmpty()

    private fun n(s: String) = NutritionText.parseNumber(s)

    fun toFood(): Food {
        val f = Food(
            id = id, name = name.trim(), basis = basis,
            portion = if (basis == Basis.PIECE) portion.trim() else "",
            kcal = n(kcal), protein = n(protein), carbs = n(carbs), sugars = n(sugars),
            fat = n(fat), satFat = n(satFat), fiber = n(fiber), salt = n(salt),
            note = note.trim(),
        )
        // Se non è stato compilato nessun valore si conserva la descrizione testuale.
        return if (f.isStructured) f else f.copy(desc = listOf(legacyDesc.trim(), f.note).filter { it.isNotEmpty() }.joinToString(" "), note = "")
    }

    fun load(f: Food) {
        clear()
        id = f.id
        name = f.name
        val src = if (f.isStructured) f else NutritionText.parseLegacy(f.desc)
        basis = if (f.isStructured) f.basis else src.basis
        portion = f.portion
        fun s(v: Double?) = v?.let(NutritionText::fmt) ?: ""
        kcal = s(src.kcal); protein = s(src.protein); carbs = s(src.carbs); sugars = s(src.sugars)
        fat = s(src.fat); satFat = s(src.satFat); fiber = s(src.fiber); salt = s(src.salt)
        note = f.note
        legacyDesc = if (f.isStructured) "" else f.desc
    }

    /**
     * Aggiunge le letture di una foto, le confronta con quelle precedenti e
     * inserisce nei campi i valori più affidabili.
     */
    fun addScan(readings: List<LabelValues>): MergedLabel {
        scanReadings = scanReadings + readings
        val m = LabelMerger.merge(scanReadings)
        val v = m.values
        fun s(x: Double?, cur: String) = x?.let(NutritionText::fmt) ?: cur
        kcal = s(v.kcal, kcal); protein = s(v.protein, protein); carbs = s(v.carbs, carbs)
        sugars = s(v.sugars, sugars); fat = s(v.fat, fat); satFat = s(v.satFat, satFat)
        fiber = s(v.fiber, fiber); salt = s(v.salt, salt)
        if (v.count > 0 && v.basis != null) basis = v.basis
        uncertain = m.uncertain.map { it.key }.toSet()
        return m
    }

    /** Valore e modifica di un campo numerico per chiave (la modifica toglie l'avviso). */
    fun value(key: String): String = when (key) {
        "kcal" -> kcal; "protein" -> protein; "carbs" -> carbs; "sugars" -> sugars
        "fat" -> fat; "satFat" -> satFat; "fiber" -> fiber; else -> salt
    }

    fun update(key: String, v: String) {
        when (key) {
            "kcal" -> kcal = v; "protein" -> protein = v; "carbs" -> carbs = v; "sugars" -> sugars = v
            "fat" -> fat = v; "satFat" -> satFat = v; "fiber" -> fiber = v; else -> salt = v
        }
        uncertain = uncertain - key
    }

    fun clear() {
        id = ""; name = ""; basis = Basis.G100; portion = ""
        kcal = ""; protein = ""; carbs = ""; sugars = ""; fat = ""; satFat = ""; fiber = ""; salt = ""
        note = ""; legacyDesc = ""
        scanReadings = emptyList(); uncertain = emptySet()
    }
}

@Composable
fun FoodForm(form: FoodFormState, onSave: () -> Unit) {
    val a = Nutri.accents
    SoftCard(accent = a.sage) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (form.isEditing) "✏️  Modifica alimento" else "🌿  Nuovo alimento",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            if (form.isEditing || form.name.isNotEmpty()) {
                IconButton(onClick = { form.clear() }) { Icon(Icons.Rounded.Close, "Annulla", tint = a.textSoft) }
            }
        }
        Spacer(Modifier.height(10.dp))
        LabelScanSection(form)
        Spacer(Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppTextField(
                form.name, { form.name = it },
                label = "Nome",
                placeholder = "es. Yogurt greco 0% (Fage)",
                accent = a.sage,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
            )

            Text("Valori riferiti a", style = MaterialTheme.typography.labelLarge, color = a.textSoft)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Basis.entries.forEach { b ->
                    BasisChip(b.label, form.basis == b, a.sage, Modifier.weight(1f)) { form.basis = b }
                }
            }
            if (form.basis == Basis.PIECE) {
                AppTextField(
                    form.portion, { form.portion = it },
                    label = "Peso di un pezzo (facoltativo)",
                    placeholder = "es. 45 g",
                    accent = a.sage,
                )
            }

            NumberPair(form, "Calorie", "kcal", "kcal", "Proteine", "protein", "g")
            NumberPair(form, "Carboidrati", "carbs", "g", "di cui zuccheri", "sugars", "g")
            NumberPair(form, "Grassi", "fat", "g", "di cui saturi", "satFat", "g")
            NumberPair(form, "Fibre", "fiber", "g", "Sale", "salt", "g")

            AppTextField(
                form.note, { form.note = it },
                label = "Note (facoltative)",
                placeholder = "es. 1 pastiglia = 0,5 g",
                singleLine = false,
                minLines = 2,
                accent = a.sage,
            )

            if (form.legacyDesc.isNotBlank()) {
                Surface(shape = RoundedCornerShape(16.dp), color = a.notes, border = BorderStroke(1.dp, a.notesBorder)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Descrizione originale", style = MaterialTheme.typography.labelMedium, color = a.gold)
                        Text(form.legacyDesc, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Ho provato a riempire i campi da qui: controllali prima di salvare.",
                            style = MaterialTheme.typography.bodySmall, color = a.textSoft,
                        )
                    }
                }
            }

            val preview = form.toFood()
            if (preview.name.isNotEmpty() && preview.displayDesc.isNotBlank()) {
                Surface(shape = RoundedCornerShape(16.dp), color = a.sage.copy(alpha = 0.10f)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Così apparirà nel diario", style = MaterialTheme.typography.labelMedium, color = a.sage)
                        Spacer(Modifier.height(2.dp))
                        Text(NutritionText.diaryLine(preview, "", ""), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            PillButton(
                if (form.isEditing) "Aggiorna alimento" else "Salva alimento",
                onSave,
                modifier = Modifier.fillMaxWidth(),
                color = a.sage,
                icon = Icons.Rounded.Check,
                enabled = form.name.isNotBlank(),
            )
        }
    }
}

@Composable
private fun NumberPair(form: FoodFormState, l1: String, k1: String, s1: String, l2: String, k2: String, s2: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        NumberField(form, l1, k1, s1, Modifier.weight(1f))
        NumberField(form, l2, k2, s2, Modifier.weight(1f))
    }
}

@Composable
private fun NumberField(form: FoodFormState, label: String, key: String, suffix: String, modifier: Modifier) {
    val a = Nutri.accents
    val warn = key in form.uncertain
    AppTextField(
        value = form.value(key),
        onValueChange = { v -> form.update(key, v.filter { it.isDigit() || it == ',' || it == '.' }.take(7)) },
        label = if (warn) "$label · controlla" else label,
        suffix = suffix,
        modifier = modifier,
        accent = if (warn) a.peach else a.sage,
        container = if (warn) a.peach.copy(alpha = 0.14f) else a.card,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
    )
}

@Composable
private fun BasisChip(label: String, selected: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) {
    val bg by animateColorAsState(if (selected) color else Nutri.accents.card, label = "basis")
    Surface(
        modifier = modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.5.dp, if (selected) color else Nutri.accents.cardBorder),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) onAccent(color) else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(vertical = 11.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
fun FoodSearchField(query: String, onQuery: (String) -> Unit, count: Int) {
    AppTextField(
        query, onQuery,
        placeholder = "Cerca tra i tuoi $count alimenti…",
        leading = { Icon(Icons.Rounded.Search, null, tint = Nutri.accents.textSoft) },
        trailing = if (query.isNotEmpty()) {
            { IconButton(onClick = { onQuery("") }) { Icon(Icons.Rounded.Close, "Cancella") } }
        } else null,
        accent = Nutri.accents.sage,
    )
}

@Composable
fun FoodRow(food: Food, onEdit: (Food) -> Unit, onDelete: (Food) -> Unit) {
    val a = Nutri.accents
    var confirm by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = a.card,
        border = BorderStroke(1.dp, a.cardBorder),
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).clickable { onEdit(food) },
    ) {
        Row(Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(food.name, style = MaterialTheme.typography.titleSmall)
                if (food.isStructured) {
                    MacroRow(food)
                    Text("per ${if (food.basis == Basis.PIECE) "pezzo" else food.basis.label}", style = MaterialTheme.typography.bodySmall, color = a.textSoft)
                } else if (food.desc.isNotBlank()) {
                    Text(
                        food.desc, style = MaterialTheme.typography.bodySmall, color = a.textSoft,
                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = { onEdit(food) }) { Icon(Icons.Rounded.Edit, "Modifica", tint = a.water, modifier = Modifier.size(21.dp)) }
            IconButton(onClick = { confirm = true }) { Icon(Icons.Rounded.DeleteOutline, "Elimina", tint = a.danger, modifier = Modifier.size(22.dp)) }
        }
    }
    if (confirm) {
        ConfirmDialog(
            title = "Eliminare “${food.name}”?",
            text = "L'alimento verrà rimosso dal database. Potrai annullare subito dopo.",
            confirm = "Elimina",
            color = a.danger,
            onConfirm = { onDelete(food) },
            onDismiss = { confirm = false },
        )
    }
}

@Composable
fun FoodsHint(count: Int) {
    if (count == 0) return
    Chip("Tocca un alimento per modificarlo", Nutri.accents.sage)
}

private sealed interface ScanState {
    data object Idle : ScanState
    data class Reading(val pass: Int) : ScanState
    data class Done(val merged: MergedLabel, val photos: Int) : ScanState
    data class Failed(val message: String) : ScanState
}

/**
 * Pulsanti "Scatta foto" / "Galleria": ogni foto viene letta più volte con elaborazioni
 * diverse e le letture vengono confrontate. Si possono aggiungere altre foto della stessa
 * etichetta per rendere il risultato ancora più preciso.
 */
@Composable
private fun LabelScanSection(form: FoodFormState) {
    val a = Nutri.accents
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<ScanState>(ScanState.Idle) }
    var photos by remember { mutableStateOf(0) }
    // se il modulo viene svuotato si ricomincia da zero
    if (form.scanReadings.isEmpty() && state is ScanState.Done) { state = ScanState.Idle; photos = 0 }
    val photoFile = remember { File(File(context.cacheDir, "etichette"), "etichetta.jpg") }
    val reading = state is ScanState.Reading

    fun process(uri: Uri, temp: Boolean) {
        state = ScanState.Reading(1)
        scope.launch {
            state = try {
                val readings = LabelScanner.readPasses(context, uri) { pass -> state = ScanState.Reading(pass) }
                if (readings.none { it.count > 0 }) {
                    ScanState.Failed("Non ho trovato valori nutrizionali. Prova con una foto più vicina, dritta e ben illuminata della sola tabella.")
                } else {
                    photos += 1
                    ScanState.Done(form.addScan(readings), photos)
                }
            } catch (e: Exception) {
                ScanState.Failed("Non sono riuscito a leggere la foto. Riprova.")
            } finally {
                if (temp) photoFile.delete() // la foto non viene conservata
            }
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) process(Uri.fromFile(photoFile), temp = true) else photoFile.delete()
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) process(uri, temp = false)
    }
    fun shoot() {
        try {
            photoFile.parentFile?.mkdirs()
            val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", photoFile)
            takePicture.launch(uri)
        } catch (e: Exception) {
            state = ScanState.Failed("Fotocamera non disponibile: scegli la foto dalla galleria.")
        }
    }
    fun gallery() = pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    Surface(shape = RoundedCornerShape(20.dp), color = a.sage.copy(alpha = 0.08f), border = BorderStroke(1.dp, a.sage.copy(alpha = 0.25f))) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val done = state as? ScanState.Done
            Text(
                if (done == null) "📸  Fotografa la tabella nutrizionale e compilo io i campi"
                else "📸  Per più precisione aggiungi un'altra foto della stessa etichetta",
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PillButton(
                    if (done == null) "Scatta foto" else "Altra foto",
                    ::shoot,
                    Modifier.weight(1f),
                    color = a.sage, icon = Icons.Rounded.PhotoCamera, height = 46.dp,
                    enabled = !reading,
                )
                PillButton(
                    "Galleria", ::gallery,
                    Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    icon = Icons.Rounded.PhotoLibrary, height = 46.dp,
                    enabled = !reading,
                )
            }
            when (val st = state) {
                ScanState.Idle -> {}
                is ScanState.Reading -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Sto leggendo l'etichetta… passaggio ${st.pass} di ${LabelScanner.PASSES}",
                        style = MaterialTheme.typography.bodySmall, color = a.textSoft,
                    )
                    LinearProgressIndicator(
                        progress = { st.pass.toFloat() / LabelScanner.PASSES },
                        modifier = Modifier.fillMaxWidth(),
                        color = a.sage, trackColor = a.sage.copy(alpha = 0.15f),
                    )
                }
                is ScanState.Done -> {
                    val n = st.merged.values.count
                    val unsure = form.uncertain.size
                    Text(
                        buildString {
                            append("✨ Ho letto $n ${if (n == 1) "valore" else "valori"}")
                            append(" confrontando ${st.merged.usefulReadings} letture")
                            if (st.photos > 1) append(" da ${st.photos} foto")
                            append(".")
                            if (unsure > 0) append(" Controlla i campi in arancione: le letture non erano d'accordo.")
                            else append(" Controllali e aggiungi il nome.")
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (unsure > 0) a.peach else a.sage,
                    )
                }
                is ScanState.Failed -> Text(st.message, style = MaterialTheme.typography.bodySmall, color = a.danger)
            }
        }
    }
}
