package cat.cellodrone.proves

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.TextView

/**
 * Aspecte Celmat: colors (res/values i res/values-night, segueixen el mode clar/fosc del mòbil),
 * lletra Jost i botons arrodonits. Les pantalles construeixen la vista i després en criden style().
 */
object Celmat {
    const val PRIMARY = "primary"     // etiqueta d'un botó principal (taronja)
    const val MUTED = "muted"         // etiqueta d'un text secundari (gris)
    const val KEEP = "keep"           // text que ja porta la seva lletra i el seu color: style() no el toca

    fun accent(c: Context) = c.getColor(R.color.celmat_accent)
    fun accentSoft(c: Context) = c.getColor(R.color.celmat_accent_soft)
    fun ink(c: Context) = c.getColor(R.color.celmat_ink)
    fun muted(c: Context) = c.getColor(R.color.celmat_muted)
    fun panel(c: Context) = c.getColor(R.color.celmat_panel)

    private var base: Typeface? = null
    fun font(c: Context, weight: Int = 400): Typeface {
        val b = base ?: c.resources.getFont(R.font.jost).also { base = it }
        return Typeface.create(b, weight, false)
    }

    private fun dp(c: Context, v: Float) = (v * c.resources.displayMetrics.density).toInt()

    private fun shape(c: Context, fill: Int, stroke: Int?, radius: Float) = GradientDrawable().apply {
        cornerRadius = dp(c, radius).toFloat()
        setColor(fill)
        if (stroke != null) setStroke(dp(c, 1f), stroke)
    }

    /** Fons de targeta: blanc (o gris molt fosc) amb vora fina i cantonades de 14 dp. */
    fun card(v: View) {
        val c = v.context
        v.background = shape(c, c.getColor(R.color.celmat_card), c.getColor(R.color.celmat_line), 14f)
        val p = dp(c, 14f)
        v.setPadding(p, p / 2, p, p)
    }

    /** Fila d'un acord a Programat: targeta blanca; la que sona, de color taronja suau amb la vora taronja. */
    fun stepRow(v: View, sounding: Boolean) {
        val c = v.context
        v.background = if (sounding) shape(c, accentSoft(c), accent(c), 12f)
            else shape(c, c.getColor(R.color.celmat_card), c.getColor(R.color.celmat_line), 12f)
    }

    /** Franja fixa de baix: color de panell amb una línia a dalt. */
    fun bottomPanel(v: View) {
        val c = v.context
        v.background = android.graphics.drawable.LayerDrawable(arrayOf(
            android.graphics.drawable.ColorDrawable(c.getColor(R.color.celmat_line)),
            android.graphics.drawable.ColorDrawable(panel(c)),
        )).apply { setLayerInset(1, 0, dp(c, 1f), 0, 0) }
    }

    /** soft: triat però encara no sona (Manual): fons taronja suau amb la vora taronja. */
    fun button(b: Button, primary: Boolean, soft: Boolean = false) {
        val c = b.context
        val fill = if (soft) accentSoft(c) else if (primary) accent(c) else c.getColor(R.color.celmat_card)
        val stroke = if (soft) accent(c) else if (primary) null else c.getColor(R.color.celmat_line)
        val ripple = ColorStateList.valueOf((muted(c) and 0x00FFFFFF) or 0x40000000)
        b.background = RippleDrawable(ripple, shape(c, fill, stroke, 12f), null)
        b.stateListAnimator = null
        b.isAllCaps = false
        b.typeface = font(c, if (primary) 600 else 500)
        b.setTextColor(ColorStateList(
            arrayOf(intArrayOf(-android.R.attr.state_enabled), intArrayOf()),
            intArrayOf(muted(c), if (primary && !soft) c.getColor(R.color.celmat_on_accent) else ink(c))))
        b.minHeight = dp(c, 48f)
        // Sense amplada mínima i amb poc marge als costats: «Comparteix» o «3 temps» no es parteixen en línies.
        b.minWidth = 0; b.minimumWidth = 0
        b.setPadding(dp(c, 6f), b.paddingTop, dp(c, 6f), b.paddingBottom)
    }

    /** Aplica lletra, colors i botons a tota la jerarquia. */
    fun style(v: View) {
        val c = v.context
        if (v.tag == KEEP) return
        when (v) {
            is Button -> if (v !is CheckBox) button(v, v.tag == PRIMARY) else {
                v.typeface = font(c); v.setTextColor(ink(c))
            }
            is EditText -> { v.typeface = font(c); v.setTextColor(ink(c)); v.setHintTextColor(muted(c)) }
            is TextView -> {
                val bold = v.typeface?.isBold == true
                v.typeface = font(c, if (bold) 600 else 400)
                v.setTextColor(if (v.tag == MUTED) muted(c) else ink(c))
            }
            is ViewGroup -> for (i in 0 until v.childCount) style(v.getChildAt(i))
        }
    }
}
