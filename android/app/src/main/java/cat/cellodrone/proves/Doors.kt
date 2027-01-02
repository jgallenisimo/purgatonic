package cat.cellodrone.proves

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** Les targetes grosses de la pàgina inicial i de la dels reptes: nom, una línia i un dibuix. */
object Doors {
    enum class Look { CARD, DARK, ACCENT }

    fun door(a: Activity, title: String, about: String, art: DoorArt.Kind, look: Look = Look.CARD, arrow: Boolean = false, onClick: () -> Unit): View {
        val d = a.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val (fill, line, ink) = when (look) {
            Look.CARD -> Triple(R.color.celmat_card, R.color.celmat_line, R.color.celmat_ink)
            Look.DARK -> Triple(R.color.porta_fosca, R.color.porta_fosca, R.color.porta_fosca_tinta)
            Look.ACCENT -> Triple(R.color.porta_accent, R.color.celmat_accent, R.color.porta_accent_tinta)
        }
        val sub = when (look) { Look.CARD -> R.color.celmat_muted; Look.DARK -> R.color.porta_fosca_gris; Look.ACCENT -> R.color.porta_accent_tinta }
        fun shape(color: Int) = GradientDrawable().apply { cornerRadius = 22 * d; setColor(color) }
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(a.getColor(fill)).apply { setStroke(px(1), a.getColor(line)) }
            foreground = RippleDrawable(ColorStateList.valueOf(0x30808080), null, shape(-1))
            setPadding(px(20), px(12), px(20), px(11))
            isClickable = true; isFocusable = true
            contentDescription = "$title. $about"
            setOnClickListener { onClick() }
        }
        val words = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        words.addView(TextView(a).apply { text = title; textSize = 26f; tag = Celmat.KEEP; typeface = Celmat.font(a, 600); setTextColor(a.getColor(ink)); includeFontPadding = false })
        words.addView(OneLine(a, 16f).apply { text = about; tag = Celmat.KEEP; typeface = Celmat.font(a); setTextColor(a.getColor(sub)) },
            LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(3) })
        val head = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(words, LinearLayout.LayoutParams(0, -2, 1f))
        if (arrow) head.addView(ImageView(a).apply { setImageResource(R.drawable.ic_endavant) }, LinearLayout.LayoutParams(px(24), px(24)))
        box.addView(head, LinearLayout.LayoutParams(-1, -2))
        box.addView(DoorArt(a, art, look), LinearLayout.LayoutParams(-1, 0, 1f).apply { topMargin = px(8) })
        return box
    }

    /** Una línia que s'encongeix si no hi cap (lletra gran, mòbil estret), en lloc de partir-se. */
    @android.annotation.SuppressLint("ViewConstructor", "AppCompatCustomView")
    class OneLine(a: Activity, size: Float) : TextView(a) {
        private val full: Float
        init { textSize = size; maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END; full = textSize }
        override fun onMeasure(w: Int, h: Int) {
            val room = MeasureSpec.getSize(w) - paddingLeft - paddingRight - 2f
            val limited = MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED && room > 0
            if (limited) setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, fittingSize(paint, text, full, room, SMALLEST))
            super.onMeasure(w, h)
            // El mòbil té l'última paraula: si encara la talla, es fa una mica més petita fins que surt sencera.
            while (limited && isCut() && textSize > full * SMALLEST) {
                setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, textSize - 1f)
                super.onMeasure(w, h)
            }
        }
        fun isCut() = layout?.let { it.lineCount > 1 || it.getEllipsisCount(0) > 0 } == true
        private companion object { const val SMALLEST = 0.65f }
    }

    /** Les targetes, una sota l'altra, repartint-se l'alçada; si no hi caben (lletra molt gran), es pot lliscar. */
    fun page(a: Activity, doors: List<View>, first: View? = null, last: View? = null): View {
        val d = a.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val column = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(16)) }
        first?.let { column.addView(it, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(12) }) }
        doors.forEachIndexed { i, v -> column.addView(v, LinearLayout.LayoutParams(-1, -2, 1f).apply { if (i > 0) topMargin = px(12) }) }
        // Amb un botó a sota, els dibuixos poden ser més baixos: així tot cap a la pantalla sense lliscar.
        if (last != null) doors.forEach { v -> (v as? LinearLayout)?.let { box -> (0 until box.childCount).map(box::getChildAt).filterIsInstance<DoorArt>().forEach { it.minimumHeight = px(48) } } }
        last?.let { column.addView(it, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(12) }) }
        return ScrollView(a).apply { isFillViewport = true; addView(column) }
    }
}

/** Dibuix d'una targeta: el dial, les ones d'un acord, una nota llarga, una escala o un arpegi (amb els colors dels reptes). */
@android.annotation.SuppressLint("ViewConstructor")
class DoorArt(c: Context, private val kind: Kind, private val look: Doors.Look) : View(c) {
    enum class Kind { DIAL, WAVES, NOTE, SCALE, ARPEGGIO }

