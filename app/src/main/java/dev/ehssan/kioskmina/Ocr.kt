package dev.ehssan.kioskmina

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Runs on-device OCR (ML Kit Text Recognition, Latin script) on a photo of a product
 *  and guesses its name from the text on it — packaging almost always prints the
 *  brand/product name in the largest type, grouped together as its own text block
 *  (ML Kit already groups nearby lines of similar size into blocks on its own), while
 *  smaller print (ingredients, legal text, nutrition facts) sits in separate, smaller
 *  blocks elsewhere on the label. Picking the whole most-prominent block — not just its
 *  single biggest line — keeps multi-line names (brand on one line, variant on the next)
 *  together instead of returning only a fragment of what's printed. Fully offline, no
 *  network call. Calls [done] on the main thread (ML Kit already posts there). */
object Ocr {
    fun guessName(bitmap: Bitmap, done: (String?) -> Unit) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result -> done(pickName(result)) }
            .addOnFailureListener { done(null) }
    }

    private fun pickName(result: Text): String? {
        var best: String? = null
        var bestScore = 0f
        for (block in result.textBlocks) {
            val lines = block.lines.filter { line ->
                val t = line.text.trim()
                // skip pure numbers/barcodes/weights and stray one-letter noise
                t.length >= 2 && t.any { c -> c.isLetter() }
            }
            if (lines.isEmpty()) continue

            val heights = lines.mapNotNull { it.boundingBox?.height() }
            if (heights.isEmpty()) continue
            val avgHeight = heights.average().toFloat()

            // Favor tall text, but don't let one short, huge word (a logo swoosh,
            // a single stray oversized character) beat a real multi-word block —
            // weight by how much text the block actually carries too.
            val text = lines.joinToString(" ") { it.text.trim() }
            val score = avgHeight * (1f + (text.length.coerceAtMost(30) / 30f))
            if (score > bestScore) {
                bestScore = score
                best = text
            }
        }
        return best?.take(60)
    }
}
