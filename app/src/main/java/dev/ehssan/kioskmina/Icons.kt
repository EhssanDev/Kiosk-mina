package dev.ehssan.kioskmina

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

object Ic {
    const val PLUS = 0
    const val MINUS = 1
    const val SEARCH = 2
    const val TRASH = 3
    const val CLOSE = 4
    const val BACK = 5
    const val CAMERA = 6
    const val GEAR = 7
    const val SCAN = 8
    const val IMAGE = 9
    const val PDF = 10
    const val TABLE = 11
}

class IconView(ctx: Context, var kind: Int, var tint: Int = Color.WHITE) : View(ctx) {
    var iconDp = 24

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    // A bare View reports a suggested size of 0, so wrap_content would otherwise
    // collapse this icon to nothing. Always report a real size based on iconDp.
    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val d = resources.displayMetrics.density * iconDp / 24f
        val wanted = (24f * d).toInt().coerceAtLeast(1)
        setMeasuredDimension(
            resolveSize(wanted, widthMeasureSpec),
            resolveSize(wanted, heightMeasureSpec)
        )
    }

    private fun poly(c: Canvas, vararg pts: Float) {
        path.reset()
        path.moveTo(pts[0], pts[1])
        var i = 2
        while (i < pts.size) {
            path.lineTo(pts[i], pts[i + 1])
            i += 2
        }
        c.drawPath(path, p)
    }

    override fun onDraw(c: Canvas) {
        val d = resources.displayMetrics.density * iconDp / 24f
        c.save()
        c.translate((width - 24f * d) / 2f, (height - 24f * d) / 2f)
        c.scale(d, d)
        p.color = tint
        p.strokeWidth = 1.9f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        p.style = Paint.Style.STROKE

        when (kind) {
            Ic.PLUS -> {
                poly(c, 12f, 5f, 12f, 19f)
                poly(c, 5f, 12f, 19f, 12f)
            }
            Ic.MINUS -> {
                poly(c, 5f, 12f, 19f, 12f)
            }
            Ic.SEARCH -> {
                c.drawCircle(10.8f, 10.8f, 6.2f, p)
                poly(c, 15.4f, 15.4f, 20f, 20f)
            }
            Ic.TRASH -> {
                poly(c, 4f, 7f, 20f, 7f)
                poly(c, 6f, 7f, 7f, 20f, 17f, 20f, 18f, 7f)
                poly(c, 9.5f, 4f, 14.5f, 4f)
            }
            Ic.CLOSE -> {
                poly(c, 6f, 6f, 18f, 18f)
                poly(c, 18f, 6f, 6f, 18f)
            }
            Ic.BACK -> poly(c, 15f, 5f, 8f, 12f, 15f, 19f)
            Ic.CAMERA -> {
                path.reset()
                path.addRoundRect(4f, 8f, 20f, 19f, 2.5f, 2.5f, Path.Direction.CW)
                c.drawPath(path, p)
                poly(c, 9f, 5f, 9.9f, 8f)
                poly(c, 15f, 5f, 14.1f, 8f)
                poly(c, 9f, 5f, 15f, 5f)
                c.drawCircle(12f, 13.3f, 3.1f, p)
            }
            Ic.GEAR -> {
                c.drawCircle(12f, 12f, 6.2f, p)
                c.drawCircle(12f, 12f, 2.3f, p)
                poly(c, 12f, 3.2f, 12f, 5.6f)
                poly(c, 12f, 18.4f, 12f, 20.8f)
                poly(c, 3.2f, 12f, 5.6f, 12f)
                poly(c, 18.4f, 12f, 20.8f, 12f)
            }
            Ic.SCAN -> {
                poly(c, 4f, 8f, 4f, 4f, 8f, 4f)
                poly(c, 16f, 4f, 20f, 4f, 20f, 8f)
                poly(c, 20f, 16f, 20f, 20f, 16f, 20f)
                poly(c, 8f, 20f, 4f, 20f, 4f, 16f)
                val w = p.strokeWidth
                p.strokeWidth = w * 1.6f
                poly(c, 8.5f, 8f, 8.5f, 16f)
                poly(c, 12f, 8f, 12f, 16f)
                p.strokeWidth = w * 0.8f
                poly(c, 15.2f, 8f, 15.2f, 16f)
                p.strokeWidth = w
            }
            Ic.IMAGE -> {
                path.reset()
                path.addRoundRect(4f, 5f, 20f, 19f, 2.5f, 2.5f, Path.Direction.CW)
                c.drawPath(path, p)
                c.drawCircle(9f, 10f, 1.6f, p)
                poly(c, 5f, 18f, 11f, 11f, 15f, 14.5f, 19f, 9.5f)
            }
            Ic.PDF -> {
                path.reset()
                path.moveTo(6f, 3f)
                path.lineTo(14f, 3f)
                path.lineTo(18f, 7f)
                path.lineTo(18f, 21f)
                path.lineTo(6f, 21f)
                path.close()
                c.drawPath(path, p)
                poly(c, 14f, 3f, 14f, 7f, 18f, 7f)
                poly(c, 8.5f, 12f, 15.5f, 12f)
                poly(c, 8.5f, 15.5f, 15.5f, 15.5f)
                poly(c, 8.5f, 19f, 13f, 19f)
            }
            Ic.TABLE -> {
                path.reset()
                path.addRoundRect(4f, 5f, 20f, 19f, 2.2f, 2.2f, Path.Direction.CW)
                c.drawPath(path, p)
                poly(c, 4f, 10.3f, 20f, 10.3f)
                poly(c, 11f, 5f, 11f, 19f)
            }
        }
        c.restore()
    }
}
