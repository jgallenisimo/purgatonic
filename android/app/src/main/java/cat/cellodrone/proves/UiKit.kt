package cat.cellodrone.proves

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner

/**
 * Android 15+ dibuixa l'app de vora a vora. El marge de dalt es mesura sobre la pantalla real:
 * el que calgui perquè el contingut comenci just sota la barra de títol (o la barra d'estat), ni més
 * ni menys. Abans s'hi sumava l'alçada de la barra a ull i, en alguns mòbils, quedava una franja buida
 * sota l'encapçalament on el contingut desapareixia en fer scroll.
 */
fun applySystemBarPadding(view: View) {
    var insetTop = 0
    fun fixTop() {
        val activity = view.context as? android.app.Activity
        val bar = activity?.window?.decorView?.findViewById<View>(
            view.resources.getIdentifier("action_bar_container", "id", "android"))
        val mine = IntArray(2).also { view.getLocationInWindow(it) }[1]
        val limit = if (bar != null && bar.isShown && bar.height > 0)
            IntArray(2).also { bar.getLocationInWindow(it) }[1] + bar.height
        else insetTop
        val top = maxOf(0, limit - mine)
        if (top != view.paddingTop) view.setPadding(view.paddingLeft, top, view.paddingRight, view.paddingBottom)
    }
    view.setOnApplyWindowInsetsListener { v, insets ->
        val (l, t, r, b) = if (android.os.Build.VERSION.SDK_INT >= 30) {
            val i = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
            listOf(i.left, i.top, i.right, i.bottom)
        } else {
            @Suppress("DEPRECATION")
            listOf(insets.systemWindowInsetLeft, insets.systemWindowInsetTop, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        insetTop = t
        v.setPadding(l, v.paddingTop, r, b)
        v.post { fixTop() }
        insets
    }
    // La posició real només se sap després de dibuixar; es torna a comprovar si canvia la disposició.
    view.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fixTop() }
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
