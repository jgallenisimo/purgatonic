package cat.cellodrone.proves

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** Base de les pantalles que fan sonar el drone (Tocar, Sessió, Ajustos): menú i peces d'interfície comunes. */
abstract class DroneActivity : Activity() {
    protected val ui = Handler(Looper.getMainLooper())
    protected val prefs get() = Drone.prefs
    protected val dp get() = resources.displayMetrics.density
    protected val pad get() = (16 * dp).toInt()
    protected fun px(v: Int) = (v * dp).toInt()

    private val onDroneChange: () -> Unit = { droneChanged() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Drone.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Drone.listen(onDroneChange)
    }

    override fun onDestroy() {
        Drone.unlisten(onDroneChange)
        super.onDestroy()
    }

    /** Quan canvia l'acord, l'afinació, el volum o si sona. */
    protected open fun droneChanged() {}

    override fun onCreateOptionsMenu(menu: Menu): Boolean { AboutMenu.create(this, menu); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
    }

    // ------------------------------------------------------- peces de pantalla

    protected fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
    protected val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    protected val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    protected fun vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    protected fun horizontal() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    /** Etiqueta de secció en gris i majúscules petites («SO», «PEDAL»). */
    protected fun section(t: String) = TextView(this).apply {
        text = t; tag = Celmat.MUTED; textSize = 12f; letterSpacing = 0.12f; setPadding(px(4), pad, 0, px(6))
    }

    protected fun text(t: String, size: Float = 16f, muted: Boolean = false, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size
        if (muted) tag = Celmat.MUTED
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    /** Botó d'opció: taronja si està triat. */
    protected fun choice(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t; setOnClickListener { onClick() }; setPadding(px(4), 0, px(4), 0)
    }

    protected fun mark(b: Button, selected: Boolean, soft: Boolean = false) {
        b.tag = if (selected) Celmat.PRIMARY else null
        Celmat.button(b, selected, soft && selected)
    }

    /** Afinació, tipus de so i La, iguals a Lliure i a Manual. Cada botó obre les seves opcions. */
    protected fun soundOptions(): List<OptionButton<*>> = listOf(
        OptionButton(this, "Afinació", listOf(false, true), ::tuningName, { Drone.natural }) { Drone.setTuning(it) },
        OptionButton(this, "Tipus de so", Timbre.entries, { it.label }, { Drone.timbre }) { Drone.setTimbre(it) },
        OptionButton(this, "La de referència", Accompaniment.LA, { "${it.toInt()}" }, { Drone.a4 }, { "${it.toInt()} Hz" }) { Drone.setA4(it) },
    )

    /** Fila de botons repartits a parts iguals, amb un petit espai entre ells. */
    protected fun row(buttons: List<View>, height: Int = 52, gap: Int = 6): LinearLayout = horizontal().apply {
        isBaselineAligned = false          // un nom de dues línies no ha de moure el botó
        buttons.forEachIndexed { i, b ->
            addView(b, lp(0, if (height == MATCH) MATCH else px(height), 1f).apply { if (i > 0) leftMargin = px(gap) })
        }
    }

    /** Text de missatges a la franja de baix: s'amaga sol quan no hi ha res a dir. */
    protected fun promptView() = TextView(this).apply {
        textSize = 15f; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(0, 0, 0, px(8))
    }

    private var clearPrompt: Runnable? = null
    protected fun setPrompt(view: TextView, t: String) {
        clearPrompt?.let { ui.removeCallbacks(it) }
        view.text = t
        view.visibility = if (t.isBlank()) View.GONE else View.VISIBLE
        // Els missatges s'esborren sols al cap d'uns segons.
        if (t.isNotBlank()) clearPrompt = Runnable { view.visibility = View.GONE }.also { ui.postDelayed(it, 4000) }
    }
}
