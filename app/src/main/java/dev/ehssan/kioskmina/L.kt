package dev.ehssan.kioskmina

import android.app.AlertDialog
import android.content.Context
import android.view.View

/** Tiny translation layer: source strings are Arabic, looked up for English / German.
 *  App defaults to German (both UI and PDF export). */
object L {
    var lang = "de"

    fun load(ctx: Context) {
        lang = ctx.getSharedPreferences("km_cfg", Context.MODE_PRIVATE).getString("lang", "de") ?: "de"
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
    fun newProduct(name: String, by: String) = pick(
        "منتج جديد: $name" + (if (by.isNotEmpty()) " ($by)" else ""),
        "New product: $name" + (if (by.isNotEmpty()) " ($by)" else ""),
        "Neues Produkt: $name" + (if (by.isNotEmpty()) " ($by)" else "")
    )
    fun switchCodeWarn() = pick(
        "سيُمسح ما على هذا الجوال ويُحمَّل محتوى الكشك الجديد. متابعة؟",
        "This phone's local data will be cleared and the new kiosk's data loaded instead. Continue?",
        "Die lokalen Daten dieses Telefons werden gelöscht und die Daten des neuen Kiosks geladen. Fortfahren?"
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
        "اكتب سعر بيع صحيح" to arrayOf("Enter a valid sell price", "Gültigen Verkaufspreis eingeben"),
        "التقط صورة" to arrayOf("Take photo", "Foto aufnehmen"),
        "تغيير الصورة" to arrayOf("Change photo", "Foto ändern"),
        "إزالة الصورة" to arrayOf("Remove photo", "Foto entfernen"),
        "لا يوجد تطبيق كاميرا" to arrayOf("No camera app found", "Keine Kamera-App gefunden"),
        "تعذر حفظ الصورة" to arrayOf("Couldn't save the photo", "Foto konnte nicht gespeichert werden"),
        "مسح الباركود" to arrayOf("Scan barcode", "Barcode scannen"),
        "الباركود" to arrayOf("Barcode", "Barcode"),
        "تعذر فتح ماسح الباركود" to arrayOf("Couldn't open the barcode scanner", "Barcode-Scanner konnte nicht geöffnet werden"),
        "مزامنة الكشك" to arrayOf("Kiosk sync", "Kiosk-Synchronisierung"),
        "غير مفعّلة" to arrayOf("Not enabled", "Nicht aktiviert"),
        "ربط الكشك" to arrayOf("Connect kiosk", "Kiosk verbinden"),
        "أدخل نفس الرمز في جوال الشخص الآخر لتظهر المنتجات عند الطرفين فوراً. اختر رمزاً يصعب تخمينه، فهو ما يفصل بياناتكم عن غيركم." to arrayOf(
            "Enter the same code on the other person's phone so products appear for both of you instantly. Pick a code that's hard to guess — it's what keeps your data separate from everyone else's.",
            "Gib denselben Code auf dem Handy der anderen Person ein, damit Produkte sofort bei beiden erscheinen. Wähle einen schwer zu erratenden Code — er trennt eure Daten von denen anderer."
        ),
        "رمز الكشك" to arrayOf("Kiosk code", "Kiosk-Code"),
        "اسمك (يظهر على المنتجات التي تضيفها)" to arrayOf("Your name (shown on products you add)", "Dein Name (wird bei deinen Produkten angezeigt)"),
        "ربط" to arrayOf("Connect", "Verbinden"),
        "تم الربط" to arrayOf("Connected", "Verbunden"),
        "الرمز قصير، استخدم 6 أحرف أو أرقام على الأقل" to arrayOf(
            "Code too short, use at least 6 letters/digits", "Code zu kurz, mindestens 6 Zeichen verwenden"
        ),
        "متابعة" to arrayOf("Continue", "Fortfahren"),
        "فصل المزامنة عن هذا الجوال" to arrayOf("Disconnect sync from this phone", "Synchronisierung auf diesem Telefon trennen"),
        "تم الفصل" to arrayOf("Disconnected", "Getrennt"),
        "تخطي (بدون مزامنة)" to arrayOf("Skip (no sync)", "Überspringen (keine Synchronisierung)"),
        "الاسم" to arrayOf("Name", "Name"),
        "إضافة سريعة" to arrayOf("Quick add", "Schnell hinzufügen"),
        "الاسم، الكمية، سعر البيع" to arrayOf("Name, qty, sell price", "Name, Menge, Verkaufspreis"),
        "تصدير PDF" to arrayOf("Export PDF", "Als PDF exportieren"),
        "لا توجد منتجات لتصديرها" to arrayOf("No products to export", "Keine Produkte zum Exportieren"),
        "تعذر إنشاء ملف PDF" to arrayOf("Couldn't create the PDF file", "PDF-Datei konnte nicht erstellt werden"),
        "مخزون الكشك ·" to arrayOf("Kiosk Stock ·", "Kiosk-Bestand ·"),
        "الإجمالي" to arrayOf("Total", "Summe"),
        "جارٍ البحث عن اسم المنتج..." to arrayOf("Looking up the product name...", "Produktname wird gesucht..."),
        "لم يُعثر على اسم تلقائي لهذا الباركود" to arrayOf(
            "No automatic name found for this barcode", "Kein automatischer Name für diesen Barcode gefunden"
        ),
        "جارٍ تحليل الصورة..." to arrayOf("Analyzing photo...", "Foto wird analysiert..."),
        "تعذر تحليل الصورة" to arrayOf("Couldn't analyze the photo", "Foto konnte nicht analysiert werden"),
        "إضافة بالصورة" to arrayOf("Add by photo", "Per Foto hinzufügen"),
        "تعذر تشغيل المزامنة" to arrayOf("Couldn't start sync", "Synchronisierung konnte nicht gestartet werden"),
        "جارٍ الاتصال..." to arrayOf("Connecting...", "Verbindung wird hergestellt..."),
        "تحتاج إنترنت لأول اتصال" to arrayOf("Needs internet for the first connection", "Für die erste Verbindung ist Internet nötig"),
        "متصل" to arrayOf("Connected", "Verbunden"),
        "غير متصل" to arrayOf("Offline", "Offline"),
        "غير متصل (يعمل محلياً)" to arrayOf("Offline (working locally)", "Offline (arbeitet lokal)"),
        "جارٍ قراءة النص على المنتج..." to arrayOf("Reading the text on the product...", "Text auf dem Produkt wird gelesen..."),
        "تعذر الحصول على الصورة" to arrayOf("Couldn't get the photo", "Foto konnte nicht abgerufen werden"),
        "تعذر فتح الماسح" to arrayOf("Couldn't open the scanner", "Scanner konnte nicht geöffnet werden"),
        "لم يتم التعرف على اسم واضح، اكتبه يدوياً" to arrayOf(
            "No clear name was recognized — enter it manually", "Kein eindeutiger Name erkannt – bitte manuell eingeben"
        )
    )
}

fun AlertDialog.Builder.msg(s: String): AlertDialog.Builder = setMessage(L.t(s))

fun AlertDialog.Builder.go() {
    val d = create()
    d.show()
    d.window?.decorView?.layoutDirection = L.dir()
}
