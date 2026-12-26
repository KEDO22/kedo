package it.nutrisearch.app.data

/**
 * Elaborazioni dell'immagine (su array di pixel ARGB) usate per i diversi passaggi di lettura:
 * ogni versione mette in risalto il testo in modo diverso, così gli errori di una lettura
 * vengono corretti dalle altre.
 */
object ImageOps {

    /** Luminosità 0..255 di ogni pixel. */
    fun toGray(argb: IntArray): IntArray = IntArray(argb.size) { i ->
        val p = argb[i]
        val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
        (r * 299 + g * 587 + b * 114) / 1000
    }

    /** Allarga il contrasto: il 2% più scuro diventa nero, il 2% più chiaro bianco. */
    fun stretch(gray: IntArray): IntArray {
        val hist = IntArray(256)
        for (v in gray) hist[v]++
        val cut = gray.size / 50
        var lo = 0; var acc = 0
        while (lo < 255 && acc + hist[lo] <= cut) { acc += hist[lo]; lo++ }
        var hi = 255; acc = 0
        while (hi > 0 && acc + hist[hi] <= cut) { acc += hist[hi]; hi-- }
        if (hi <= lo) return gray.copyOf()
        val range = hi - lo
        return IntArray(gray.size) { i -> ((gray[i] - lo) * 255 / range).coerceIn(0, 255) }
    }

    fun invert(gray: IntArray): IntArray = IntArray(gray.size) { 255 - gray[it] }

    /**
     * Bianco/nero netto con soglia locale (ogni pixel confrontato con la media della zona):
     * toglie ombre, riflessi e sfondi colorati.
     */
    fun adaptiveThreshold(gray: IntArray, w: Int, h: Int, offset: Int = 12): IntArray {
        val win = maxOf(15, minOf(w, h) / 24) or 1
        val half = win / 2
        val iw = w + 1
        val integral = IntArray(iw * (h + 1))
        for (y in 0 until h) {
            var row = 0
            for (x in 0 until w) {
                row += gray[y * w + x]
                integral[(y + 1) * iw + x + 1] = integral[y * iw + x + 1] + row
            }
        }
        val out = IntArray(gray.size)
        for (y in 0 until h) {
            val y0 = maxOf(0, y - half); val y1 = minOf(h, y + half + 1)
            for (x in 0 until w) {
                val x0 = maxOf(0, x - half); val x1 = minOf(w, x + half + 1)
                val sum = integral[y1 * iw + x1] - integral[y0 * iw + x1] - integral[y1 * iw + x0] + integral[y0 * iw + x0]
                val mean = sum / ((x1 - x0) * (y1 - y0))
                out[y * w + x] = if (gray[y * w + x] < mean - offset) 0 else 255
            }
        }
        return out
    }

    fun grayToArgb(gray: IntArray): IntArray = IntArray(gray.size) { i ->
        val v = gray[i]
        (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
}
