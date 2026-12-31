package cat.cellodrone.proves

import android.os.Bundle
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar

/**
 * Mode Lliure dels Drons (fins a la prova 16 era la pantalla inicial, MainActivity): a dalt, la targeta de l'acord, que engega
 * i atura el so, amb el volum; a sota, 12 botons de nota, nota sola/quinta buida, els acords habituals (i «Més…» per a la
 * resta del catàleg) i afinació, tipus de so i La. Tot hi cap sense lliscar al mòbil de Jordi.
 * Tocar una nota o un tipus el fa sonar de seguida.
 */
class FreeActivity : DroneActivity() {
    /** Una fila per als acords habituals i una altra per a la nota sola, la quinta buida i «Més…». */
    private val kinds = listOf("nota" to "nota sola", "buit" to "quinta buida", "M" to "major", "m" to "menor", "7" to "setena")
    /** El botó de després de «setena»: comença sent «disminuït» i passa a ser l'últim tipus triat a «Més…». */
    private lateinit var slotButton: Button
    private val slotType get() = Chords.TYPES.firstOrNull { it.code == prefs.getString("tipus_extra", "dis") } ?: Chords.byCode("dis")

    private lateinit var card: SoundCard
    private lateinit var options: List<OptionButton<*>>
    private lateinit var noteButtons: List<Button>
    private lateinit var kindButtons: List<Button>
    private lateinit var moreButton: Button
    private lateinit var volumeBar: SeekBar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setScreen(buildUi(), mode = Modes.FREE)
        Celmat.style(findViewById(android.R.id.content))
        refresh()
    }

    private fun buildUi(): View {
        // A dalt, sempre a la vista: l'acord, les seves notes i el volum. Tocar la targeta engega o atura el so.
        card = SoundCard(this) { Drone.toggle() }
        val vol = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
        vol.addView(text("Volum", 15f, muted = true))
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
        vol.addView(volumeBar, lp(0, px(32), 1f))
        card.addControl(vol)

        // Els botons fan com a mínim 42 dp, perquè tot es vegi sense lliscar al mòbil de Jordi, i creixen si la pantalla és més alta.
        val content = vertical().apply { setPadding(pad, px(8), pad, px(8)) }
        fun add(top: Int, vararg buttons: Button) = content.addView(row(buttons.toList(), MATCH), lp(MATCH, px(42), 1f).apply { topMargin = px(top) })

        // 12 notes, en 3 files de 4
        noteButtons = (0 until 12).map { i ->
            choice(NOTE_NAMES[i]) { Drone.play(Chord(i, Drone.chord.type)) }.apply { textSize = 18f }
        }
        noteButtons.chunked(4).forEachIndexed { r, line -> add(if (r == 0) 0 else 6, *line.toTypedArray()) }

        // Tipus d'acord habituals + «Més…»
        kindButtons = kinds.map { (code, label) -> choice(label) { Drone.play(Chord(Drone.chord.root, Chords.byCode(code))) } }
        moreButton = choice("Més…") { pickOtherType() }
        slotButton = choice("") { Drone.play(Chord(Drone.chord.root, slotType)) }.apply {
            maxLines = 2; setAutoSizeTextTypeUniformWithConfiguration(10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
        }
        add(10, *kindButtons.drop(2).toTypedArray(), slotButton)
        add(6, *kindButtons.take(2).toTypedArray(), moreButton)

        // Afinació, tipus de so i La: els mateixos tres botons que a Manual i Programat
        options = soundOptions()
        add(10, *options.toTypedArray())

        val screen = vertical()
        screen.addView(card, lp(MATCH, WRAP).apply { setMargins(pad, px(8), pad, 0) })
        screen.addView(ScrollView(this).apply { isFillViewport = true; addView(content) }, lp(MATCH, 0, 1f))
        return screen
    }

    private fun pickOtherType() {
        val types = Chords.TYPES
        android.app.AlertDialog.Builder(this)
            .setTitle("Tipus d'acord")
            .setItems(types.map { chordTypeLabel(it) }.toTypedArray()) { _, i ->
                // Un tipus que no té botó propi passa al botó de després de «setena» i s'hi queda.
                if (kinds.none { it.first == types[i].code }) prefs.edit().putString("tipus_extra", types[i].code).apply()
                Drone.play(Chord(Drone.chord.root, types[i]))
            }
            .show()
    }

    override fun droneChanged() = refresh()

    private fun refresh() {
        val c = Drone.chord
        card.show(c.symbol(), Tonality.line(c, Drone.natural), sounding = Drone.playing)
        options.forEach { it.refresh() }
        noteButtons.forEachIndexed { i, b -> mark(b, i == c.root) }
        val common = kinds.indexOfFirst { it.first == c.type.code }
        kindButtons.forEachIndexed { i, b -> mark(b, i == common) }
        // Els noms que no caben al botó («menor setena quinta disminuïda») hi surten amb el xifrat, el mateix de la targeta.
        slotButton.text = slotType.spoken.takeIf { it.length <= 22 } ?: slotType.code
        slotButton.contentDescription = slotType.spoken
        mark(slotButton, common < 0 && c.type == slotType)
        mark(moreButton, false)
        if (volumeBar.progress != (Drone.volume * 100).toInt()) volumeBar.progress = (Drone.volume * 100).toInt()
    }

    override fun onResume() {
        super.onResume()
        refresh()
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
