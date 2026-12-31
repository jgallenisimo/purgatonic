package cat.cellodrone.proves

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Els tres modes de l'app (Jordi, 23-12-2026). Responen a la mateixa pregunta: qui decideix quan
 * canvia l'acord. Els noms són només aquí, perquè es puguin canviar d'un sol lloc.
 */
object Modes {
    const val FREE = 0
    const val MANUAL = 1
    const val AUTO = 2

    val NAMES = listOf("Lliure", "Manual", "Programat")
    val DESCRIPTIONS = listOf(
        "El so es manté sonant: una nota, una quinta o un acord.",
        "Prepares una seqüència d'acords i passes al següent quan vols, amb el pedal o tocant la pantalla.",
        "Prepares una seqüència d'acords i l'app avança sola seguint el tempo i el compàs, amb el metrònom.",
    )
    private val SCREENS = listOf(FreeActivity::class.java, SessionsActivity::class.java, ProgramatActivity::class.java)

    /** Pestanyes de dalt, sempre visibles, amb la definició del mode actual a sota. */
    fun tabs(a: Activity, current: Int): View {
        val d = a.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val box = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(a.getColor(R.color.celmat_card))
        }
        val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL }
        NAMES.forEachIndexed { i, name ->
            val on = i == current
            val tab = LinearLayout(a).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                isClickable = true; isFocusable = false
                setOnClickListener { go(a, current, i) }
                contentDescription = name
            }
            tab.addView(TextView(a).apply {
                text = name; textSize = 16f; gravity = Gravity.CENTER
                typeface = Celmat.font(a, if (on) 600 else 500)
                setTextColor(if (on) Celmat.accent(a) else Celmat.muted(a))
                setPadding(0, px(10), 0, px(9))
            }, LinearLayout.LayoutParams(-1, -2))
            tab.addView(View(a).apply {
                setBackgroundColor(if (on) Celmat.accent(a) else a.getColor(R.color.celmat_line))
            }, LinearLayout.LayoutParams(-1, px(if (on) 3 else 1)))
            row.addView(tab, LinearLayout.LayoutParams(0, -2, 1f))
        }
        box.addView(row)
        // La de Lliure és una frase curta: sencera en una línia, i queda més lloc per als botons.
        box.addView((if (current == FREE) Doors.OneLine(a, 13f) else TextView(a).apply { textSize = 13f }).apply {
            text = DESCRIPTIONS[current]; tag = Celmat.MUTED
            typeface = Celmat.font(a); setTextColor(Celmat.muted(a))
            setPadding(px(16), px(8), px(16), px(9))
        })
        return box
    }

    /** Engranatge dels Ajustos a la barra de dalt, igual a totes les pantalles principals. */
    const val MENU_SETTINGS = 11
    fun addSettings(menu: android.view.Menu) {
        menu.add(android.view.Menu.NONE, MENU_SETTINGS, android.view.Menu.NONE, "Ajustos").setIcon(R.drawable.ic_ajustos)
            .setShowAsAction(android.view.MenuItem.SHOW_AS_ACTION_ALWAYS)
    }
    /** Els Ajustos i la fletxa de dalt. inner: és un repte, i la fletxa torna a la llista de reptes. */
    fun handleSettings(a: Activity, item: android.view.MenuItem, inner: Boolean = false): Boolean {
        if (item.itemId == android.R.id.home) { Section.up(a, inner); return true }
        if (item.itemId != MENU_SETTINGS) return false
        a.startActivity(Intent(a, SettingsActivity::class.java)); return true
    }

    /** Canvia de mode. Lliure és la base dels Drons: els altres dos s'obren a sobre i, en sortir, s'hi torna. */
    fun go(a: Activity, current: Int, target: Int) {
        if (target == current) return
        if (target == FREE) {
            if (a.isTaskRoot) a.startActivity(Intent(a, FreeActivity::class.java))
        } else {
            a.startActivity(Intent(a, SCREENS[target]).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION))
        }
        if (current != FREE) a.finish()
        @Suppress("DEPRECATION") a.overridePendingTransition(0, 0)
    }
}
