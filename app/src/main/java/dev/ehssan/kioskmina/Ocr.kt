package dev.ehssan.kioskmina

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/** Runs on-device OCR (ML Kit Text Recognition, Latin script) on a photo of a product
 *  and guesses its name from the biggest line of legible text on it — packaging almost
 *  always prints the brand/product name in the largest type on the front. Fully offline,
 *  no network call. Calls [done] on the main thread (ML Kit already posts there). */
object Ocr {
    fun guessName(bitmap: Bitmap, done: (String?) -> Unit) {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        recognizer.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { result ->
                var best: String? = null
                var bestHeight = 0
                for (block in result.textBlocks) {
                    for (line in block.lines) {
                        val t = line.text.trim()
                        if (t.length < 2) continue
                        if (t.none { c -> c.isLetter() }) continue // skip pure numbers/barcodes
                        val h = line.boundingBox?.height() ?: 0
                        if (h > bestHeight) {
                            bestHeight = h
                            best = t
                        }
                    }
                }
                done(best)
            }
            .addOnFailureListener { done(null) }
    }
}
