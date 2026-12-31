package cat.cellodrone.proves

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.View
import kotlin.math.abs

/**
 * Referència visual del repte d'escales mentre es toca (Jordi, 30-12-2026): una barra amb la part verda i la
 * vermella del temps fins ara, i a sota la tendència (la desviació mitjana) entre «baix» i «alt».
 */
class TrendBar(c: Context) : View(c) {
    private val dp = resources.displayMetrics.density
    private val green = 0xFF2E9E5B.toInt()
    private val red = 0xFFD6453D.toInt()
    private val line = c.getColor(R.color.celmat_line)
    private val muted = Celmat.muted(c)
    private val ink = Celmat.ink(c)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Celmat.font(c, 500); textSize = 12 * dp }
    private val r = RectF()

    private var percent = -1          // -1 = encara res
    private var mean = 0.0
    private var tolerance = 5.0

    fun set(percent: Int, mean: Double, tolerance: Double) {
        this.percent = percent; this.mean = mean; this.tolerance = tolerance; invalidate()
    }

    fun clear() { percent = -1; invalidate() }

    override fun onMeasure(w: Int, h: Int) = setMeasuredDimension(MeasureSpec.getSize(w), (52 * dp).toInt())

    override fun onDraw(cv: Canvas) {
        val left = 22 * dp; val right = width - 22 * dp
        // Barra verd / vermell
        val top = 4 * dp; val h = 14 * dp
        r.set(left, top, right, top + h)
        paint.color = line; cv.drawRoundRect(r, h / 2, h / 2, paint)
        if (percent >= 0) {
            val split = left + (right - left) * percent / 100f
            cv.save(); cv.clipRect(left, top, split, top + h); paint.color = green; cv.drawRoundRect(r, h / 2, h / 2, paint); cv.restore()
            cv.save(); cv.clipRect(split, top, right, top + h); paint.color = red; cv.drawRoundRect(r, h / 2, h / 2, paint); cv.restore()
            text.textAlign = Paint.Align.LEFT; text.color = green
            cv.drawText("$percent % verd", left, top + h + 14 * dp, text)
            text.textAlign = Paint.Align.RIGHT; text.color = red
            cv.drawText("${100 - percent} % fora", right, top + h + 14 * dp, text)
        }
        // Tendència: escala de −(2×tolerància) a +(2×tolerància), centre = objectiu
        val y = 43 * dp
        val range = maxOf(2 * tolerance, 4.0)
        val cx = (left + right) / 2; val half = (right - left) / 2 - 60 * dp
        paint.color = line; paint.strokeWidth = 2 * dp
        cv.drawLine(cx - half, y, cx + half, y, paint)
        paint.color = green.withAlpha(0x40)
        cv.drawRect(cx - half * (tolerance / range).toFloat(), y - 5 * dp, cx + half * (tolerance / range).toFloat(), y + 5 * dp, paint)
        paint.color = muted; cv.drawLine(cx, y - 7 * dp, cx, y + 7 * dp, paint)
        text.color = muted
        text.textAlign = Paint.Align.RIGHT; cv.drawText("baix", cx - half - 8 * dp, y + 4 * dp, text)
        text.textAlign = Paint.Align.LEFT; cv.drawText("alt", cx + half + 8 * dp, y + 4 * dp, text)
        if (percent >= 0) {
            val mx = cx + half * (mean.coerceIn(-range, range) / range).toFloat()
            paint.color = PitchColors.color(mean, tolerance)
            val fill = paint.color
            paint.color = ink; cv.drawCircle(mx, y, 8 * dp, paint)      // vora, perquè es vegi en clar i en fosc
            paint.color = fill; cv.drawCircle(mx, y, 6.5f * dp, paint)
            text.color = ink; text.textAlign = Paint.Align.CENTER
            val label = (if (mean >= 0.25) "+" else if (mean <= -0.25) "−" else "") + Scales.fmt(Math.round(abs(mean) * 2) / 2.0)
            cv.drawText("tendència $label", cx, y - 10 * dp, text)
        }
    }

    private fun Int.withAlpha(a: Int) = (this and 0x00FFFFFF) or (a shl 24)
}
