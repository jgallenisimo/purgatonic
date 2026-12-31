package cat.cellodrone.proves

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.view.View

/** Caixa d'un selector (Jordi, 30-12-2026): fons taronja suau, marc taronja i la fletxa a la dreta. */
class SelectorBox private constructor(private val dp: Float, private val fill: Int, private val accent: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    override fun draw(cv: Canvas) {
        val h = 0.75f * dp
        val r = RectF(bounds.left + h, bounds.top + h, bounds.right - h, bounds.bottom - h)
        p.style = Paint.Style.FILL; p.color = fill; cv.drawRoundRect(r, 10 * dp, 10 * dp, p)
        p.style = Paint.Style.STROKE; p.strokeWidth = 1.5f * dp; p.color = accent; cv.drawRoundRect(r, 10 * dp, 10 * dp, p)
        p.strokeWidth = 2 * dp
        val x = bounds.right - 18 * dp; val y = bounds.exactCenterY()
        cv.drawPath(Path().apply { moveTo(x - 5 * dp, y - 2.5f * dp); lineTo(x, y + 2.5f * dp); lineTo(x + 5 * dp, y - 2.5f * dp) }, p)
    }

    override fun setAlpha(a: Int) {}
    override fun setColorFilter(c: android.graphics.ColorFilter?) {}
    @Deprecated("Deprecated in Java") override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT

    companion object {
        fun <T : View> apply(s: T): T {
            val c = s.context; val dp = c.resources.displayMetrics.density
            s.background = SelectorBox(dp, Celmat.accentSoft(c), Celmat.accent(c))
            s.setPadding((8 * dp).toInt(), 0, (30 * dp).toInt(), 0)
            return s
        }
    }
}
