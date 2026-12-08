package dev.ehssan.kioskmina

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {

    companion object {
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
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

    private fun adjustQty(p: Product, delta: Int) {
        val newQty = p.qty + delta
        if (newQty < 0) return
        p.qty = newQty
        p.updated = System.currentTimeMillis()
        db.update(p)
        captureScroll()
        homeRefresh?.invoke()
    }

    private fun deleteProduct(p: Product) {
        AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
            .msg(L.deleteConfirm(p.name))
            .setPositiveButton(L.t("حذف")) { _, _ ->
                db.delete(p.id)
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
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val b = backAction
        if (b != null) b() else moveTaskToBack(true)
    }

    // ---------- home ----------

    private fun showHome() {
        backAction = null
        val screen = FrameLayout(this)
        val col = LinearLayout(this)
        col.orientation = LinearLayout.VERTICAL
        col.setPadding(dp(16), dp(16), dp(16), 0)

        val products = db.all()
        val totalValue = products.sumOf { it.qty * it.sellPrice }

        val head = LinearLayout(this)
        head.orientation = LinearLayout.HORIZONTAL
        head.gravity = Gravity.CENTER_VERTICAL
        val titleCol = LinearLayout(this)
        titleCol.orientation = LinearLayout.VERTICAL
        titleCol.addView(label("مخزون الكشك", 22f, textMain, true))
        titleCol.addView(
            label(L.count(products.size) + "   ·   " + L.t("المجموع") + " " + fmt(totalValue), 13f, textSub),
            lin(WRAP, WRAP).also { it.topMargin = dp(2) }
        )
        head.addView(titleCol, lin(0, WRAP, 1f))
        head.addView(icon(Ic.PLUS, 26, dark) { showAdd(null) }.also {
            it.background = rounded(amber, 22)
        }, lin(dp(44), dp(44)))
        col.addView(head)

        // search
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
        col.addView(pill, lin(MATCH, dp(54)).also { it.topMargin = dp(14) })

        val listHolder = FrameLayout(this)
        col.addView(listHolder, lin(MATCH, 0, 1f).also { it.topMargin = dp(10) })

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
            row.setPadding(dp(14), dp(12), dp(10), dp(12))

            val textCol = LinearLayout(this@MainActivity)
            textCol.orientation = LinearLayout.VERTICAL
            textCol.addView(label(p.name, 16f, textMain, true))
            val priceLine = StringBuilder()
            priceLine.append(L.t("سعر البيع")).append(": ").append(fmt(p.sellPrice))
            if (p.buyPrice != null) {
                priceLine.append("   ·   ").append(L.t("سعر الشراء")).append(": ").append(fmt(p.buyPrice!!))
            }
            textCol.addView(
                label(priceLine.toString(), 13f, textSub).also { it.textDirection = View.TEXT_DIRECTION_LTR; it.gravity = Gravity.START },
                lin(WRAP, WRAP).also { it.topMargin = dp(3) }
            )
            row.addView(textCol, lin(0, WRAP, 1f))

            val stepper = LinearLayout(this@MainActivity)
            stepper.orientation = LinearLayout.HORIZONTAL
            stepper.gravity = Gravity.CENTER_VERTICAL
            stepper.background = rounded(chipBg, 14)
            stepper.setPadding(dp(4), dp(4), dp(4), dp(4))
            stepper.addView(icon(Ic.MINUS, 16, textMain) { adjustQty(p, -1) }, lin(dp(32), dp(32)))
            val qtyLabel = label(p.qty.toString(), 15f, textMain, true)
            qtyLabel.gravity = Gravity.CENTER
            qtyLabel.textDirection = View.TEXT_DIRECTION_LTR
            stepper.addView(qtyLabel, lin(dp(34), WRAP))
            stepper.addView(icon(Ic.PLUS, 16, textMain) { adjustQty(p, 1) }, lin(dp(32), dp(32)))
            row.addView(stepper, lin(WRAP, WRAP).also { it.marginStart = dp(10) })

            row.setOnClickListener { showAdd(p) }
            row.setOnLongClickListener { deleteProduct(p); true }

            val wrapper = FrameLayout(this@MainActivity)
            wrapper.addView(row, FrameLayout.LayoutParams(MATCH, WRAP))
            wrapper.setPadding(0, 0, 0, dp(10))
            return wrapper
        }
    }

    // ---------- add / edit ----------

    private fun showAdd(edit: Product?) {
        backAction = { showHome() }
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

        val nameEt = field(col, "اسم المنتج *", ltr = false)
        nameEt.setText(edit?.name ?: "")

        val qtyEt = field(col, "الكمية", ltr = true, numeric = true)
        qtyEt.setText((edit?.qty ?: 0).toString())

        val sellEt = field(col, "سعر البيع *", ltr = true, numeric = true, decimal = true)
        sellEt.setText(edit?.let { fmt(it.sellPrice) } ?: "")

        val buyEt = field(col, "سعر الشراء (اختياري)", ltr = true, numeric = true, decimal = true)
        buyEt.setText(edit?.buyPrice?.let { fmt(it) } ?: "")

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
            val now = System.currentTimeMillis()
            if (edit != null) {
                edit.name = name
                edit.qty = qty
                edit.sellPrice = sell
                edit.buyPrice = buy
                edit.updated = now
                db.update(edit)
            } else {
                db.insert(Product(0, name, qty, sell, buy, now, now))
            }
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
}
