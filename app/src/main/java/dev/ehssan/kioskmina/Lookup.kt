package dev.ehssan.kioskmina

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Looks up a product's name from its barcode, trying a couple of free, no-API-key
 *  product databases in order. Runs off the main thread; calls [done] back on it.
 *  Open Food Facts covers food/drinks best (with German names); UPCitemdb's trial
 *  lookup is tried next since it also indexes general retail goods (cigarettes,
 *  tobacco, household items) that Open Food Facts usually doesn't have. */
object Lookup {
    private val main = Handler(Looper.getMainLooper())

    fun byBarcode(barcode: String, done: (String?) -> Unit) {
        Thread {
            val name = openFoodFacts(barcode) ?: upcItemDb(barcode)
            main.post { done(name) }
        }.start()
    }

    private fun get(urlStr: String, userAgent: String? = null): String? {
        var conn: HttpURLConnection? = null
        return try {
            val c = URL(urlStr).openConnection() as HttpURLConnection
            conn = c
            c.connectTimeout = 6000
            c.readTimeout = 6000
            c.requestMethod = "GET"
            if (userAgent != null) c.setRequestProperty("User-Agent", userAgent)
            if (c.responseCode !in 200..299) null
            else c.inputStream.bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun openFoodFacts(barcode: String): String? {
        val text = get(
            "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
                "?fields=product_name,product_name_de,product_name_en",
            "KioskMina/1.0 (Android; +https://github.com/EhssanDev/Kiosk-mina)"
        ) ?: return null
        return try {
            val root = JSONObject(text)
            if (root.optInt("status", 0) != 1) return null
            val p = root.optJSONObject("product")
            val deName = p?.optString("product_name_de", "")?.trim().orEmpty()
            val genName = p?.optString("product_name", "")?.trim().orEmpty()
            val enName = p?.optString("product_name_en", "")?.trim().orEmpty()
            when {
                deName.isNotEmpty() -> deName
                genName.isNotEmpty() -> genName
                enName.isNotEmpty() -> enName
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun upcItemDb(barcode: String): String? {
        val text = get("https://api.upcitemdb.com/prod/trial/lookup?upc=$barcode") ?: return null
        return try {
            val root = JSONObject(text)
            val items = root.optJSONArray("items") ?: return null
            if (items.length() == 0) return null
            val title = items.getJSONObject(0).optString("title", "").trim()
            title.ifEmpty { null }
        } catch (e: Exception) {
            null
        }
    }
}
