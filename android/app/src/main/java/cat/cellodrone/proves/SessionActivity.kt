package cat.cellodrone.proves

import android.os.Bundle
import android.view.Gravity
import android.view.KeyEvent
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Una sessió en marxa: a dalt, la targeta de l'acord que sona, que engega i atura el so; rajoles grans amb els acords de l'obra i, a baix, Anterior i un
 * botó «Següent» molt gros. També es pot passar d'acord amb un pedal Bluetooth de passar pàgines.
 */
class SessionActivity : DroneActivity() {
    companion object {
        /** Tecles que envien els pedals de passar pàgines més habituals → +1 següent, −1 anterior. */
        val PEDAL_KEYS = mapOf(
            KeyEvent.KEYCODE_DPAD_RIGHT to 1, KeyEvent.KEYCODE_DPAD_DOWN to 1, KeyEvent.KEYCODE_PAGE_DOWN to 1,
            KeyEvent.KEYCODE_SPACE to 1, KeyEvent.KEYCODE_ENTER to 1, KeyEvent.KEYCODE_NUMPAD_ENTER to 1,
            KeyEvent.KEYCODE_MEDIA_NEXT to 1, KeyEvent.KEYCODE_MOVE_END to 1,
            KeyEvent.KEYCODE_DPAD_LEFT to -1, KeyEvent.KEYCODE_DPAD_UP to -1, KeyEvent.KEYCODE_PAGE_UP to -1,
            KeyEvent.KEYCODE_MEDIA_PREVIOUS to -1, KeyEvent.KEYCODE_MOVE_HOME to -1,
        )

        val VOLUME_KEYS = mapOf(KeyEvent.KEYCODE_VOLUME_DOWN to 1, KeyEvent.KEYCODE_VOLUME_UP to -1)

        /** Les tecles que s'hagin assignat a Ajustos manen sobre les habituals. */
        fun pedalDirection(prefs: android.content.SharedPreferences, key: Int): Int? = when (key) {
            prefs.getInt("pedal_seguent", -1) -> 1
            prefs.getInt("pedal_anterior", -1) -> -1
            else -> PEDAL_KEYS[key]
        }
    }

    private lateinit var list: MutableList<Session>
    private var index = 0
    private val session get() = list[index]
    private var pos = 0

