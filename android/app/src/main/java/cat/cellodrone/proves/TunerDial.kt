package cat.cellodrone.proves

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Dial recte de l'afinador, com el d'una ràdio: escala fixa de −RANGE a +RANGE cents i una agulla que s'hi mou.
 * L'agulla segueix la lectura amb un moviment suau (constant de temps TAU), redibuixant a cada fotograma.
 * Opcionalment, un objectiu (per exemple la tercera d'un acord NATURAL, −14) es marca damunt l'escala.
 */
class TunerDial(c: Context) : View(c) {
    private val dp = resources.displayMetrics.density
    private val ink = Celmat.ink(c)
    private val muted = Celmat.muted(c)
    private val accent = Celmat.accent(c)
    private val line = c.getColor(R.color.celmat_line)
    private val good = 0xFF2E9E5B.toInt()

    private val tick = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Celmat.font(c, 500) }
    private val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER; typeface = Celmat.font(c, 600) }
    private val needle = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val path = Path()

    /** Nota llegida (nom i octava), o null si no se sent cap nota clara. */
    private var note: String? = null
    private var target: Double? = null   // cents de l'objectiu
    private var targetName: String? = null
    private var reading: Double? = null  // cents llegits (ja suavitzats a l'entrada)
    private var shown = 0.0               // posició de l'agulla
    private var alive = 0f                // 1 = nota clara, cap a 0 quan calla
    private var last = 0L

    fun setReading(noteName: String?, cents: Double?) {
        note = noteName ?: note
        reading = cents
        if (cents != null && alive < 0.05f) shown = cents   // la primera lectura no fa viatjar l'agulla
        postInvalidateOnAnimation()
    }

    fun setTarget(cents: Double?, name: String?) { target = cents; targetName = name; invalidate() }

    override fun onMeasure(w: Int, h: Int) {
        setMeasuredDimension(MeasureSpec.getSize(w), (196 * dp).toInt())
    }

    override fun onDraw(cv: Canvas) {
        val now = System.nanoTime()
        val dt = if (last == 0L) 0.016 else ((now - last) / 1e9).coerceIn(0.0, 0.1)
        last = now
        val r = reading
        if (r != null) {
            shown += (r - shown) * (1 - exp(-dt / TAU))
            alive = (alive + dt.toFloat() * 8).coerceAtMost(1f)
        } else alive = (alive - dt.toFloat() * 2).coerceAtLeast(0f)

        val w = width.toFloat()
        val pad = 22 * dp
        val left = pad; val right = w - pad
        fun x(cents: Double) = (left + (right - left) * ((cents.coerceIn(-RANGE, RANGE) + RANGE) / (2 * RANGE))).toFloat()

        // Nota i cents, a dalt. El número és la lectura (en passos de 0,5), no la posició de l'agulla en moviment.
        val cents = shown
        val value = r ?: shown
        val inTune = r != null && target?.let { abs(value - it) <= 0.5 } ?: (abs(value) <= 0.5)
        big.textSize = 40 * dp
        big.color = if (alive > 0.5f) ink else muted
        cv.drawText(note ?: "—", w / 2, 46 * dp, big)
        big.textSize = 26 * dp
        big.color = when { alive < 0.5f -> muted; inTune -> good; else -> accent }
        val num = if (alive > 0.02f) (if (value >= 0.25) "+" else if (value <= -0.25) "−" else "") +
            "%.1f".format(abs(value)).replace('.', ',') + " cents" else "Toca una nota"
        cv.drawText(num, w / 2, 82 * dp, big)

        // Escala
        val base = 150 * dp
        for (k in -RANGE.toInt()..RANGE.toInt()) {
            val xx = x(k.toDouble())
            val (len, width, col) = when {
                k == 0 -> Triple(30 * dp, 2.4f * dp, ink)
                k % 10 == 0 -> Triple(22 * dp, 1.6f * dp, ink)
                k % 5 == 0 -> Triple(15 * dp, 1.2f * dp, muted)
                else -> Triple(8 * dp, 1f * dp, line)
            }
            tick.color = col; tick.strokeWidth = width
            cv.drawLine(xx, base - len, xx, base, tick)
            if (k % 10 == 0) {
                label.textSize = 12 * dp; label.color = muted
                cv.drawText(if (k > 0) "+$k" else if (k < 0) "−${-k}" else "0", xx, base + 18 * dp, label)
            }
        }
        tick.color = line; tick.strokeWidth = 1 * dp
        cv.drawLine(left, base, right, base, tick)

        // Objectiu
        target?.let { t ->
            val tx = x(t)
            tick.color = good; tick.strokeWidth = 2 * dp
            cv.drawLine(tx, base - 40 * dp, tx, base + 4 * dp, tick)
            path.reset(); path.moveTo(tx - 7 * dp, base - 50 * dp); path.lineTo(tx + 7 * dp, base - 50 * dp); path.lineTo(tx, base - 40 * dp); path.close()
            tick.style = Paint.Style.FILL; cv.drawPath(path, tick); tick.style = Paint.Style.STROKE
            label.textSize = 12 * dp; label.color = good
            val tl = (targetName?.let { "$it " } ?: "") + (if (t > 0) "+" else if (t < 0) "−" else "") + abs(t).roundToInt()
            cv.drawText(tl, tx.coerceIn(left + 30 * dp, right - 30 * dp), base - 55 * dp, label)
        }

        // Agulla
        val nx = x(cents)
        needle.color = if (alive > 0.02f) accent else muted
        needle.alpha = (80 + 175 * alive).toInt()
        needle.strokeWidth = 4 * dp
        cv.drawLine(nx, base - 46 * dp, nx, base + 6 * dp, needle)
        if (abs(cents) > RANGE && alive > 0.02f) {   // fora de l'escala: fletxa a la vora
            label.textSize = 16 * dp; label.color = accent
            cv.drawText(if (cents > 0) "▶" else "◀", nx, base - 50 * dp, label)
        }

        if (r != null || alive > 0f) postInvalidateOnAnimation() else last = 0L
    }

    companion object {
        const val RANGE = 35.0
        private const val TAU = 0.07   // segons
    }
}
