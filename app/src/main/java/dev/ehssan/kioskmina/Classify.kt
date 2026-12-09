package dev.ehssan.kioskmina

import android.graphics.Bitmap
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions

/** Best-effort, fully on-device product name suggestion from a photo.
 *
 *  ML Kit's image labeler only recognizes broad categories ("Bottle", "Snack",
 *  "Food", ...), never a brand or a specific product — there is no on-device,
 *  free model that does that. This is meant as a quick starting point the user
 *  still reviews and edits, not a precise product name. The label (always in
 *  English) is translated to German on-device so it matches the rest of the app. */
object Classify {
    fun suggestName(bitmap: Bitmap, done: (String?) -> Unit) {
        val image = InputImage.fromBitmap(bitmap, 0)
        val labeler = ImageLabeling.getClient(ImageLabelerOptions.DEFAULT_OPTIONS)
        labeler.process(image)
            .addOnSuccessListener { labels ->
                val top = labels.maxByOrNull { it.confidence }?.text
                if (top == null) done(null) else translate(top, done)
            }
            .addOnFailureListener { done(null) }
    }

    private fun translate(english: String, done: (String?) -> Unit) {
        if (L.lang != "de") {
            done(english)
            return
        }
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.GERMAN)
            .build()
        val translator = Translation.getClient(options)
        val conditions = DownloadConditions.Builder().build()
        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                translator.translate(english)
                    .addOnSuccessListener { translated -> done(translated); translator.close() }
                    .addOnFailureListener { done(english); translator.close() }
            }
            .addOnFailureListener { done(english); translator.close() }
    }
}
