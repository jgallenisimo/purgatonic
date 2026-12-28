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
 * Pantalla Tocar: l'acord en gran, 12 botons de nota, nota sola/quinta buida, els acords habituals (i «Més…» per a la
 * resta del catàleg), tipus de so, TEMPERADA/NATURAL, volum i, a baix, «Toca/Atura».
 * Tocar una nota o un tipus el fa sonar de seguida.
 */
class MainActivity : DroneActivity() {
    /** Primera secció: nota sola i quinta buida; segona: els acords habituals (i «Més…»). */
    private val kinds = listOf("nota" to "nota sola", "buit" to "quinta buida", "M" to "major", "m" to "menor", "7" to "setena")
    /** El botó de l'esquerra de «Més…»: comença sent «disminuït» i passa a ser l'últim tipus triat a «Més…». */
    private lateinit var slotButton: Button
    private val slotType get() = Chords.TYPES.firstOrNull { it.code == prefs.getString("tipus_extra", "dis") } ?: Chords.byCode("dis")

    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var chordName: TextView
    private lateinit var summary: TextView
    private lateinit var tuningButtons: List<Button>
    private lateinit var noteButtons: List<Button>
    private lateinit var kindButtons: List<Button>
    private lateinit var moreButton: Button
    private lateinit var timbreButtons: List<Button>
    private lateinit var volumeBar: SeekBar
    private lateinit var prompt: TextView
    private lateinit var play: Button
    private lateinit var updateCard: android.widget.LinearLayout
    private lateinit var updateText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setScreen(buildUi(), mode = Modes.FREE)
        Celmat.style(findViewById(android.R.id.content))
        AboutMenu.showVersionInTitle(this)
        refresh()
    }

    private fun buildUi(): View {
        val content = vertical().apply { setPadding(pad, px(12), pad, pad) }

        // Avís de versió nova (Updates): amagat fins que n'hi ha una.
        updateCard = vertical().apply { visibility = View.GONE }
        Celmat.card(updateCard)
        updateCard.setPadding(pad, px(12), pad, px(12))
        updateText = text("", 16f, bold = true)
        updateCard.addView(updateText)
        updateCard.addView(Button(this).apply {
            text = "Baixa-la"; tag = Celmat.PRIMARY
            setOnClickListener {
                runCatching { startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(Updates.APK))) }
            }
        }, lp(MATCH, px(52)).apply { topMargin = px(8) })
        content.addView(updateCard, lp(MATCH, WRAP).apply { bottomMargin = px(12) })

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
        slotButton = choice("") { Drone.play(Chord(Drone.chord.root, slotType)) }.apply { maxLines = 2 }
        content.addView(row(kindButtons.take(2), 50), lp(MATCH, WRAP).apply { topMargin = px(16) })
        content.addView(row(kindButtons.drop(2), 50), lp(MATCH, WRAP).apply { topMargin = px(16) })
        content.addView(row(listOf(slotButton, moreButton), 56), lp(MATCH, WRAP).apply { topMargin = px(6) })

        // Tipus de so
        timbreButtons = Timbre.entries.map { t -> choice(t.label) { Drone.setTimbre(t) } }
        content.addView(row(timbreButtons, 46), lp(MATCH, WRAP).apply { topMargin = px(16) })


        // Volum
        val vol = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
        vol.addView(text("Volum", 15f, muted = true), lp(WRAP, WRAP).apply { rightMargin = px(10) })
        volumeBar = SeekBar(this).apply {
            max = 100; progress = (Drone.volume * 100).toInt()
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) Drone.setVolume(p / 100.0)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        vol.addView(volumeBar, lp(0, WRAP, 1f))
        content.addView(vol, lp(MATCH, WRAP).apply { topMargin = px(16) })

        // Franja fixa de baix: «Toca/Atura».
        val bottom = vertical().apply { setPadding(pad, px(10), pad, pad); Celmat.bottomPanel(this) }
        prompt = promptView()
        bottom.addView(prompt)
        play = Button(this).apply { tag = Celmat.PRIMARY; textSize = 18f; setOnClickListener { Drone.toggle() } }
        val buttons = horizontal()
        buttons.addView(play, lp(0, px(60), 2f))
        bottom.addView(buttons)

        val screen = vertical()
        screen.addView(ScrollView(this).apply { addView(content) }, lp(MATCH, 0, 1f))
        screen.addView(bottom)
        return screen
    }

    private fun pickOtherType() {
        val types = Chords.TYPES
        android.app.AlertDialog.Builder(this)
            .setTitle("Tipus d'acord")
            .setItems(types.map { chordTypeLabel(it) }.toTypedArray()) { _, i ->
                // Un tipus que no té botó propi passa al botó de l'esquerra de «Més…» i s'hi queda.
                if (kinds.none { it.first == types[i].code }) prefs.edit().putString("tipus_extra", types[i].code).apply()
                Drone.play(Chord(Drone.chord.root, types[i]))
            }
            .show()
    }

    override fun droneChanged() = refresh()

    private fun refresh() {
        val c = Drone.chord
        chordName.text = c.symbol()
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
        slotButton.text = slotType.spoken
        mark(slotButton, common < 0 && c.type == slotType)
        mark(moreButton, false)
        timbreButtons.forEachIndexed { i, b -> mark(b, Timbre.entries[i] == Drone.timbre) }
        if (volumeBar.progress != (Drone.volume * 100).toInt()) volumeBar.progress = (Drone.volume * 100).toInt()
        play.text = if (Drone.playing) "Atura" else "Toca"
    }

    override fun showPrompt(text: String) = setPrompt(prompt, text)

    override fun onResume() {
        super.onResume()
        refresh()
        Updates.known(this)?.let { showUpdate(it) } ?: run { updateCard.visibility = View.GONE }
        Updates.check(this) { showUpdate(it) }
    }

    private fun showUpdate(v: String) {
        updateText.text = "Hi ha una versió nova de Purgatònic ($v)"
        updateCard.visibility = View.VISIBLE
    }

    // Barra de dalt: Ajustos, i al menú ⋮ el feedback i «Quant a l'app».
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        Modes.addSettings(menu)
        return super.onCreateOptionsMenu(menu)
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = Modes.handleSettings(this, item) || super.onOptionsItemSelected(item)

    override fun onDestroy() {
        if (isFinishing) Drone.stop()
        super.onDestroy()
    }
}
