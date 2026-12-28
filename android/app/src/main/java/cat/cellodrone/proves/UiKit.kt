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
/** tuner = és la pantalla de l'afinador: la icona del mig surt en taronja i cap pestanya queda marcada. */
fun Activity.setScreen(body: View, up: Boolean = false, mode: Int? = null, tuner: Boolean = false) {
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
    if (mode != null) {
        // Icona llarga al mig de la barra: entra a l'afinador (o en surt, si ja hi ets).
        val d = resources.displayMetrics.density
        bar.addView(android.widget.ImageButton(this).apply {
            setImageResource(R.drawable.ic_afinador)
            imageTintList = android.content.res.ColorStateList.valueOf(if (tuner) Celmat.accent(this@setScreen) else Celmat.ink(this@setScreen))
            val ripple = android.util.TypedValue()
            theme.resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple, true)
            setBackgroundResource(ripple.resourceId)
            setPadding((8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt(), (8 * d).toInt())
            contentDescription = if (tuner) "Surt de l'afinador" else "Afinador"
            setOnClickListener { if (tuner) finish() else Modes.openTuner(this@setScreen, mode) }
        }, android.widget.Toolbar.LayoutParams(-2, -2, android.view.Gravity.CENTER))
        root.addView(Modes.tabs(this, mode, tuner), android.widget.LinearLayout.LayoutParams(-1, -2))
    }
    body.setBackgroundColor(getColor(R.color.celmat_window))
    root.addView(body, android.widget.LinearLayout.LayoutParams(-1, 0, 1f))
    applySystemBarPadding(root)
    setContentView(root)
    if (mode != null) title = applicationInfo.loadLabel(packageManager)   // «Purgatònic» a les tres pestanyes
    setActionBar(bar)
    if (up) actionBar?.setDisplayHomeAsUpEnabled(true)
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
    "buit" -> "quinta buida"
    else -> "${t.spoken} · ${t.code}"
}

fun tuningName(natural: Boolean) = if (natural) "Natural" else "Temperada"

/**
 * Botó que ensenya el valor triat («Temperada ▾») i, en tocar-lo, desplega les opcions amb la triada marcada.
 * menuLabel: el text de cada opció al desplegable, si ha de dir més que el botó. what: què tria, per als lectors de pantalla.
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
            android.widget.PopupMenu(context, this).apply {
                items.forEachIndexed { i, v -> menu.add(1, i, i, menuLabel(v)).isChecked = v == current() }
                menu.setGroupCheckable(1, true, true)
                setOnMenuItemClickListener { pick(items[it.itemId]); refresh(); true }
            }.show()
        }
        refresh()
    }

    fun refresh() {
        text = "${label(current())} ▾"
        contentDescription = "$what: ${menuLabel(current())}"
    }
}
