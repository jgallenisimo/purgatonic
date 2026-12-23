package cat.cellodrone.proves

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * Pantalla Tocar: l'acord en gran, 12 botons de nota, nota sola/buit, els acords habituals (i «Més…» per a la
 * resta del catàleg), estret/ample, TEMPERADA/NATURAL, volum i, a baix, «Parla» i «Toca/Atura».
 * Tocar una nota o un tipus el fa sonar de seguida.
 */
class MainActivity : DroneActivity() {
    /** Primera secció: nota sola i buit; segona: els acords habituals (i «Més…»). */
    private val kinds = listOf("nota" to "nota sola", "buit" to "buit", "M" to "major", "m" to "menor", "7" to "setena", "dis" to "disminuït")

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var chordName: TextView
    private lateinit var summary: TextView
    private lateinit var tuningButtons: List<Button>
    private lateinit var noteButtons: List<Button>
    private lateinit var kindButtons: List<Button>
    private lateinit var moreButton: Button
    private lateinit var widthButtons: List<Button>
    private lateinit var volumeBar: SeekBar
    private lateinit var prompt: TextView
    private lateinit var talk: Button
    private lateinit var play: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(buildUi())
        Celmat.style(findViewById(android.R.id.content))
        AboutMenu.showVersionInTitle(this)
        refresh()
    }

    private fun buildUi(): View {
        val content = vertical().apply { setPadding(pad, px(12), pad, pad) }

        // Targeta de l'acord que sona
        val card = vertical().apply { gravity = Gravity.CENTER_HORIZONTAL }
        Celmat.card(card)
        card.setPadding(pad, px(14), pad, px(16))
        val status = horizontal().apply { gravity = Gravity.CENTER }
        statusDot = View(this)
        status.addView(statusDot, lp(px(9), px(9)).apply { rightMargin = px(7) })
        statusText = text("", 12f, muted = true).apply { letterSpacing = 0.14f }
        status.addView(statusText)
        card.addView(status)
        chordName = text("", 46f, bold = true).apply { gravity = Gravity.CENTER; maxLines = 2 }
        card.addView(chordName, lp(MATCH, WRAP))
        summary = text("", 13f, muted = true).apply { gravity = Gravity.CENTER; letterSpacing = 0.04f }
        card.addView(summary)
        content.addView(card, lp(MATCH, WRAP))

        // TEMPERADA / NATURAL
        tuningButtons = listOf(false, true).map { n -> choice(if (n) "NATURAL" else "TEMPERADA") { Drone.setTuning(n) } }
        content.addView(row(tuningButtons, 46), lp(MATCH, WRAP).apply { topMargin = px(12) })

        // 12 notes, en 3 files de 4
        noteButtons = (0 until 12).map { i ->
            choice(NOTE_NAMES[i]) { Drone.play(Chord(i, Drone.chord.type)) }.apply { textSize = 18f }
        }
        noteButtons.chunked(4).forEachIndexed { r, line ->
            content.addView(row(line, 56), lp(MATCH, WRAP).apply { topMargin = px(if (r == 0) 14 else 6) })
        }

        // Tipus d'acord habituals + «Més…»
        kindButtons = kinds.map { (code, label) -> choice(label) { Drone.play(Chord(Drone.chord.root, Chords.byCode(code))) } }
        moreButton = choice("Més…") { pickOtherType() }
        content.addView(row(kindButtons.take(2), 50), lp(MATCH, WRAP).apply { topMargin = px(16) })
        val chords = kindButtons.drop(2) + moreButton
        content.addView(row(chords.take(3), 50), lp(MATCH, WRAP).apply { topMargin = px(16) })
        content.addView(row(chords.drop(3), 50), lp(MATCH, WRAP).apply { topMargin = px(6) })

        // Amplitud: estret o ample
        widthButtons = listOf(Width.NARROW, Width.WIDE).map { w ->
            choice(if (w == Width.NARROW) "Estret · 1 octava" else "Ample · 5 octaves") { Drone.setWidth(w) }
        }
        content.addView(row(widthButtons, 46), lp(MATCH, WRAP).apply { topMargin = px(16) })

        // Afegeix a una sessió
        content.addView(Button(this).apply {
            text = "+  Afegeix a una sessió"
            setOnClickListener { addToSession(this@MainActivity, Drone.chord) }
        }, lp(MATCH, px(50)).apply { topMargin = px(14) })

        // Volum
        val vol = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
        vol.addView(text("Volum", 15f, muted = true), lp(WRAP, WRAP).apply { rightMargin = px(10) })
        volumeBar = SeekBar(this).apply {
            max = 100; progress = (Drone.volume * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) { Drone.setVolume(p / 100.0); warnIfLouderThanChecked() }
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        vol.addView(volumeBar, lp(0, WRAP, 1f))
        content.addView(vol, lp(MATCH, WRAP).apply { topMargin = px(16) })

        // Franja fixa de baix: missatges, «Parla» i «Toca/Atura».
        val bottom = vertical().apply { setPadding(pad, px(10), pad, pad); Celmat.bottomPanel(this) }
        prompt = promptView()
        bottom.addView(prompt)
        talk = Button(this).apply { text = "Parla"; setOnClickListener { pushToTalk() } }
        talkButton = talk
        play = Button(this).apply { tag = Celmat.PRIMARY; textSize = 18f; setOnClickListener { Drone.toggle() } }
        val buttons = horizontal()
        buttons.addView(talk, lp(0, px(60), 1f).apply { rightMargin = px(8) })
        buttons.addView(play, lp(0, px(60), 2f))
        bottom.addView(buttons)

        val screen = vertical()
        screen.addView(ScrollView(this).apply { addView(content) }, lp(MATCH, 0, 1f))
        screen.addView(bottom)
        applySystemBarPadding(screen)
        return screen
    }

    private fun pickOtherType() {
        val types = Chords.TYPES
        android.app.AlertDialog.Builder(this)
            .setTitle("Tipus d'acord")
            .setItems(types.map { chordTypeLabel(it) }.toTypedArray()) { _, i -> Drone.play(Chord(Drone.chord.root, types[i])) }
            .show()
    }

    override fun droneChanged() = refresh()

    private fun refresh() {
        val c = Drone.chord
        chordName.text = c.title()
        summary.text = Drone.summary()
        statusText.text = if (Drone.playing) "SONANT" else "ATURAT"
        statusDot.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(if (Drone.playing) Celmat.accent(this@MainActivity) else Celmat.muted(this@MainActivity))
        }
        tuningButtons.forEachIndexed { i, b -> mark(b, (i == 1) == Drone.natural) }
        noteButtons.forEachIndexed { i, b -> mark(b, i == c.root) }
        val common = kinds.indexOfFirst { it.first == c.type.code }
        kindButtons.forEachIndexed { i, b -> mark(b, i == common) }
        mark(moreButton, common < 0)
        widthButtons.forEachIndexed { i, b -> mark(b, (i == 1) == (Drone.width == Width.WIDE)) }
        moreButton.text = if (common < 0) c.type.code else "Més…"
        if (volumeBar.progress != (Drone.volume * 100).toInt()) volumeBar.progress = (Drone.volume * 100).toInt()
        play.text = if (Drone.playing) "Atura" else "Toca"
        talk.visibility = if (voiceEnabled) View.VISIBLE else View.GONE
    }

    override fun showPrompt(text: String) = setPrompt(prompt, text)

    override fun onResume() {
        super.onResume()
        refresh()
    }

    // Barra de dalt: Sessions, Ajustos i «Quant a l'app».
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menu.add(Menu.NONE, 10, Menu.NONE, "Sessions").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS or MenuItem.SHOW_AS_ACTION_WITH_TEXT)
        menu.add(Menu.NONE, 11, Menu.NONE, "Ajustos").setIcon(R.drawable.ic_ajustos).setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        10 -> { startActivity(Intent(this, SessionsActivity::class.java)); true }
        11 -> { startActivity(Intent(this, SettingsActivity::class.java)); true }
        else -> super.onOptionsItemSelected(item)
    }

    override fun onDestroy() {
        if (isFinishing) Drone.stop()
        super.onDestroy()
    }
}
