package dev.ehssan.kioskmina

import android.app.AlertDialog
import android.content.Context
import android.view.View

/** Tiny translation layer: source strings are Arabic, looked up for English / German. */
object L {
    var lang = "ar"

    fun load(ctx: Context) {
        lang = ctx.getSharedPreferences("km_cfg", Context.MODE_PRIVATE).getString("lang", "ar") ?: "ar"
    }

    fun set(ctx: Context, l: String) {
        lang = l
        ctx.getSharedPreferences("km_cfg", Context.MODE_PRIVATE).edit().putString("lang", l).apply()
    }

    fun next(): String = when (lang) {
        "ar" -> "en"
        "en" -> "de"
        else -> "ar"
    }

    fun name(l: String = lang) = when (l) {
        "en" -> "English"
        "de" -> "Deutsch"
        else -> "العربية"
    }

    fun dir() = if (lang == "ar") View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR

    fun t(ar: String): String {
        if (lang == "ar") return ar
        val e = map[ar] ?: return ar
        return if (lang == "de") e[1] else e[0]
    }

    private fun pick(ar: String, en: String, de: String) = when (lang) {
        "en" -> en
        "de" -> de
        else -> ar
    }

    fun count(n: Int) = pick("$n منتج", "$n product(s)", "$n Produkt(e)")
    fun deleteConfirm(name: String) = pick(
        "حذف \"$name\" نهائياً؟", "Delete \"$name\" permanently?", "\"$name\" endgültig löschen?"
    )

    private val map: Map<String, Array<String>> = mapOf(
        "مخزون الكشك" to arrayOf("Kiosk Stock", "Kiosk-Bestand"),
        "المجموع" to arrayOf("Total", "Gesamt"),
        "ابحث باسم المنتج" to arrayOf("Search by product name", "Nach Produktname suchen"),
        "لا توجد منتجات" to arrayOf("No products yet", "Noch keine Produkte"),
        "لا نتائج مطابقة" to arrayOf("No matches", "Keine Treffer"),
        "إضافة منتج" to arrayOf("Add product", "Produkt hinzufügen"),
        "تعديل منتج" to arrayOf("Edit product", "Produkt bearbeiten"),
        "اسم المنتج *" to arrayOf("Product name *", "Produktname *"),
        "الكمية" to arrayOf("Quantity", "Menge"),
        "سعر البيع *" to arrayOf("Sell price *", "Verkaufspreis *"),
        "سعر البيع" to arrayOf("Sell price", "Verkaufspreis"),
        "سعر الشراء (اختياري)" to arrayOf("Buy price (optional)", "Einkaufspreis (optional)"),
        "سعر الشراء" to arrayOf("Buy price", "Einkaufspreis"),
        "حفظ" to arrayOf("Save", "Speichern"),
        "إلغاء" to arrayOf("Cancel", "Abbrechen"),
        "حذف" to arrayOf("Delete", "Löschen"),
        "تم الحفظ" to arrayOf("Saved", "Gespeichert"),
        "تم الحذف" to arrayOf("Deleted", "Gelöscht"),
        "اكتب اسم المنتج" to arrayOf("Enter the product name", "Produktnamen eingeben"),
        "اكتب سعر بيع صحيح" to arrayOf("Enter a valid sell price", "Gültigen Verkaufspreis eingeben")
    )
}

fun AlertDialog.Builder.msg(s: String): AlertDialog.Builder = setMessage(L.t(s))

fun AlertDialog.Builder.go() {
    val d = create()
    d.show()
    d.window?.decorView?.layoutDirection = L.dir()
}