    private lateinit var card: SoundCard
    private lateinit var tiles: LinearLayout
    private lateinit var options: List<OptionButton<*>>
    private lateinit var footnote: TextView
    private val tileButtons = mutableListOf<Button>()
    private lateinit var prompt: TextView
    private lateinit var prev: Button
    private lateinit var next: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        list = sessionStore(this).load()
        index = intent.getIntExtra("sessio", 0)
        if (index !in list.indices) { finish(); return }
        setScreen(buildUi(), up = true)
        Celmat.style(findViewById(android.R.id.content))
        fillTiles()
        // Si ja sonava alguna cosa, continua sonant amb el primer acord de la sessió.
        session.chords.firstOrNull()?.let { Drone.select(it) }
        refresh()
        if (intent.getBooleanExtra("edita", false) && savedInstanceState == null) edit()
    }

    private fun buildUi(): View {
        // A dalt, sempre a la vista: l'acord que sona. Tocar la targeta engega o atura el so.
        card = SoundCard(this) { Drone.toggle() }

        val content = vertical().apply { setPadding(pad, px(10), pad, pad) }
        // El que sonarà: afinació, tipus de so i La (els mateixos que a la resta de l'app).
        options = soundOptions()
        content.addView(row(options, 48), lp(MATCH, WRAP))

        tiles = vertical()
        content.addView(tiles, lp(MATCH, WRAP).apply { topMargin = px(10) })
        footnote = text("", 13f, muted = true)
        content.addView(footnote, lp(MATCH, WRAP).apply { topMargin = px(12) })

        val bottom = vertical().apply { setPadding(pad, px(10), pad, pad); Celmat.bottomPanel(this) }
        prompt = promptView()
        bottom.addView(prompt)
        val buttons = horizontal()
        prev = Button(this).apply { text = "‹"; textSize = 34f; setPadding(0, 0, 0, px(4)); setOnClickListener { step(-1) } }
        next = Button(this).apply { text = "Següent  ›"; tag = Celmat.PRIMARY; textSize = 26f; setOnClickListener { step(1) } }
        buttons.addView(prev, lp(px(76), px(84)).apply { rightMargin = px(8) })
        buttons.addView(next, lp(0, px(84), 1f))
        bottom.addView(buttons)

        val screen = vertical()
        screen.addView(card, lp(MATCH, WRAP).apply { setMargins(pad, px(8), pad, 0) })
        screen.addView(ScrollView(this).apply { addView(content) }, lp(MATCH, 0, 1f))
        screen.addView(bottom)
        return screen
    }

    private fun fillTiles() {
        tiles.removeAllViews(); tileButtons.clear()
        if (session.chords.isEmpty()) {
            tiles.addView(text("Aquesta seqüència encara no té acords. Prem «Edita» per afegir-n'hi.", 16f, muted = true))
        } else {
            footnote.text = "Amb un pedal de passar pàgines Bluetooth: dreta = següent, esquerra = anterior."
        }
        session.chords.forEachIndexed { i, c ->
            tileButtons += Button(this).apply {
                text = "${i + 1}\n${c.title()}"; maxLines = 3
                // Els noms llargs («Sol quinta buida») s'encongeixen en lloc de quedar tallats per baix.
                setAutoSizeTextTypeUniformWithConfiguration(11, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                setOnClickListener { goTo(i, true) }
            }
        }
        tileButtons.chunked(2).forEachIndexed { r, line ->
            val row = horizontal().apply { isBaselineAligned = false }      // un nom de dues línies no ha de moure la rajola
            line.forEachIndexed { k, b -> row.addView(b, lp(0, px(92), 1f).apply { if (k > 0) leftMargin = px(8) }) }
            if (line.size == 1) row.addView(View(this), lp(0, px(92), 1f).apply { leftMargin = px(8) })
            tiles.addView(row, lp(MATCH, WRAP).apply { if (r > 0) topMargin = px(8) })
        }
        Celmat.style(tiles)
        pos = pos.coerceIn(0, maxOf(0, session.chords.size - 1))
    }

    private fun goTo(i: Int, play: Boolean) {
        val n = session.chords.size
        if (n == 0) return
        pos = ((i % n) + n) % n
        if (play) Drone.play(session.chords[pos]) else Drone.select(session.chords[pos])
        refresh()
        // Amb el pedal es pot arribar a un acord que no es veu: la llista s'hi desplaça.
        tileButtons.getOrNull(pos)?.let { it.requestRectangleOnScreen(android.graphics.Rect(0, 0, it.width, it.height)) }
    }

    private fun step(d: Int) = goTo(pos + d, true)

    override fun droneChanged() { if (::card.isInitialized) refresh() }

    private fun refresh() {
        title = session.name
        actionBar?.subtitle = Modes.NAMES[Modes.MANUAL]
        val n = session.chords.size
        options.forEach { it.refresh() }
        val pedal = resources.configuration.keyboard != android.content.res.Configuration.KEYBOARD_NOKEYS
        // Taronja suau mentre està aturat, i taronja ple quan sona (Jordi, 31-12-2026).
        tileButtons.forEachIndexed { i, b -> mark(b, i == pos, soft = !Drone.playing) }
        mark(next, true, soft = !Drone.playing)
        if (n == 0) card.show("Cap acord", sounding = Drone.playing, ready = Drone.playing)
        else session.chords[pos].let { c ->
            card.show(c.symbol(), Tonality.line(c, Drone.natural),
                listOfNotNull("${pos + 1} de $n", if (n > 1) "Següent: ${session.chords[(pos + 1) % n].symbol()}" else null, if (pedal) "Pedal ✓" else null).joinToString(" · "),
                Drone.playing)
        }
        prev.isEnabled = n > 1; next.isEnabled = n > 0
    }

    /**
     * Pedal de passar pàgines (Bluetooth): es connecta com un teclat i envia fletxes, Re Pàg/Av Pàg,
     * espai o les tecles multimèdia. Dreta/avall = següent, esquerra/amunt = anterior.
     * S'agafa abans que cap botó, perquè l'espai o la fletxa no «premin» el botó que tingui el focus.
     */
    /** Connectar o desconnectar el pedal no reinicia la pantalla (es perdria l'acord on som). */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        refresh()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val external = event.device?.isExternal == true
        var d = pedalDirection(prefs, event.keyCode)
        // Pedals en mode «volum» (passen pàgines com el botó de volum): només si venen d'un aparell extern,
        // perquè els botons de volum del mòbil continuïn fent de volum.
        if (d == null && external) d = VOLUME_KEYS[event.keyCode]
        if (d == null) {
            // Qualsevol altra tecla d'un pedal o teclat extern s'ignora: així no mou el focus pels botons.
            return if (external && event.keyCode != KeyEvent.KEYCODE_BACK) true else super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) pedal(d)
        return true
    }

    private fun pedal(d: Int) {
        step(d)
        setPrompt(prompt, if (d > 0) "Pedal: següent" else "Pedal: anterior")
    }

    /** Pedals en mode ratolí: la roda avall = següent, amunt = anterior (un pas per gest). */
    private var lastScroll = 0L
    override fun dispatchGenericMotionEvent(event: android.view.MotionEvent): Boolean {
        if (event.action == android.view.MotionEvent.ACTION_SCROLL) {
            val v = event.getAxisValue(android.view.MotionEvent.AXIS_VSCROLL)
            val h = event.getAxisValue(android.view.MotionEvent.AXIS_HSCROLL)
            val amount = if (kotlin.math.abs(v) >= kotlin.math.abs(h)) -v else h
            if (amount != 0f) {
                val now = android.os.SystemClock.uptimeMillis()
                if (now - lastScroll > 250) pedal(if (amount > 0) 1 else -1)
                lastScroll = now
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun edit() = editSession(this, session) { edited ->
        val store = sessionStore(this)
        list = store.load()
        if (edited == null) {
            list.removeAt(index); store.save(list); finish(); return@editSession
        }
        list[index] = edited
        store.save(list)
        fillTiles()
        goTo(pos, Drone.playing)
        refresh()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(Menu.NONE, 20, Menu.NONE, "Edita").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS or MenuItem.SHOW_AS_ACTION_WITH_TEXT)
        menu.add(Menu.NONE, 21, 0, "Comparteix")
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == 20) { edit(); return true }
        if (item.itemId == 21) { shareSession(this, session); return true }
        return super.onOptionsItemSelected(item)
    }
}
