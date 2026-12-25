package cat.cellodrone.proves

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.graphics.Typeface
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Acompanyament d'acords i metrònom: una llista d'acords, cadascun amb la seva durada en temps,
 * dins d'un compàs i un tempo. Es pot desar, obrir i modificar. El tempo es canvia mentre sona.
 * Amb la llista buida (o el botó «Metrònom») sona només el clic.
 */
class AccompanimentActivity : Activity() {
    private val ui = Handler(Looper.getMainLooper())
    private val player = SequencePlayer()
    private lateinit var store: AccompanimentStore
    private lateinit var saved: MutableList<Accompaniment>
    private var acc = Accompaniment()

    private val dp get() = resources.displayMetrics.density
    private val pad get() = (16 * dp).toInt()

    private lateinit var editor: LinearLayout
    private lateinit var stepsBox: LinearLayout
    private lateinit var status: TextView
    private lateinit var position: TextView
    private lateinit var tempoText: TextView
    private lateinit var playButton: Button
    private lateinit var metroButton: Button
    private val stepRows = mutableListOf<View>()
    private var playing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Drone.init(this); Drone.stop()          // l'acompanyament fa sonar els seus propis acords
        store = AccompanimentStore(File(filesDir, "acompanyaments.json"))
        saved = store.load()
        // La llista (ProgramatActivity) posa a dalt la seqüència que s'obre.
        acc = saved.firstOrNull()?.copyDeep() ?: run { finish(); return }
        setScreen(buildUi(), up = true)
        Celmat.style(findViewById(android.R.id.content))
        showTitle()
    }

    private fun Accompaniment.copyDeep() = copy(steps = steps.toMutableList())

    // ---------------------------------------------------------------- pantalla

    private val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    private val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT
    private fun px(v: Int) = (v * dp).toInt()
    private fun vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun horizontal() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
    private fun label(t: String) = TextView(this).apply { text = t; tag = Celmat.MUTED; textSize = 14f }

    /** Botons a parts iguals, separats 6 dp. */
    private fun row(vararg views: View, height: Int = 48) = horizontal().apply {
        views.forEachIndexed { i, v -> addView(v, LinearLayout.LayoutParams(0, px(height), 1f).apply { if (i > 0) leftMargin = px(6) }) }
    }

    /** Franja de costat a costat amb un color de fons propi i un títol petit. */
    private fun zone(title: String, color: Int, vararg rows: View) = vertical().apply {
        setBackgroundColor(getColor(color))
        setPadding(pad, px(10), pad, px(14))
        addView(label(title))
        rows.forEach { addView(it, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = px(6) }) }
    }

    /** Botó que s'encén i s'apaga: taronja i amb ✓ quan està encès. */
    private fun toggle(name: String, get: () -> Boolean, set: (Boolean) -> Unit) = Button(this).apply {
        maxLines = 1
        fun show() { text = if (get()) "✓ $name" else name; tag = if (get()) Celmat.PRIMARY else null; Celmat.button(this, get())
            contentDescription = "$name: ${if (get()) "sí" else "no"}" }
        show()
        setOnClickListener { set(!get()); show() }
    }

    private fun buildUi(): View {
        editor = vertical()
        fillEditor()

        val bottom = vertical().apply { setPadding(pad, px(10), pad, px(12)); Celmat.bottomPanel(this) }
        // Què sona i on som: només es veu mentre toca.
        status = TextView(this).apply { typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; visibility = View.GONE
            // Sempre una línia: els noms llargs s'encongeixen i la llista no balla a cada canvi d'acord.
            maxLines = 1; setAutoSizeTextTypeUniformWithConfiguration(12, 24, 1, android.util.TypedValue.COMPLEX_UNIT_SP) }
        position = label("").apply { textSize = 16f; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(0, 0, 0, px(6)) }
        bottom.addView(status, LinearLayout.LayoutParams(MATCH, px(44))); bottom.addView(position)

        // Volums i tempo a la part fixa: es poden moure mentre sona (la resta queda bloquejada).
        // Lliscadors en decibels (Loudness), com a Lliure.
        fun volume(title: String, initial: Double, onChange: (Double) -> Unit) = vertical().apply {
            addView(label(title)); addView(slider(initial, onChange), LinearLayout.LayoutParams(MATCH, px(32)))
        }
        val volumes = horizontal()
        volumes.addView(volume("Volum acords", Loudness.position(player.chordVolume)) { player.chordVolume = Loudness.gain(it) }, LinearLayout.LayoutParams(0, WRAP, 1f))
        volumes.addView(volume("Volum clic", Loudness.position(player.clickVolume)) { player.clickVolume = Loudness.gain(it) },
            LinearLayout.LayoutParams(0, WRAP, 1f).apply { leftMargin = px(8) })
        bottom.addView(volumes)

        fun tempoButton(t: String, d: Int) = Button(this).apply { text = t; maxLines = 1; setOnClickListener { changeTempo(d) } }
        tempoText = TextView(this).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; maxLines = 1 }
        val tempoRow = horizontal()
        listOf(tempoButton("−5", -5) to 1f, tempoButton("−1", -1) to 1f, tempoText to 1.8f, tempoButton("+1", 1) to 1f, tempoButton("+5", 5) to 1f)
            .forEachIndexed { i, (v, w) -> tempoRow.addView(v, LinearLayout.LayoutParams(0, px(48), w).apply { if (i > 0) leftMargin = px(6) }) }
        bottom.addView(tempoRow, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = px(6) })

        metroButton = Button(this).apply { text = "Metrònom"; maxLines = 1; setOnClickListener { if (playing) stop() else play(metronomeOnly = true) } }
        playButton = Button(this).apply { text = "Tocar"; tag = Celmat.PRIMARY; textSize = 18f; setOnClickListener { if (playing) stop() else play(metronomeOnly = false) } }
        val buttons = horizontal()
        buttons.addView(metroButton, LinearLayout.LayoutParams(0, px(60), 1f).apply { rightMargin = px(6) })
        buttons.addView(playButton, LinearLayout.LayoutParams(0, px(60), 1.6f))
        bottom.addView(buttons, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = px(8) })
        showTempo()

        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(ScrollView(this).apply { addView(editor) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        screen.addView(bottom)
        return screen
    }

    /** Omple (o torna a omplir) l'editor amb l'acompanyament actual. */
    private fun fillEditor() {
        editor.removeAllViews()

        // Els mateixos tres botons que a Manual
        editor.addView(zone("So", R.color.celmat_accent_soft, row(
            OptionButton(this, "Afinació", listOf(false, true), ::tuningName, { acc.natural }) { acc.natural = it },
            OptionButton(this, "Tipus de so", Timbre.entries, { it.label }, { Drone.timbre }) { Drone.setTimbre(it) },
            OptionButton(this, "La", Accompaniment.LA, { "${it.toInt()}" }, { acc.a4 }) { acc.a4 = it },
        )))
        val countIn = { n: Int -> when (n) { 0 -> "Sense entrada"; 1 -> "1 compàs d'entrada"; else -> "$n compassos d'entrada" } }
        editor.addView(zone("Compàs", R.color.celmat_zone,
            row(
                OptionButton(this, "Compàs", Meter.entries, { it.label }, { acc.meter }) { acc.meter = it; showTempo() },
                OptionButton(this, "Entrada", listOf(0, 1, 2), { "Entrada: $it" }, { acc.countInBars }, countIn) { acc.countInBars = it },
            ),
            row(toggle("Bucle", { acc.loop }) { acc.loop = it }, toggle("Clic", { acc.click }) { acc.click = it }),
        ))
        stepsBox = vertical()
        editor.addView(zone("Acords i temps que duren", R.color.celmat_window, stepsBox, Button(this).apply {
            text = "+  Afegeix un acord"
            setOnClickListener {
                if (acc.steps.size >= Limits.CHORDS) {
                    Toast.makeText(this@AccompanimentActivity, "El màxim són ${Limits.CHORDS} acords", Toast.LENGTH_SHORT).show(); return@setOnClickListener
                }
                acc.steps += acc.steps.lastOrNull() ?: Step(0, Chords.byCode("M"), acc.meter.beats)
                renderSteps()
            }
        }))
        renderSteps()

        showTempo()
        Celmat.style(editor)
    }

    private fun slider(initial: Double, onChange: (Double) -> Unit) = SeekBar(this).apply {
        max = 100; progress = (initial * 100).toInt()
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) = onChange(p / 100.0)
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }

    private fun stepName(st: Step) = st.type?.let { Chord(st.root, it).title() } ?: "Silenci"

    /** Una fila per acord: el nom (en tocar-lo es canvia), els temps que dura i ✕ per treure'l. */
    private fun renderSteps() {
        stepsBox.removeAllViews()
        stepRows.clear()
        acc.steps.forEachIndexed { i, st ->
            val row = horizontal().apply { setPadding(px(12), px(6), px(6), px(6)) }
            row.addView(TextView(this).apply {
                text = "${i + 1}. ${stepName(st)}"; textSize = 18f; gravity = Gravity.CENTER_VERTICAL; minHeight = px(44)
                contentDescription = "Acord ${i + 1}: ${stepName(st)}. Toca per canviar-lo"
                setOnClickListener { pickStep(i) }
            }, LinearLayout.LayoutParams(0, WRAP, 1f))
            fun small(t: String, what: String, onClick: () -> Unit) = Button(this).apply {
                text = t; textSize = 18f; contentDescription = what; setOnClickListener { onClick() }
            }
            val size = { LinearLayout.LayoutParams(px(40), px(44)) }
            val beats = TextView(this).apply { textSize = 18f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; maxLines = 1 }
            fun showBeats() { val n = acc.steps[i].beats; beats.text = "$n"; beats.contentDescription = if (n == 1) "1 temps" else "$n temps" }
            fun change(d: Int) { acc.steps[i] = acc.steps[i].let { it.copy(beats = (it.beats + d).coerceIn(1, Limits.BEATS)) }; showBeats() }
            showBeats()
            row.addView(small("−", "Un temps menys") { change(-1) }, size())
            row.addView(beats, LinearLayout.LayoutParams(px(38), WRAP))
            row.addView(small("+", "Un temps més") { change(1) }, size())
            row.addView(small("✕", "Treu l'acord ${i + 1}") { acc.steps.removeAt(i); renderSteps() }, size().apply { leftMargin = px(10) })
            Celmat.stepRow(row, false)
            stepsBox.addView(row, LinearLayout.LayoutParams(MATCH, WRAP).apply { if (i > 0) topMargin = px(6) })
            stepRows += row
        }
        if (acc.steps.isEmpty()) stepsBox.addView(label("Cap acord: «Tocar» farà sonar només el clic."))
        Celmat.style(stepsBox)
    }

    /** Canvia la nota i el tipus d'un acord, o el converteix en silenci. */
    private fun pickStep(i: Int) {
        var root = acc.steps[i].root
        var type = acc.steps[i].type
        val types: List<ChordType?> = Chords.TYPES + listOf(null)
        val box = vertical().apply { setPadding(px(20), px(8), px(20), 0) }
        box.addView(choiceSpinner(this, (0 until 12).toList(), { NOTE_NAMES[it] }, root) { root = it })
        box.addView(choiceSpinner(this, types, { if (it == null) "silenci" else chordTypeLabel(it) }, types.indexOf(type)) { type = it })
        Celmat.style(box)
        AlertDialog.Builder(this).setTitle("Canvia l'acord ${i + 1}").setView(box)
            .setPositiveButton("D'acord") { _, _ -> acc.steps[i] = acc.steps[i].copy(root = root, type = type); renderSteps() }
            .setNegativeButton("Cancel·la", null)
            .show()
    }

    private fun highlight(i: Int, on: Boolean) = stepRows.getOrNull(i)?.let {
        Celmat.stepRow(it, on)
        // Que es vegi l'acord que sona; després de recol·locar la pantalla, perquè el plafó de baix creix en començar.
        if (on) it.post { it.requestRectangleOnScreen(android.graphics.Rect(0, 0, it.width, it.height)) }
    }

    private fun showStatus(main: String, where: String) {
        status.text = main; status.visibility = if (main.isEmpty()) View.GONE else View.VISIBLE
        position.text = where; position.visibility = if (where.isEmpty()) View.GONE else View.VISIBLE
    }

    // ---------------------------------------------------------------- desar i obrir

    /** Envia l'acompanyament com a fitxer .json pel menú de compartir d'Android. */
    private fun shareCurrent() {
        if (acc.name.isBlank()) { Toast.makeText(this, "Posa-li un nom abans de compartir-lo", Toast.LENGTH_SHORT).show(); return }
        val uri = ShareProvider.publish(this, AccompanimentFile.fileName(acc), AccompanimentFile.encode(acc))
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Seqüència programada: ${acc.name}")
            putExtra(Intent.EXTRA_TEXT, "Seqüència programada «${acc.name}» per a Purgatònic. Obre el fitxer amb l'app.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(send, "Comparteix «${acc.name}»"))
    }

    private fun showTitle() {
        title = acc.name.ifBlank { "Sense nom" }
        actionBar?.subtitle = Modes.NAMES[Modes.AUTO]
    }

    /** Els canvis es desen sols (com a Manual): no cal cap botó «Desa». */
    private fun saveNow() {
        if (saved.isEmpty()) return
        saved[0] = acc.copyDeep()
        store.save(saved)
    }

    private fun rename() = askName(this, "Canvia el nom", acc.name) { name ->
        val clean = Limits.cleanName(name).ifEmpty { acc.name }
        acc.name = AccompanimentFile.uniqueName(clean, saved.drop(1).map { it.name })
        saveNow(); showTitle()
    }

    private fun deleteCurrent() {
        AlertDialog.Builder(this)
            .setMessage("Vols esborrar «${acc.name}»?")
            .setPositiveButton("Esborra") { _, _ ->
                if (playing) stop()
                saved.removeAt(0); store.save(saved)
                deleted = true
                finish()
            }
            .setNegativeButton("Cancel·la", null)
            .show()
    }

    private var deleted = false

    // ---------------------------------------------------------------- tocar

    private fun changeTempo(d: Int) {
        acc.tempo = (acc.tempo + d).coerceIn(Accompaniment.MIN_TEMPO, Accompaniment.MAX_TEMPO)
        player.tempo = acc.tempo.toDouble()          // s'aplica de seguida, també mentre sona
        showTempo()
    }

    private fun showTempo() {
        if (!::tempoText.isInitialized) return
        val unit = if (acc.meter.label.endsWith("/8")) "♪" else "♩"
        tempoText.text = "$unit = ${acc.tempo}"
    }

    private fun play(metronomeOnly: Boolean) {
        val steps = if (metronomeOnly) emptyList() else acc.steps.toList()
        val tl = Timeline(steps, acc.meter, acc.countInBars, acc.loop)
        val sounds = steps.map { s -> s.type?.let { DroneDesign.sound(Chord(s.root, it), acc.natural, acc.a4, Drone.timbre) } }
        player.tempo = acc.tempo.toDouble()
        player.start(tl, sounds, clickOn = metronomeOnly || acc.click || steps.isEmpty())
        playing = true
        setTreeEnabled(editor, false)
        // Un sol botó «Aturar»: l'altre s'amaga mentre sona.
        (if (metronomeOnly) metroButton else playButton).text = "Aturar"
        (if (metronomeOnly) playButton else metroButton).visibility = View.GONE
        showTempo()
        tick(tl, steps)
    }

    private fun stop() {
        player.stop()
        playing = false
        setTreeEnabled(editor, true)
        playButton.text = "Tocar"; metroButton.text = "Metrònom"
        playButton.visibility = View.VISIBLE; metroButton.visibility = View.VISIBLE
        stepRows.forEach { Celmat.stepRow(it, false) }
        lastHighlight = -1
        showStatus("", "")
    }

    private var lastHighlight = -1

    private fun tick(tl: Timeline, steps: List<Step>) {
        if (!playing) return
        if (player.finished) { stop(); return }
        val b = player.beat
        if (b >= 0) {
            val (bar, inBar) = tl.barAndBeat(b)
            val s = player.step
            val where = "Compàs $bar · temps ${inBar + 1}"
            when {
                tl.inCountIn(b) -> showStatus("Entrada: ${inBar + 1}", " ")
                tl.metronomeOnly -> showStatus("Temps ${inBar + 1}", "Compàs $bar")
                else -> showStatus(if (s >= 0) stepName(steps[s]) else "", where)
            }
            if (s != lastHighlight) {
                highlight(lastHighlight, false)
                highlight(s, true)
                lastHighlight = s
            }
        }
        ui.postDelayed({ tick(tl, steps) }, 30)
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        menu.add(android.view.Menu.NONE, MENU_RENAME, 0, "Canvia el nom")
        menu.add(android.view.Menu.NONE, MENU_SHARE, 1, "Comparteix")
        menu.add(android.view.Menu.NONE, MENU_DELETE, 2, "Esborra")
        AboutMenu.create(this, menu); return true
    }

    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        when (item.itemId) {
            android.R.id.home -> { finish(); return true }
            MENU_RENAME -> { rename(); return true }
            MENU_SHARE -> { shareCurrent(); return true }
            MENU_DELETE -> { deleteCurrent(); return true }
        }
        return AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
    }

    override fun onPause() {
        if (playing) stop()
        if (!deleted) saveNow()
        super.onPause()
    }

    companion object {
        private const val MENU_RENAME = 40
        private const val MENU_SHARE = 41
        private const val MENU_DELETE = 42
    }
}
