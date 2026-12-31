package cat.cellodrone.proves

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * La targeta del que sona, igual als tres modes dels Drons. Tocar-la engega o atura el so, com la del dial als reptes
 * (Jordi, 31-12-2026: en lloc dels botons «Toca», «Tocar» i «Atura»). Sempre és a dalt, fora de la part que llisca.
 * Aturada: blanca amb el marc taronja. Sonant: taronja suau, com la fila que sona a Programat.
 */
@android.annotation.SuppressLint("ViewConstructor")
class SoundCard(private val a: Activity, onTap: () -> Unit) : LinearLayout(a) {
    private fun px(v: Float) = (v * resources.displayMetrics.density).toInt()
    /** Una línia de la targeta: s'encongeix si no hi cap. La que no diu res no ocupa lloc. */
    private fun line(size: Float, muted: Boolean, bold: Boolean) = Doors.OneLine(a, size).apply {
        gravity = Gravity.CENTER; tag = if (muted) Celmat.MUTED else null
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setPadding(px(14f), 0, px(14f), 0)
    }
    private val name = line(44f, muted = false, bold = true).apply { includeFontPadding = false }
    private val notes = line(18f, muted = false, bold = false)
    private val extra = line(14f, muted = true, bold = false)
    private val hint = line(15f, muted = false, bold = true)

    init {
        orientation = VERTICAL
        setPadding(0, px(8f), 0, px(8f))
        listOf(name, notes, extra, hint).forEach { addView(it, LayoutParams(-1, -2)) }
        (hint.layoutParams as LayoutParams).topMargin = px(2f)
        isClickable = true
        foreground = a.getDrawable(android.R.drawable.list_selector_background)
        setOnClickListener { onTap() }
        isFocusable = false              // el pedal fa de teclat: que no s'hi quedi el focus
        paint(false)
    }

    /** Un control dins la targeta (el volum): tocar-ne la vora no engega ni atura res. */
    fun addControl(v: View) {
        val zone = LinearLayout(a).apply { orientation = VERTICAL; setPadding(px(14f), px(2f), px(8f), 0); isClickable = true; isFocusable = false }
        zone.addView(v, LayoutParams(-1, -2))
        addView(zone, LayoutParams(-1, -2))
    }

    private fun paint(sounding: Boolean) {
        val pads = intArrayOf(paddingLeft, paddingTop, paddingRight, paddingBottom)
        background = GradientDrawable().apply {
            cornerRadius = px(14f).toFloat()
            setColor(if (sounding) Celmat.accentSoft(a) else a.getColor(R.color.celmat_card))
            setStroke(px(2f), Celmat.accent(a))
        }
        setPadding(pads[0], pads[1], pads[2], pads[3])
    }

    private fun TextView.show(t: String) { if (text.toString() != t) text = t; visibility = if (t.isEmpty()) View.GONE else View.VISIBLE }

    private var shown: List<Any>? = null

    /** ready = false: encara no hi ha res per tocar. */
    fun show(name: String, notes: String = "", extra: String = "", sounding: Boolean, ready: Boolean = true) {
        val now = listOf(name, notes, extra, sounding, ready)
        if (now == shown) return          // a Programat es crida moltes vegades per segon
        shown = now
        val what = if (sounding) "Toca aquí per aturar" else "Toca aquí per començar"
        this.name.show(name); this.notes.show(notes); this.extra.show(extra)
        hint.show(if (ready) what else "")
        isEnabled = ready
        paint(sounding)
        contentDescription = listOf(name, notes, extra, if (sounding) "Sona" else "Aturat", if (ready) what else "").filter { it.isNotBlank() }.joinToString(". ")
    }
}
