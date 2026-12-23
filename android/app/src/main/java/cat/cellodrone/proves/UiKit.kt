package cat.cellodrone.proves

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner

/**
 * Android 15+ dibuixa l'app de vora a vora: el contingut comença sota la barra d'estat i la barra
 * de títol (que el taparien) i acaba sobre la barra de navegació.
 */
fun applySystemBarPadding(view: View) {
    val tv = android.util.TypedValue()
    val barAttr = if (view.context.theme.resolveAttribute(android.R.attr.actionBarSize, tv, true))
        android.util.TypedValue.complexToDimensionPixelSize(tv.data, view.resources.displayMetrics) else 0
    view.setOnApplyWindowInsetsListener { v, insets ->
        val (l, t, r, b) = if (android.os.Build.VERSION.SDK_INT >= 30) {
            val i = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
            listOf(i.left, i.top, i.right, i.bottom)
        } else {
            @Suppress("DEPRECATION")
            listOf(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        // Vora a vora (Android 15 o més amb targetSdk 35): el contingut comença a dalt de tot, sota la barra
        // de títol. En versions anteriors el sistema ja el col·loca sota la barra.
        val bar = (v.context as? android.app.Activity)?.actionBar?.let { ab -> if (ab.isShowing) maxOf(ab.height, barAttr) else 0 } ?: 0
        val top = if (android.os.Build.VERSION.SDK_INT >= 35) t + bar else 0
        v.setPadding(l, top, r, b)
        insets
    }
}

/** Desplegable amb una llista d'opcions. onPick també es crida amb la selecció inicial. */
fun <T> choiceSpinner(ctx: Context, items: List<T>, show: (T) -> String, initial: Int, onPick: (T) -> Unit) =
    Spinner(ctx).apply {
        adapter = object : ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_dropdown_item, items.map(show)) {
            override fun getView(pos: Int, cv: View?, parent: ViewGroup) = super.getView(pos, cv, parent).also(::font)
            override fun getDropDownView(pos: Int, cv: View?, parent: ViewGroup) = super.getDropDownView(pos, cv, parent).also(::font)
            private fun font(v: View) { (v as? android.widget.TextView)?.typeface = Celmat.font(ctx) }
        }
        setSelection(initial.coerceIn(0, maxOf(0, items.size - 1)))
        onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) = onPick(items[pos])
            override fun onNothingSelected(p: AdapterView<*>?) {}
        }
    }

/** Activa o desactiva tots els controls d'un grup, també els dels subgrups. */
fun setTreeEnabled(group: ViewGroup, enabled: Boolean) {
    for (i in 0 until group.childCount) {
        val c = group.getChildAt(i)
        c.isEnabled = enabled
        if (c is ViewGroup) setTreeEnabled(c, enabled)
    }
}

/** Etiqueta d'un tipus d'acord als desplegables. */
fun chordTypeLabel(t: ChordType) = when (t.code) {
    "nota" -> "nota sola"
    "buit" -> "buit (sense tercera)"
    else -> "${t.spoken} · ${t.code}"
}
