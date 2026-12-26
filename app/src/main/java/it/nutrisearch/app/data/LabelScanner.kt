package it.nutrisearch.app.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Riconoscimento del testo di una foto, interamente sul telefono (ML Kit, modello incluso
 * nell'app): la foto non viene inviata a nessun servizio.
 *
 * La stessa foto viene letta più volte, ogni volta elaborata in modo diverso
 * (originale, contrasto, bianco/nero, colori invertiti, risoluzione ridotta):
 * le letture vengono poi messe a confronto da [LabelMerger].
 */
object LabelScanner {

    const val PASSES = 5

    /** Legge la foto [PASSES] volte e restituisce i valori trovati in ogni passaggio. */
    suspend fun readPasses(context: Context, uri: Uri, onProgress: (Int) -> Unit = {}): List<LabelValues> {
        val base = withContext(Dispatchers.IO) { decode(context, uri) } ?: error("Immagine non leggibile")
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val results = mutableListOf<LabelValues>()
        try {
            for (pass in 1..PASSES) {
                onProgress(pass)
                val bmp = withContext(Dispatchers.Default) { variant(base, pass) }
                try {
                    val text = recognize(recognizer, bmp)
                    results += LabelParser.parse(lines(text))
                } catch (e: Exception) {
                    // un passaggio fallito non blocca gli altri
                } finally {
                    if (bmp !== base) bmp.recycle()
                }
            }
        } finally {
            recognizer.close()
            base.recycle()
        }
        return results
    }

    private suspend fun recognize(recognizer: TextRecognizer, bmp: Bitmap): Text =
        suspendCancellableCoroutine { cont ->
            recognizer.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { cont.resume(it) }
                .addOnFailureListener { cont.resumeWithException(it) }
        }

    private fun lines(text: Text): List<OcrLine> = text.textBlocks.flatMap { it.lines }.map { l ->
        val b = l.boundingBox
        if (b == null) OcrLine(l.text)
        else OcrLine(l.text, b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), l.angle)
    }

    private fun variant(base: Bitmap, pass: Int): Bitmap = when (pass) {
        1 -> base
        2 -> fromGray(base) { g, _, _ -> ImageOps.stretch(g) }
        3 -> fromGray(base) { g, w, h -> ImageOps.adaptiveThreshold(ImageOps.stretch(g), w, h) }
        4 -> fromGray(base) { g, _, _ -> ImageOps.invert(ImageOps.stretch(g)) }
        else -> scaled(base, 1400)
    }

    private fun fromGray(src: Bitmap, op: (IntArray, Int, Int) -> IntArray): Bitmap {
        val b = scaled(src, 2200)
        val w = b.width; val h = b.height
        val px = IntArray(w * h)
        b.getPixels(px, 0, w, 0, 0, w, h)
        if (b !== src) b.recycle()
        val out = ImageOps.grayToArgb(op(ImageOps.toGray(px), w, h))
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun scaled(src: Bitmap, maxSide: Int): Bitmap {
        val m = maxOf(src.width, src.height)
        if (m <= maxSide) return src
        val f = maxSide.toFloat() / m
        return Bitmap.createScaledBitmap(src, (src.width * f).toInt(), (src.height * f).toInt(), true)
    }

    /** Carica la foto ridotta (max ~3000 px) e raddrizzata secondo l'orientamento EXIF. */
    private fun decode(context: Context, uri: Uri): Bitmap? {
        val cr = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 3000) sample *= 2
        val bmp = cr.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return null
        val rotation = cr.openInputStream(uri)?.use {
            when (ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (rotation == 0f) return bmp
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation) }, true)
        if (rotated !== bmp) bmp.recycle()
        return rotated
    }
}