    private val dp = resources.displayMetrics.density
    private val night = c.getColor(R.color.celmat_window) == 0xFF000000.toInt()
    private val ink = c.getColor(when (look) { Doors.Look.CARD -> R.color.celmat_ink; Doors.Look.DARK -> R.color.porta_fosca_tinta; Doors.Look.ACCENT -> R.color.porta_accent_tinta })
    private val accent = Celmat.accent(c)
    private val soft = c.getColor(R.color.porta_marques)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    init { minimumHeight = (76 * dp).toInt(); importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onMeasure(w: Int, h: Int) {
        val size = MeasureSpec.getSize(h)
        setMeasuredDimension(getDefaultSize(suggestedMinimumWidth, w), when (MeasureSpec.getMode(h)) {
            MeasureSpec.EXACTLY -> size
            MeasureSpec.AT_MOST -> minOf(size, suggestedMinimumHeight)
            else -> suggestedMinimumHeight
        })
    }

    override fun onDraw(c: Canvas) {
        val h = minOf(height.toFloat(), 118 * dp)
        c.translate(0f, height - h)                    // arran de baix
        when (kind) {
            Kind.DIAL -> dial(c, width.toFloat(), h)
            Kind.WAVES -> waves(c, width.toFloat(), h)
            Kind.NOTE -> long(c, width.toFloat(), h)
            Kind.SCALE -> dots(c, width.toFloat(), h, listOf(0, 1, 2, 3, 4, 5, 6, 7, 6, 5, 4, 3, 2, 1, 0), mapOf(2 to SHARP, 5 to VERY_SHARP, 9 to FLAT, 12 to FLAT), 8.5f)
            Kind.ARPEGGIO -> dots(c, width.toFloat(), h, listOf(0, 4, 7, 12, 7, 4, 0), mapOf(2 to SHARP, 4 to FLAT), 10.5f)
        }
    }

    private fun line(c: Canvas, x1: Float, y1: Float, x2: Float, y2: Float, color: Int, w: Float) {
        p.style = Paint.Style.STROKE; p.color = color; p.strokeWidth = w * dp; c.drawLine(x1, y1, x2, y2, p)
    }

    private fun dial(c: Canvas, w: Float, h: Float) {
        val base = h - 7 * dp; val step = (w - 14 * dp) / 60; val tall = base - 14 * dp
        p.style = Paint.Style.FILL; p.color = PitchColors.GREEN; p.alpha = 56
        c.drawRect(w / 2 - 3 * step, base - tall - 6 * dp, w / 2 + 3 * step, base, p)
        p.alpha = 255
        for (k in -30..30) {
            val x = w / 2 + k * step
            val len = tall * when { k == 0 -> 1f; k % 10 == 0 -> 0.76f; k % 5 == 0 -> 0.5f; else -> 0.28f }
            line(c, x, base - len, x, base, if (k % 10 == 0) ink else soft, if (k % 10 == 0) 2.4f else 1.3f)
        }
        line(c, w / 2 + step / 2, 4 * dp, w / 2 + step / 2, h - 3 * dp, accent, 5.5f)
    }

    private fun waves(c: Canvas, w: Float, h: Float) {
        p.style = Paint.Style.STROKE
        fun wave(cycles: Int, color: Int, width: Float, size: Float) {
            val path = Path()
            for (i in 0..160) {
                val t = i / 160.0
                val y = h / 2 - (h / 2 - 5 * dp) * size * sin(2 * PI * cycles * t) * sin(PI * t).coerceAtLeast(0.0).pow(0.55)
                val x = 3 * dp + (w - 6 * dp) * t.toFloat()
                if (i == 0) path.moveTo(x, y.toFloat()) else path.lineTo(x, y.toFloat())
            }
            p.color = color; p.strokeWidth = width * dp; c.drawPath(path, p)
        }
        wave(4, 0xFF6E6862.toInt(), 3f, 0.62f); wave(6, ink, 3f, 0.8f); wave(3, accent, 5f, 1f)
    }

    private fun long(c: Canvas, w: Float, h: Float) {
        line(c, 16 * dp, h / 2, w - 7 * dp, h / 2, PitchColors.GREEN, 11f)
        p.style = Paint.Style.FILL; c.drawCircle(17 * dp, h / 2, 15 * dp, p)
    }

    private fun dots(c: Canvas, w: Float, h: Float, heights: List<Int>, off: Map<Int, Int>, radius: Float) {
        val r = radius * dp; val top = heights.max()
        fun x(i: Int) = r + 2 * dp + i * (w - 2 * r - 4 * dp) / (heights.size - 1)
        fun y(i: Int) = h - r - 3 * dp - heights[i] * (h - 2 * r - 6 * dp) / top
        val plain = look == Doors.Look.ACCENT && !night      // sobre el taronja viu, els altres colors no es llegirien
        for (i in 1 until heights.size) line(c, x(i - 1), y(i - 1), x(i), y(i), if (plain) ink else soft, 2f)
        p.style = Paint.Style.FILL
        heights.indices.forEach { i -> p.color = if (plain) ink else color(off[i]); c.drawCircle(x(i), y(i), r, p) }
    }

    private fun color(kind: Int?) = when (kind) {
        SHARP -> PitchColors.YELLOW
        VERY_SHARP -> PitchColors.ORANGE
        FLAT -> if (night) PitchColors.LIGHT_BLUE else PitchColors.NAVY
        else -> PitchColors.GREEN
    }

    private companion object { const val SHARP = 1; const val VERY_SHARP = 2; const val FLAT = 3 }
}
