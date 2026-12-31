package cat.cellodrone.proves

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner

/**
 * Pantalla amb la barra de títol pròpia (Toolbar) a dalt de tot. Abans era la barra del sistema i, a
 * Android 15+ (vora a vora), el marge que calia deixar-li s'havia d'endevinar: o sobrava una franja o
 * tapava el primer requadre. Ara la barra forma part de la pantalla i només cal apartar-se de la barra
 * d'estat i de la de navegació, que el sistema diu exactament.
 */
/**
 * section: la part de l'app on s'és; hi posa la barra fixa de baix i la fletxa per tornar. mode: les pestanyes dels Drons.
 * inner: el nom d'una pantalla de dins de la part (un repte). home: la pàgina inicial, amb el remolí.
 */
fun Activity.setScreen(body: View, up: Boolean = false, mode: Int? = null, section: Section? = if (mode != null) Section.DRONES else null,
                       inner: String? = null, home: Boolean = false) {
    val bar = android.widget.Toolbar(this).apply {
        setBackgroundColor(getColor(R.color.celmat_card))
        setTitleTextColor(Celmat.ink(this@setScreen))
        setSubtitleTextColor(Celmat.muted(this@setScreen))
    }
    val root = android.widget.LinearLayout(this).apply {
        orientation = android.widget.LinearLayout.VERTICAL
        setBackgroundColor(getColor(R.color.celmat_card))   // darrere la barra d'estat, del color de la barra
    }
    root.addView(bar, android.widget.LinearLayout.LayoutParams(-1, -2))
    if (mode != null) root.addView(Modes.tabs(this, mode), android.widget.LinearLayout.LayoutParams(-1, -2))
    body.setBackgroundColor(getColor(R.color.celmat_window))
    root.addView(body, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
    if (section != null) root.addView(Section.bar(this, section, inner != null), android.widget.LinearLayout.LayoutParams(-1, -2))
    applySystemBarPadding(root)
    setContentView(root)
    if (home) title = applicationInfo.loadLabel(packageManager)
    if (section != null) title = inner ?: section.title
    setActionBar(bar)
    if (home) bar.logo = android.graphics.drawable.InsetDrawable(getDrawable(R.drawable.ic_remoli), 0, 0, (10 * resources.displayMetrics.density).toInt(), 0)
    if (inner != null) actionBar?.subtitle = section?.title
    if (up || section != null) actionBar?.setDisplayHomeAsUpEnabled(true)
    bar.overflowIcon?.setTint(Celmat.ink(this))
    bar.navigationIcon?.setTint(Celmat.ink(this))
}

/** Aparta la vista de les barres del sistema (només cal a Android 15+, que dibuixa de vora a vora). */
fun applySystemBarPadding(view: View) {
    view.setOnApplyWindowInsetsListener { v, insets ->
        if (android.os.Build.VERSION.SDK_INT >= 30) {
            val i = insets.getInsets(android.view.WindowInsets.Type.systemBars() or android.view.WindowInsets.Type.displayCutout())
            v.setPadding(i.left, if (android.os.Build.VERSION.SDK_INT >= 35) i.top else 0, i.right, i.bottom)
        } else {
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft, 0, insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        insets
    }
}

/**
 * La lletra més gran, fins a full, amb què el text hi cap en una línia. Es torna a mesurar a cada mida, i no per proporció:
 * hi ha mòbils que arrodoneixen l'amplada de cada lletra, i el text encongit hi surt més ample del que tocaria
 * (al mòbil de Jordi es tallava l'última paraula).
 */
fun fittingSize(paint: android.text.TextPaint, text: CharSequence, full: Float, room: Float, smallest: Float): Float {
    val p = android.text.TextPaint(paint)
    var size = full
    while (true) {
        p.textSize = size
        if (size <= full * smallest || android.text.Layout.getDesiredWidth(text, p) <= room) return size
        size = maxOf(size - 0.5f, full * smallest)
    }
}

/** Desplegable amb una llista d'opcions. what: el títol de la llista quan s'obre. onPick també es crida amb la selecció inicial. tight: sense marges als costats, si hi ha poc lloc. */
fun <T> choiceSpinner(ctx: Context, what: String, items: List<T>, show: (T) -> String, initial: Int, tight: Boolean = false, onPick: (T) -> Unit) =
    // La llista la fa ChoiceList; el mode de diàleg evita que n'obri una de pròpia en arrossegar el dit.
    object : Spinner(ctx, MODE_DIALOG) {
        override fun performClick(): Boolean {
            ChoiceList.show(this, what, items.map(show), selectedItemPosition) { setSelection(it) }
            return true
        }
    }.apply {
        val list = object : ArrayAdapter<String>(ctx, android.R.layout.simple_spinner_dropdown_item, items.map(show)) {
            override fun getView(pos: Int, cv: View?, parent: ViewGroup) = super.getView(pos, cv, parent).also(::font).also {
                if (tight) it.setPadding((4 * ctx.resources.displayMetrics.density).toInt(), it.paddingTop, 0, it.paddingBottom)
                (it as? android.widget.TextView)?.ellipsize = android.text.TextUtils.TruncateAt.END   // si mai no hi cap, que no quedi en blanc
                if (tight) fit(it, parent)
            }
            private var size = 0f
            /** Encongeix la lletra del valor triat fins que hi càpiga sencer. */
            fun fit(v: View?, box: View) {
                val t = v as? android.widget.TextView ?: return
                if (size == 0f) size = t.textSize
                t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, size)
                val room = box.width - box.paddingLeft - box.paddingRight - t.paddingLeft - t.paddingRight - 2f
                if (box.width > 0) t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, fittingSize(t.paint, t.text, size, room, 0.5f))
            }
            private fun font(v: View) { (v as? android.widget.TextView)?.typeface = Celmat.font(ctx) }
        }
        adapter = list
        setSelection(initial.coerceIn(0, maxOf(0, items.size - 1)))
        // L'amplada no se sap fins que la pantalla es dibuixa.
        if (tight) addOnLayoutChangeListener { s, l, _, r, _, ol, _, or, _ -> if (r - l != or - ol) s.post { list.fit(selectedView, s) } }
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
    "buit" -> "quinta buida"
    else -> "${t.spoken} · ${t.code}"
}

/** Jordi (31-12-2026): en pantalla, «Justa» (abans «Natural»). Al codi, als fitxers desats i a les marques es continua dient natural. */
fun tuningName(natural: Boolean) = if (natural) "Justa" else "Temperada"

/**
 * Botó que ensenya el valor triat («Temperada ▾») i, en tocar-lo, desplega les opcions amb la triada marcada.
 * menuLabel: el text de cada opció al desplegable, si ha de dir més que el botó. what: què tria, al títol del desplegable.
 */
@android.annotation.SuppressLint("ViewConstructor")
class OptionButton<T>(
    a: Activity, private val what: String, private val items: List<T>, private val label: (T) -> String,
    private val current: () -> T, private val menuLabel: (T) -> String = label, private val pick: (T) -> Unit,
) : android.widget.Button(a) {
    init {
        // Amb la lletra del sistema gran, el text s'encongeix per cabre en una línia (no es parteix «Temperada»).
        maxLines = 1
        setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        setOnClickListener {
            ChoiceList.show(this, what, items.map(menuLabel), items.indexOf(current())) { pick(items[it]); refresh() }
        }
        refresh()
    }

    fun refresh() {
        text = "${label(current())} ▾"
        contentDescription = "$what: ${menuLabel(current())}"
    }
}
