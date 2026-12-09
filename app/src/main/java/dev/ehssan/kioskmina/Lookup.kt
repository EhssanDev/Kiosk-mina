package dev.ehssan.kioskmina

import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Looks up a product's name from its barcode via Open Food Facts — a free, open,
 *  no-API-key product database. Runs off the main thread; calls [done] back on it. */
object Lookup {
    private val main = Handler(Looper.getMainLooper())

    fun byBarcode(barcode: String, done: (String?) -> Unit) {
        Thread {
            var conn: HttpURLConnection? = null
            val name = try {
                val url = URL(
                    "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
                        "?fields=product_name,product_name_de,product_name_en"
                )
                val c = url.openConnection() as HttpURLConnection
                conn = c
                c.connectTimeout = 6000
                c.readTimeout = 6000
                c.requestMethod = "GET"
                c.setRequestProperty("User-Agent", "KioskMina/1.0 (Android; +https://github.com/EhssanDev/Kiosk-mina)")
                val httpStatus = c.responseCode
                if (httpStatus !in 200..299) {
                    null
                } else {
                    val text = c.inputStream.bufferedReader().use { it.readText() }
                    val root = JSONObject(text)
                    if (root.optInt("status", 0) != 1) {
                        null
                    } else {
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
                    }
                }
            } catch (e: Exception) {
                null
            } finally {
                conn?.disconnect()
            }
            main.post { done(name) }
        }.start()
    }
}
