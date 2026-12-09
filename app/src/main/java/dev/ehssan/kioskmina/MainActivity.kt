package dev.ehssan.kioskmina

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.FileProvider
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.File
import java.util.Locale

class MainActivity : Activity() {

    companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        const val AUTH = "dev.ehssan.kioskmina.files"
        const val REQ_PHOTO = 501
        const val REQ_QUICK_PHOTO = 502
    }

    private val bg = Color.rgb(18, 20, 26)
    private val card = Color.rgb(30, 34, 44)
    private val chipBg = Color.rgb(44, 49, 62)
    private val textMain = Color.rgb(237, 239, 244)
    private val textSub = Color.rgb(154, 163, 178)
    private val amber = Color.rgb(245, 166, 35)
    private val red = Color.rgb(248, 113, 113)
    private val dark = Color.rgb(28, 24, 12)

    private val db by lazy { Db(this) }
    private lateinit var content: FrameLayout

    private var backAction: (() -> Unit)? = null
    private var homeQuery = ""
    private var homeRefresh: (() -> Unit)? = null
    private var homeListView: ListView? = null
    private var pendingScrollPos = 0
    private var pendingScrollTop = 0
    private var restoreScrollNext = false
    private var syncState = ""

    // state for the screen currently open in showAdd()
    private var draftPhoto = ""
    private var photoPreview: ImageView? = null
    private var photoButtons: LinearLayout? = null

    // ---------- helpers ----------

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toast(s: String) = Toast.makeText(this, L.t(s), Toast.LENGTH_SHORT).show()

    private fun fmt(n: Double): String = String.format(Locale.US, "%.2f", n)

    private fun rounded(color: Int, r: Int): GradientDrawable {
        val d = GradientDrawable()
        d.setColor(color)
        d.cornerRadius = dp(r).toFloat()
        return d
    }

    private fun lin(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)

    private fun label(text: String, sp: Float, color: Int, bold: Boolean = false): TextView {
        val t = TextView(this)
        t.text = L.t(text)
        t.textSize = sp
        t.setTextColor(color)
        if (bold) t.typeface = Typeface.DEFAULT_BOLD
        return t
    }

    private fun chip(text: String, color: Int = chipBg, textColor: Int = Color.WHITE, onClick: () -> Unit): TextView {
        val t = label(text, 13f, textColor, true)
        t.gravity = Gravity.CENTER
        t.background = rounded(color, 12)
        t.setPadding(dp(14), dp(9), dp(14), dp(9))
        t.setOnClickListener { onClick() }
        return t
    }

    private fun primary(text: String, onClick: () -> Unit): TextView {
        val t = label(text, 16f, dark, true)
        t.gravity = Gravity.CENTER
        t.background = rounded(amber, 16)
        t.setPadding(dp(18), dp(15), dp(18), dp(15))
        t.setOnClickListener { onClick() }
        return t
    }

    private fun secondary(text: String, onClick: () -> Unit): TextView {
        val t = label(text, 15f, textMain, true)
        t.gravity = Gravity.CENTER
        t.background = rounded(chipBg, 16)
        t.setPadding(dp(18), dp(14), dp(18), dp(14))
        t.setOnClickListener { onClick() }
        return t
    }

    private fun icon(kind: Int, sizeDp: Int, color: Int, onClick: (() -> Unit)? = null): IconView {
        val v = IconView(this, kind, color)
        v.iconDp = sizeDp
        if (onClick != null) v.setOnClickListener { onClick() }
        return v
    }

    private fun field(parent: LinearLayout, hint: String, ltr: Boolean, numeric: Boolean = false, decimal: Boolean = false): EditText {
        val l = label(hint, 12f, textSub, true)
        l.setPadding(dp(4), dp(14), dp(4), dp(6))
        parent.addView(l)
        val e = EditText(this)
        e.setSingleLine(true)
        e.textSize = 16f
        e.setTextColor(textMain)
        e.setHintTextColor(textSub)
        e.background = rounded(card, 14)
        e.setPadding(dp(14), 0, dp(14), 0)
        e.inputType = when {
            decimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            numeric -> InputType.TYPE_CLASS_NUMBER
            else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        }
        if (ltr) {
            e.textDirection = View.TEXT_DIRECTION_LTR
            e.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        }
        parent.addView(e, lin(MATCH, dp(50)))
        return e
    }

    /** Remembers where the home list is scrolled to, so the next showHome() can put it back
     *  instead of jumping to the top (e.g. after a quick qty +/- tap). */
    private fun captureScroll() {
        homeListView?.let { lv ->
            pendingScrollPos = lv.firstVisiblePosition
            pendingScrollTop = lv.getChildAt(0)?.top ?: 0
        }
        restoreScrollNext = true
    }

    private fun setScreen(v: View) {
        homeRefresh = null
        content.removeAllViews()
        content.addView(v, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun touch(p: Product) {
        p.updated = System.currentTimeMillis()
        p.by = Sync.who(this)
        db.update(p)
        Sync.push(this, p)
    }

    private fun adjustQty(p: Product, delta: Int) {
        val newQty = p.qty + delta
        if (newQty < 0) return
        p.qty = newQty
        touch(p)
        captureScroll()
        homeRefresh?.invoke()
    }

    private fun deleteProduct(p: Product) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .msg(L.deleteConfirm(p.name))
            .setPositiveButton(L.t("حذف")) { _, _ ->
                if (p.photo.isNotEmpty()) Img.file(this, p.photo).delete()
                db.delete(p.id)
                Sync.remove(this, p)
                toast("تم الحذف")
                showHome()
            }
            .setNegativeButton(L.t("إلغاء"), null)
            .go()
    }

    // ---------- lifecycle ----------

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg

        L.load(this)
        content = FrameLayout(this)
        content.setBackgroundColor(bg)
        content.layoutDirection = L.dir()
        setContentView(content)

        showHome()
        if (Sync.enabled(this)) startSync() else if (!Sync.skipped(this)) showSyncSetup()
    }

    private fun startSync() {
        Sync.onChange = { homeRefresh?.invoke() }
        Sync.onNewProduct = { p -> toast(L.newProduct(p.name, p.by)) }
        Sync.onState = { s -> syncState = s }
        Sync.start(this, db)
    }

    override fun onDestroy() {
        Sync.onChange = null
        Sync.onNewProduct = null
        Sync.onState = null
        Sync.stop()
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val b = backAction
        if (b != null) b() else moveTaskToBack(true)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK) return
        when (requestCode) {
            REQ_PHOTO -> {
                val uri = FileProvider.getUriForFile(this, AUTH, File(cacheDir, "cap.jpg"))
                val saved = Img.saveScaled(this, uri, "prod")
                if (saved == null) {
                    toast("تعذر حفظ الصورة")
                    return
                }
                if (draftPhoto.isNotEmpty()) Img.file(this, draftPhoto).delete()
                draftPhoto = saved
                refreshPhotoUi()
            }
            REQ_QUICK_PHOTO -> handleQuickPhotoResult()
        }
    }

    private fun takePhotoInto(reqCode: Int) {
        val f = File(cacheDir, "cap.jpg")
        f.delete()
        val uri = FileProvider.getUriForFile(this, AUTH, f)
        val i = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        i.putExtra(MediaStore.EXTRA_OUTPUT, uri)
        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = ClipData.newRawUri("", uri)
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(i, reqCode)
        } catch (e: Exception) {
            toast("لا يوجد تطبيق كاميرا")
        }
    }

    private fun takePhoto() = takePhotoInto(REQ_PHOTO)

    private fun quickPhotoAdd() = takePhotoInto(REQ_QUICK_PHOTO)

    private fun handleQuickPhotoResult() {
        val uri = FileProvider.getUriForFile(this, AUTH, File(cacheDir, "cap.jpg"))
        val saved = Img.saveScaled(this, uri, "prod")
        if (saved == null) {
            toast("تعذر حفظ الصورة")
            return
        }
        toast("جارٍ تحليل الصورة...")
        val bmp = Img.decode(Img.file(this, saved), 400)
        if (bmp == null) {
            createQuickPhotoProduct(saved, null)
            return
        }
        Classify.suggestName(bmp) { name -> createQuickPhotoProduct(saved, name) }
    }

    private fun createQuickPhotoProduct(photoFile: String, suggestedName: String?) {
        val now = System.currentTimeMillis()
        val gid = java.util.UUID.randomUUID().toString()
        val name = suggestedName?.replaceFirstChar { it.uppercase() } ?: ""
        if (suggestedName == null) toast("تعذر تحليل الصورة")
        val draft = Product(0, name, 1, 0.0, null, now, now, gid, photoFile, "", Sync.who(this))
        db.insert(draft)
        Sync.push(this, draft)
        showAdd(db.getByGid(gid) ?: draft)
    }

    private fun scanBarcode(onValue: (String) -> Unit) {
        val opts = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .enableAutoZoom()
            .build()
        GmsBarcodeScanning.getClient(this, opts).startScan()
            .addOnSuccessListener { b ->
                val v = b.rawValue
                if (v != null) onValue(v)
            }
            .addOnFailureListener { toast("تعذر فتح ماسح الباركود") }
    }

    private fun scanToHome() {
        scanBarcode { value ->
            val existing = db.getByBarcode(value)
            if (existing != null) {
                showAdd(existing)
                return@scanBarcode
            }
            toast("جارٍ البحث عن اسم المنتج...")
            Lookup.byBarcode(value) { name ->
                if (name != null) {
                    val now = System.currentTimeMillis()
                    val gid = java.util.UUID.randomUUID().toString()
                    val draft = Product(0, name, 1, 0.0, null, now, now, gid, "", value, Sync.who(this))
                    db.insert(draft)
                    Sync.push(this, draft)
                    showAdd(db.getByGid(gid) ?: draft)
                } else {
                    showAdd(null, prefillBarcode = value)
                }
            }
        }
    }

    private fun refreshPhotoUi() {
        val iv = photoPreview ?: return
        if (draftPhoto.isEmpty()) {
            iv.setImageDrawable(null)
        } else {
            Thumbs.load(this, draftPhoto, 400) { bmp -> if (bmp != null) iv.setImageBitmap(bmp) }
        }
        photoButtons?.let { buildPhotoButtons(it) }
    }

    private fun buildPhotoButtons(row: LinearLayout) {
        row.removeAllViews()
        row.addView(chip(if (draftPhoto.isEmpty()) "التقط صورة" else "تغيير الصورة") { takePhoto() })
        if (draftPhoto.isNotEmpty()) {
            row.addView(
                chip("إزالة الصورة", Color.rgb(120, 40, 40)) {
                    Img.file(this, draftPhoto).delete()
                    draftPhoto = ""
                    refreshPhotoUi()
                },
                lin(WRAP, WRAP).also { it.marginStart = dp(10) }
            )
        }
    }

    // ---------- home ----------

    private fun exportPdf() {
        val list = db.all()
        if (list.isEmpty()) {
            toast("لا توجد منتجات لتصديرها")
            return
        }
        val file = Pdf.export(this, list)
        if (file == null) {
            toast("تعذر إنشاء ملف PDF")
            return
        }
        val uri = FileProvider.getUriForFile(this, AUTH, file)
        val i = Intent(Intent.ACTION_SEND)
        i.type = "application/pdf"
        i.putExtra(Intent.EXTRA_STREAM, uri)
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        startActivity(Intent.createChooser(i, L.t("تصدير PDF")))
    }

    // table column widths, shared by the header row, the product rows and the quick-add row
    private val colThumb get() = dp(40)
    private val colQty get() = dp(96)
    private val colSell get() = dp(70)
    private val colBuy get() = dp(70)

    private fun showHome() {
        backAction = null
        val screen = FrameLayout(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(16), dp(16), 0)

        var products = db.all()

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val titleCol = LinearLayout(this)
        titleCol.orientation = LinearLayout.VERTICAL
        titleCol.addView(label("مخزون الكشك", 22f, textMain, true))
        val subtitleLabel = label("", 13f, textSub)
        fun updateSubtitle() {
            val totalValue = products.sumOf { it.qty * it.sellPrice }
            val subtitle = StringBuilder(L.count(products.size)).append("   ·   ").append(L.t("المجموع")).append(" ").append(fmt(totalValue))
            if (Sync.enabled(this)) subtitle.append("   ·   ").append(L.t(syncState))
            subtitleLabel.text = subtitle.toString()
        }
        updateSubtitle()
        titleCol.addView(subtitleLabel, lin(WRAP, WRAP).also { it.topMargin = dp(2) })
        head.addView(titleCol, lin(0, WRAP, 1f))
        head.addView(icon(Ic.PDF, 18, textSub) { exportPdf() }, lin(dp(36), dp(36)))
        head.addView(icon(Ic.GEAR, 20, textSub) { showSyncSetup() }, lin(dp(36), dp(36)).also { it.marginStart = dp(4) })
        head.addView(icon(Ic.PLUS, 26, dark) { showAdd(null) }.also {
            it.background = rounded(amber, 22)
        }, lin(dp(44), dp(44)).also { it.marginStart = dp(6) })
        col.addView(head)

        // search + scan
        val pill = LinearLayout(this)
        pill.orientation = LinearLayout.HORIZONTAL
        pill.gravity = Gravity.CENTER_VERTICAL
        pill.background = rounded(card, 18)
        pill.setPadding(dp(14), 0, dp(6), 0)
        pill.addView(icon(Ic.SEARCH, 20, textSub), lin(dp(26), dp(26)))
        val search = EditText(this)
        search.setSingleLine(true)
        search.hint = L.t("ابحث باسم المنتج")
        search.textSize = 16f
        search.setTextColor(textMain)
        search.setHintTextColor(textSub)
        search.setBackgroundColor(Color.TRANSPARENT)
        search.setPadding(dp(10), 0, dp(10), 0)
        search.inputType = InputType.TYPE_CLASS_TEXT
        search.setText(homeQuery)
        pill.addView(search, lin(0, dp(52), 1f))
        val clear = icon(Ic.CLOSE, 18, textSub) { search.setText("") }
        pill.addView(clear, lin(dp(40), dp(40)))
        pill.addView(icon(Ic.SCAN, 20, textSub) { scanToHome() }, lin(dp(40), dp(40)))
        pill.addView(icon(Ic.CAMERA, 20, textSub) { quickPhotoAdd() }, lin(dp(40), dp(40)))
        col.addView(pill, lin(MATCH, dp(54)).also { it.topMargin = dp(14) })

        // quick add row — type a product straight into the table without opening a screen
        col.addView(
            label("إضافة سريعة", 11f, textSub, true),
            lin(WRAP, WRAP).also { it.topMargin = dp(16); it.bottomMargin = dp(6) }
        )
        val quick = LinearLayout(this)
        quick.orientation = LinearLayout.HORIZONTAL
        quick.gravity = Gravity.CENTER_VERTICAL
        quick.setPadding(0, 0, 0, 0)

        fun quickField(hint: String, weight: Float, ltr: Boolean, numeric: Boolean, decimal: Boolean): EditText {
            val e = EditText(this)
            e.setSingleLine(true)
            e.hint = L.t(hint)
            e.textSize = 14f
            e.setTextColor(textMain)
            e.setHintTextColor(textSub)
            e.background = rounded(card, 12)
            e.setPadding(dp(10), 0, dp(10), 0)
            e.inputType = when {
                decimal -> InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                numeric -> InputType.TYPE_CLASS_NUMBER
                else -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            }
            if (ltr) {
                e.textDirection = View.TEXT_DIRECTION_LTR
                e.gravity = Gravity.CENTER
            }
            quick.addView(e, lin(0, dp(46), weight).also { it.marginEnd = dp(6) })
            return e
        }
        val qName = quickField("الاسم", 2f, false, false, false)
        val qQty = quickField("الكمية", 1f, true, true, false)
        val qSell = quickField("سعر البيع", 1f, true, true, true)
        val qBuy = quickField("سعر الشراء", 1f, true, true, true)
        col.addView(quick, lin(MATCH, WRAP))

        // table header
        val tHead = LinearLayout(this)
        tHead.orientation = LinearLayout.HORIZONTAL
        tHead.gravity = Gravity.CENTER_VERTICAL
        tHead.background = rounded(Color.rgb(24, 27, 35), 10)
        tHead.setPadding(dp(10), dp(10), dp(10), dp(10))
        tHead.addView(View(this), lin(colThumb, WRAP))
        tHead.addView(label("الاسم", 11f, textSub, true), lin(0, WRAP, 1f).also { it.marginStart = dp(10) })
        tHead.addView(label("الكمية", 11f, textSub, true).also { it.gravity = Gravity.CENTER }, lin(colQty, WRAP))
        tHead.addView(label("سعر البيع", 11f, textSub, true).also { it.gravity = Gravity.CENTER }, lin(colSell, WRAP))
        tHead.addView(label("سعر الشراء", 11f, textSub, true).also { it.gravity = Gravity.CENTER }, lin(colBuy, WRAP))
        col.addView(tHead, lin(MATCH, WRAP).also { it.topMargin = dp(18) })

        val listHolder = FrameLayout(this)
        col.addView(listHolder, lin(MATCH, 0, 1f).also { it.topMargin = dp(8) })

        fun rebuildList() {
            listHolder.removeAllViews()
            val shown = if (homeQuery.isBlank()) products
            else products.filter { it.name.contains(homeQuery, ignoreCase = true) }

            if (shown.isEmpty()) {
                homeListView = null
                val empty = label(if (products.isEmpty()) "لا توجد منتجات" else "لا نتائج مطابقة", 15f, textSub)
                empty.gravity = Gravity.CENTER
                listHolder.addView(empty, FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER))
                return
            }

            val list = ListView(this)
            homeListView = list
            list.divider = null
            list.setPadding(0, 0, 0, dp(24))
            list.clipToPadding = false
            list.adapter = ProductAdapter(shown)
            listHolder.addView(list, FrameLayout.LayoutParams(MATCH, MATCH))

            if (restoreScrollNext) {
                restoreScrollNext = false
                val pos = pendingScrollPos
                val top = pendingScrollTop
                list.post { list.setSelectionFromTop(pos, top) }
            }
        }
        rebuildList()

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                homeQuery = s?.toString() ?: ""
                rebuildList()
            }
        })

        val addBtn = icon(Ic.PLUS, 20, dark) {
            val name = qName.text.toString().trim()
            if (name.isEmpty()) {
                toast("اكتب اسم المنتج")
                return@icon
            }
            val sell = qSell.text.toString().trim().toDoubleOrNull()
            if (sell == null) {
                toast("اكتب سعر بيع صحيح")
                return@icon
            }
            val qty = qQty.text.toString().trim().toIntOrNull() ?: 0
            val buyText = qBuy.text.toString().trim()
            val buy = if (buyText.isEmpty()) null else buyText.toDoubleOrNull()
            val now = System.currentTimeMillis()
            val gid = java.util.UUID.randomUUID().toString()
            val p = Product(0, name, qty, sell, buy, now, now, gid, "", "", Sync.who(this))
            db.insert(p)
            Sync.push(this, p)
            qName.setText(""); qQty.setText(""); qSell.setText(""); qBuy.setText("")
            products = db.all()
            updateSubtitle()
            rebuildList()
            qName.requestFocus()
        }
        addBtn.background = rounded(amber, 12)
        quick.addView(addBtn, lin(dp(46), dp(46)))

        homeRefresh = { showHome() }
        screen.addView(col, FrameLayout.LayoutParams(MATCH, MATCH))
        setScreen(screen)
    }

    private inner class ProductAdapter(val items: List<Product>) : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(position: Int) = items[position]
        override fun getItemId(position: Int) = items[position].id

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val p = items[position]

            val row = LinearLayout(this@MainActivity)
            row.orientation = LinearLayout.HORIZONTAL
            row.gravity = Gravity.CENTER_VERTICAL
            row.background = rounded(card, 14)
            row.setPadding(dp(10), dp(8), dp(10), dp(8))

            val thumbBox = FrameLayout(this@MainActivity)
            thumbBox.background = rounded(chipBg, 10)
            if (p.photo.isNotEmpty()) {
                val iv = ImageView(this@MainActivity)
                iv.scaleType = ImageView.ScaleType.CENTER_CROP
                thumbBox.addView(iv, FrameLayout.LayoutParams(MATCH, MATCH))
                Thumbs.load(this@MainActivity, p.photo, 160) { bmp -> if (bmp != null) iv.setImageBitmap(bmp) }
            } else {
                thumbBox.addView(icon(Ic.IMAGE, 18, textSub), FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER))
            }
            row.addView(thumbBox, lin(colThumb, colThumb))

            row.addView(
                label(p.name, 15f, textMain, true),
                lin(0, WRAP, 1f).also { it.marginStart = dp(10) }
            )

            val stepper = LinearLayout(this@MainActivity)
            stepper.orientation = LinearLayout.HORIZONTAL
            stepper.gravity = Gravity.CENTER_VERTICAL
            stepper.background = rounded(chipBg, 14)
            stepper.setPadding(dp(4), dp(4), dp(4), dp(4))
            stepper.addView(icon(Ic.MINUS, 14, textMain) { adjustQty(p, -1) }, lin(dp(28), dp(28)))
            val qtyLabel = label(p.qty.toString(), 14f, textMain, true)
            qtyLabel.gravity = Gravity.CENTER
            qtyLabel.textDirection = View.TEXT_DIRECTION_LTR
            stepper.addView(qtyLabel, lin(dp(28), WRAP))
            stepper.addView(icon(Ic.PLUS, 14, textMain) { adjustQty(p, 1) }, lin(dp(28), dp(28)))
            row.addView(stepper, lin(colQty, WRAP))

            row.addView(
                label(fmt(p.sellPrice), 13f, textSub).also { it.textDirection = View.TEXT_DIRECTION_LTR; it.gravity = Gravity.CENTER },
                lin(colSell, WRAP)
            )
            row.addView(
                label(p.buyPrice?.let { fmt(it) } ?: "—", 13f, textSub).also { it.textDirection = View.TEXT_DIRECTION_LTR; it.gravity = Gravity.CENTER },
                lin(colBuy, WRAP)
            )

            row.setOnClickListener { showAdd(p) }
            row.setOnLongClickListener { deleteProduct(p); true }

            val wrapper = FrameLayout(this@MainActivity)
            wrapper.addView(row, FrameLayout.LayoutParams(MATCH, WRAP))
            wrapper.setPadding(0, 0, 0, dp(8))
            return wrapper
        }
    }

    // ---------- add / edit ----------

    private fun showAdd(edit: Product?, prefillBarcode: String = "") {
        backAction = { showHome() }
        draftPhoto = edit?.photo ?: ""
        val screen = FrameLayout(this)
        val scroll = ScrollView(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(16), dp(16), dp(24))

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        head.addView(icon(Ic.BACK, 26, textMain) { backAction?.invoke() }, lin(dp(44), dp(44)))
        head.addView(
            label(if (edit != null) "تعديل منتج" else "إضافة منتج", 20f, textMain, true),
            lin(0, WRAP, 1f).also { it.marginStart = dp(6) }
        )
        col.addView(head)

        // photo
        val photoRow = LinearLayout(this)
        photoRow.orientation = LinearLayout.HORIZONTAL
        photoRow.gravity = Gravity.CENTER_VERTICAL
        val preview = ImageView(this)
        preview.scaleType = ImageView.ScaleType.CENTER_CROP
        preview.background = rounded(card, 14)
        photoPreview = preview
        photoRow.addView(preview, lin(dp(74), dp(74)))
        val btnCol = LinearLayout(this)
        btnCol.orientation = LinearLayout.HORIZONTAL
        photoButtons = btnCol
        photoRow.addView(btnCol, lin(WRAP, WRAP).also { it.marginStart = dp(14) })
        col.addView(photoRow, lin(MATCH, WRAP).also { it.topMargin = dp(16) })
        refreshPhotoUi()

        val nameEt = field(col, "اسم المنتج *", ltr = false)
        nameEt.setText(edit?.name ?: "")

        val qtyEt = field(col, "الكمية", ltr = true, numeric = true)
        qtyEt.setText((edit?.qty ?: 0).toString())

        val sellEt = field(col, "سعر البيع *", ltr = true, numeric = true, decimal = true)
        sellEt.setText(edit?.let { fmt(it.sellPrice) } ?: "")

        val buyEt = field(col, "سعر الشراء (اختياري)", ltr = true, numeric = true, decimal = true)
        buyEt.setText(edit?.buyPrice?.let { fmt(it) } ?: "")

        val barcodeLabel = label("الباركود", 12f, textSub, true)
        barcodeLabel.setPadding(dp(4), dp(14), dp(4), dp(6))
        col.addView(barcodeLabel)
        val barcodeRow = LinearLayout(this)
        barcodeRow.orientation = LinearLayout.HORIZONTAL
        barcodeRow.gravity = Gravity.CENTER_VERTICAL
        val barcodeEt = EditText(this)
        barcodeEt.setSingleLine(true)
        barcodeEt.textSize = 16f
        barcodeEt.setTextColor(textMain)
        barcodeEt.setHintTextColor(textSub)
        barcodeEt.background = rounded(card, 14)
        barcodeEt.setPadding(dp(14), 0, dp(14), 0)
        barcodeEt.textDirection = View.TEXT_DIRECTION_LTR
        barcodeEt.gravity = Gravity.START or Gravity.CENTER_VERTICAL
        barcodeEt.setText(if (edit != null) edit.barcode else prefillBarcode)
        barcodeRow.addView(barcodeEt, lin(0, dp(50), 1f))
        barcodeRow.addView(icon(Ic.SCAN, 22, textSub) {
            scanBarcode { v -> barcodeEt.setText(v) }
        }.also { it.background = rounded(chipBg, 12) }, lin(dp(50), dp(50)).also { it.marginStart = dp(8) })
        col.addView(barcodeRow)

        col.addView(primary("حفظ") {
            val name = nameEt.text.toString().trim()
            if (name.isEmpty()) {
                toast("اكتب اسم المنتج")
                return@primary
            }
            val sell = sellEt.text.toString().trim().toDoubleOrNull()
            if (sell == null) {
                toast("اكتب سعر بيع صحيح")
                return@primary
            }
            val qty = qtyEt.text.toString().trim().toIntOrNull() ?: 0
            val buyText = buyEt.text.toString().trim()
            val buy = if (buyText.isEmpty()) null else buyText.toDoubleOrNull()
            val barcode = barcodeEt.text.toString().trim()
            val now = System.currentTimeMillis()
            val who = Sync.who(this)
            val toSave: Product
            if (edit != null) {
                edit.name = name
                edit.qty = qty
                edit.sellPrice = sell
                edit.buyPrice = buy
                edit.photo = draftPhoto
                edit.barcode = barcode
                edit.updated = now
                edit.by = who
                db.update(edit)
                toSave = edit
            } else {
                val gid = java.util.UUID.randomUUID().toString()
                val p = Product(0, name, qty, sell, buy, now, now, gid, draftPhoto, barcode, who)
                db.insert(p)
                toSave = p
            }
            Sync.push(this, toSave)
            toast("تم الحفظ")
            showHome()
        }, lin(MATCH, WRAP).also { it.topMargin = dp(20) })

        if (edit != null) {
            val delRow = FrameLayout(this)
            delRow.addView(
                chip("حذف", Color.rgb(120, 40, 40)) { deleteProduct(edit) },
                FrameLayout.LayoutParams(WRAP, WRAP, Gravity.CENTER)
            )
            col.addView(delRow, lin(MATCH, WRAP).also { it.topMargin = dp(14) })
        }

        scroll.addView(col, lin(MATCH, WRAP))
        screen.addView(scroll, lin(MATCH, MATCH))
        setScreen(screen)
    }

    // ---------- sync setup ----------

    private fun showSyncSetup() {
        backAction = { showHome() }
        val sv = ScrollView(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(20), dp(24), dp(20), dp(28))
        sv.addView(col)
        col.addView(label("ربط الكشك", 26f, textMain, true))
        col.addView(
            label(
                "أدخل نفس الرمز في جوال الشخص الآخر لتظهر المنتجات عند الطرفين فوراً. اختر رمزاً يصعب تخمينه، فهو ما يفصل بياناتكم عن غيركم.",
                14f, textSub
            ).also { it.setPadding(0, dp(8), 0, dp(8)) }
        )
        val code = field(col, "رمز الكشك", true)
        code.setText(Sync.kiosk(this))
        val who = field(col, "اسمك (يظهر على المنتجات التي تضيفها)", false)
        who.setText(Sync.who(this))
        col.addView(primary("ربط") {
            val c = Sync.normCode(code.text.toString())
            val w = who.text.toString().trim()
            if (c.length < 6) {
                toast("الرمز قصير، استخدم 6 أحرف أو أرقام على الأقل")
                return@primary
            }
            val old = Sync.kiosk(this)
            val go = {
                if (old != c) {
                    for (p in db.clearAll()) if (p.photo.isNotEmpty()) Img.file(this, p.photo).delete()
                }
                Sync.connect(this, c, w)
                startSync()
                toast("تم الربط")
                showHome()
            }
            if (old.isNotEmpty() && old != c) {
                AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                    .msg(L.switchCodeWarn())
                    .setPositiveButton(L.t("متابعة")) { _, _ -> go() }
                    .setNegativeButton(L.t("إلغاء"), null)
                    .go()
            } else {
                go()
            }
        }, lin(MATCH, WRAP).also { it.topMargin = dp(22) })
        if (Sync.enabled(this)) {
            col.addView(secondary("فصل المزامنة عن هذا الجوال") {
                Sync.disconnect(this)
                syncState = ""
                toast("تم الفصل")
                showHome()
            }, lin(MATCH, WRAP).also { it.topMargin = dp(10) })
        } else {
            col.addView(secondary("تخطي (بدون مزامنة)") {
                Sync.skip(this)
                showHome()
            }, lin(MATCH, WRAP).also { it.topMargin = dp(10) })
        }
        setScreen(sv)
    }
}
