package dev.ehssan.kioskmina

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Renders the product list as a simple RTL table and writes it to a PDF in the cache dir. */
object Pdf {
    private const val PAGE_W = 595
    private const val PAGE_H = 842
    private const val MARGIN = 36f

    fun export(ctx: Context, products: List<Product>): File? {
        if (products.isEmpty()) return null

        val titlePaint = TextPaint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = 18f
        }
        val headerPaint = TextPaint().apply {
            isAntiAlias = true
            color = Color.BLACK
            textSize = 11f
            isFakeBoldText = true
        }
        val cellPaint = TextPaint().apply {
            isAntiAlias = true
            color = Color.rgb(30, 30, 30)
            textSize = 11f
        }
        val linePaint = Paint().apply {
            color = Color.rgb(210, 210, 210)
            strokeWidth = 1f
        }

        // RTL column order: name is the widest, rightmost column.
        val colBuyX = MARGIN
        val colBuyW = 110f
        val colSellX = colBuyX + colBuyW
        val colSellW = 110f
        val colQtyX = colSellX + colSellW
        val colQtyW = 70f
        val colNameX = colQtyX + colQtyW
        val colNameW = (PAGE_W - MARGIN) - colNameX

        fun cellLayout(text: String, width: Float, paint: TextPaint): StaticLayout {
            val w = width.toInt().coerceAtLeast(20)
            return StaticLayout.Builder.obtain(text, 0, text.length, paint, w)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setTextDirection(TextDirectionHeuristics.RTL)
                .build()
        }

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
        var canvas = page.canvas
        var y = MARGIN

        val now = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        val title = cellLayout(L.t("مخزون الكشك") + " · " + now, PAGE_W - 2 * MARGIN, titlePaint)
        canvas.save(); canvas.translate(MARGIN, y); title.draw(canvas); canvas.restore()
        y += title.height + 16f

        fun drawHeaderRow() {
            val hName = cellLayout(L.t("الاسم"), colNameW, headerPaint)
            val hQty = cellLayout(L.t("الكمية"), colQtyW, headerPaint)
            val hSell = cellLayout(L.t("سعر البيع"), colSellW, headerPaint)
            val hBuy = cellLayout(L.t("سعر الشراء"), colBuyW, headerPaint)
            canvas.save(); canvas.translate(colNameX, y); hName.draw(canvas); canvas.restore()
            canvas.save(); canvas.translate(colQtyX, y); hQty.draw(canvas); canvas.restore()
            canvas.save(); canvas.translate(colSellX, y); hSell.draw(canvas); canvas.restore()
            canvas.save(); canvas.translate(colBuyX, y); hBuy.draw(canvas); canvas.restore()
            y += 20f
            canvas.drawLine(MARGIN, y, PAGE_W - MARGIN, y, linePaint)
            y += 8f
        }
        drawHeaderRow()

        fun newPage() {
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(PAGE_W, PAGE_H, pageNum).create())
            canvas = page.canvas
            y = MARGIN
            drawHeaderRow()
        }

        var totalValue = 0.0
        for (p in products) {
            totalValue += p.qty * p.sellPrice
            val nameL = cellLayout(p.name, colNameW, cellPaint)
            val qtyL = cellLayout(p.qty.toString(), colQtyW, cellPaint)
            val sellL = cellLayout(String.format(Locale.US, "%.2f", p.sellPrice), colSellW, cellPaint)
            val buyL = cellLayout(p.buyPrice?.let { String.format(Locale.US, "%.2f", it) } ?: "—", colBuyW, cellPaint)
            val rowH = maxOf(nameL.height, qtyL.height, sellL.height, buyL.height) + 10f

            if (y + rowH > PAGE_H - MARGIN) newPage()

            canvas.save(); canvas.translate(colNameX, y); nameL.draw(canvas); canvas.restore()
            canvas.save(); canvas.translate(colQtyX, y); qtyL.draw(canvas); canvas.restore()
            canvas.save(); canvas.translate(colSellX, y); sellL.draw(canvas); canvas.restore()
            canvas.save(); canvas.translate(colBuyX, y); buyL.draw(canvas); canvas.restore()
            y += rowH
            canvas.drawLine(MARGIN, y - 4f, PAGE_W - MARGIN, y - 4f, linePaint)
        }

        y += 14f
        if (y > PAGE_H - MARGIN) newPage()
        val totalL = cellLayout(
            L.t("الإجمالي") + ": " + String.format(Locale.US, "%.2f", totalValue),
            PAGE_W - 2 * MARGIN, headerPaint
        )
        canvas.save(); canvas.translate(MARGIN, y); totalL.draw(canvas); canvas.restore()

        doc.finishPage(page)

        val file = File(ctx.cacheDir, "kiosk_mina_export.pdf")
        return try {
            FileOutputStream(file).use { doc.writeTo(it) }
            file
        } catch (e: Exception) {
            null
        } finally {
            doc.close()
        }
    }
}
