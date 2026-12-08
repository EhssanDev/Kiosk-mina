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
}

class IconView(ctx: Context, var kind: Int, var tint: Int = Color.WHITE) : View(ctx) {
    var iconDp = 24

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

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
        }
        c.restore()
    }
}
