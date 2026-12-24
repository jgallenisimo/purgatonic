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
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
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
    private lateinit var tempoText: TextView
    private lateinit var playButton: Button
    private lateinit var metroButton: Button
    private lateinit var currentName: TextView
    private val stepRows = mutableListOf<View>()
    private var playing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Drone.init(this); Drone.stop()          // l'acompanyament fa sonar els seus propis acords
        store = AccompanimentStore(File(filesDir, "acompanyaments.json"))
        saved = store.load()
        acc = saved.firstOrNull()?.copyDeep() ?: example()
        setScreen(buildUi(), mode = Modes.AUTO)
        Celmat.style(findViewById(android.R.id.content))
        AboutMenu.showVersionInTitle(this)
        if (savedInstanceState == null) handleIncoming(intent)
    }

    /** Una seqüència nova comença amb l'afinació, el La i l'amplitud que fas servir a la resta de l'app. */
    private fun fresh() = Accompaniment(natural = Drone.natural, a4 = Drone.a4, width = Drone.width)

    private fun example() = Accompaniment(name = "", natural = Drone.natural, a4 = Drone.a4, width = Drone.width, steps = mutableListOf(
        Step(2, Chords.byCode("m"), 4), Step(7, Chords.byCode("m"), 4),
        Step(9, Chords.byCode("7"), 4), Step(2, Chords.byCode("m"), 4)))

    private fun Accompaniment.copyDeep() = copy(steps = steps.toMutableList())

    // ---------------------------------------------------------------- pantalla

    private fun label(t: String) = TextView(this).apply { text = t; tag = Celmat.MUTED; setPadding(0, pad / 2, 0, 0) }

    private fun buildUi(): View {
        val top = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad, pad, pad) }
        editor = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        Celmat.card(editor)
        top.addView(editor)
        fillEditor()

        val bottom = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad / 2, pad, pad)
            Celmat.bottomPanel(this)
        }
        status = TextView(this).apply {
            textSize = 22f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER; minLines = 2
            setPadding(0, pad / 4, 0, pad / 4); text = "Prem «Tocar» o «Metrònom»"
        }
        bottom.addView(status)
        // Volums a la part fixa: es poden moure mentre sona (l'editor queda bloquejat).
        fun volumeRow(title: String, initial: Double, onChange: (Double) -> Unit) = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@AccompanimentActivity).apply { text = title; minWidth = (64 * dp).toInt() })
            addView(slider(initial, onChange), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        }
        // Lliscadors en decibels (Loudness), com a Tocar.
        bottom.addView(volumeRow("Acords", Loudness.position(player.chordVolume)) { player.chordVolume = Loudness.gain(it) })
        bottom.addView(volumeRow("Clic", Loudness.position(player.clickVolume)) { player.clickVolume = Loudness.gain(it) })
        val tempoRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun tempoButton(t: String, d: Int) = Button(this).apply { text = t; setOnClickListener { changeTempo(d) } }
        tempoRow.addView(tempoButton("−5", -5), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        tempoRow.addView(tempoButton("−1", -1), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        tempoText = TextView(this).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER }
        tempoRow.addView(tempoText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.6f))
        tempoRow.addView(tempoButton("+1", 1), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        tempoRow.addView(tempoButton("+5", 5), LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        bottom.addView(tempoRow)
        val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        metroButton = Button(this).apply { text = "Metrònom"; setOnClickListener { if (playing) stop() else play(metronomeOnly = true) } }
        playButton = Button(this).apply { text = "Tocar"; tag = Celmat.PRIMARY; setOnClickListener { if (playing) stop() else play(metronomeOnly = false) } }
        val h = (64 * dp).toInt()
        buttons.addView(metroButton, LinearLayout.LayoutParams(0, h, 1f))
        buttons.addView(playButton, LinearLayout.LayoutParams(0, h, 2f))
        bottom.addView(buttons)
        showTempo()

        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(ScrollView(this).apply { addView(top) },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        screen.addView(bottom)
        return screen
    }

    /** Omple (o torna a omplir) l'editor amb l'acompanyament actual. */
    private fun fillEditor() {
        editor.removeAllViews()

        currentName = TextView(this).apply { textSize = 18f; typeface = Typeface.DEFAULT_BOLD }
        editor.addView(currentName)
        showCurrentName()
        fun fileButton(t: String, f: () -> Unit) = Button(this).apply { text = t; setOnClickListener { f() } }
        fun weight() = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        // Tres botons a dalt i dos a baix, perquè «Comparteix» hi càpiga sencer.
        val fileRow1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fileRow1.addView(fileButton("Obre (${saved.size})") { openDialog() }, weight())
        fileRow1.addView(fileButton("Nou") { acc = fresh(); fillEditor() }, weight())
        fileRow1.addView(fileButton("Desa") { saveCurrent() }, weight())
        editor.addView(fileRow1)
        val fileRow2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fileRow2.addView(fileButton("Comparteix") { shareCurrent() }, weight())
        fileRow2.addView(fileButton("Esborra") { deleteCurrent() }, weight())
        editor.addView(fileRow2)

        editor.addView(label("Nom"))
        editor.addView(EditText(this).apply {
            setText(acc.name); hint = "Per exemple: Bach, preludi 1"; setSingleLine()
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { acc.name = s.toString(); showCurrentName() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        })

        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(column("Compàs", choiceSpinner(this, Meter.entries, { it.label }, acc.meter.ordinal) { acc.meter = it; if (::tempoText.isInitialized) showTempo() }))
        row1.addView(column("Compassos d'entrada", choiceSpinner(this, listOf(0, 1, 2), { "$it" }, acc.countInBars) { acc.countInBars = it }))
        editor.addView(row1)
        val row2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row2.addView(CheckBox(this).apply { text = "Repetir en bucle"; isChecked = acc.loop; setOnCheckedChangeListener { _, c -> acc.loop = c } },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        row2.addView(CheckBox(this).apply { text = "Clic"; isChecked = acc.click; setOnCheckedChangeListener { _, c -> acc.click = c } },
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        editor.addView(row2)

        val row3 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row3.addView(column("Afinació", choiceSpinner(this, listOf(false, true), { if (it) "NATURAL" else "TEMPERADA" }, if (acc.natural) 1 else 0) { acc.natural = it }))
        row3.addView(column("La", choiceSpinner(this, listOf(440.0, 441.0, 442.0), { "${it.toInt()} Hz" }, listOf(440.0, 441.0, 442.0).indexOf(acc.a4).coerceAtLeast(0)) { acc.a4 = it }))
        editor.addView(row3)
        editor.addView(label("Amplitud"))
        editor.addView(choiceSpinner(this, Width.entries, { it.label }, acc.width.ordinal) { acc.width = it })

        editor.addView(label("Acords (durada en temps)").apply { typeface = Typeface.DEFAULT_BOLD; setPadding(0, pad, 0, 0) })
        stepsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        editor.addView(stepsBox)
        renderSteps()
        editor.addView(Button(this).apply {
            text = "Afegeix acord"
            setOnClickListener {
                if (acc.steps.size >= Limits.CHORDS) {
                    Toast.makeText(this@AccompanimentActivity, "El màxim són ${Limits.CHORDS} acords", Toast.LENGTH_SHORT).show(); return@setOnClickListener
                }
                acc.steps += acc.steps.lastOrNull() ?: Step(0, Chords.byCode("M"), acc.meter.beats)
                renderSteps()
            }
        })

        if (::tempoText.isInitialized) showTempo()
        Celmat.style(editor)
    }

    private fun column(title: String, v: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(label(title)); addView(v)
        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
    }

    private fun slider(initial: Double, onChange: (Double) -> Unit) = SeekBar(this).apply {
        max = 100; progress = (initial * 100).toInt()
        setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) = onChange(p / 100.0)
            override fun onStartTrackingTouch(s: SeekBar?) {}
            override fun onStopTrackingTouch(s: SeekBar?) {}
        })
    }

    /** Una fila per acord: nota i tipus; a sota, durada en temps i botó per treure'l. */
    private fun renderSteps() {
        stepsBox.removeAllViews()
        stepRows.clear()
        val types: List<ChordType?> = Chords.TYPES + listOf(null)
        acc.steps.forEachIndexed { i, st ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad / 2, pad / 4, pad / 2, pad / 4) }
            val line1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            line1.addView(TextView(this).apply { text = "${i + 1}."; minWidth = (28 * dp).toInt() })
            val noteSpinner: Spinner = choiceSpinner(this, (0 until 12).toList(), { NOTE_NAMES[it] }, st.root) { r ->
                acc.steps[i] = acc.steps[i].copy(root = r)
            }
            line1.addView(noteSpinner, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            line1.addView(choiceSpinner(this, types, { if (it == null) "silenci" else chordTypeLabel(it) }, types.indexOf(st.type)) { t ->
                acc.steps[i] = acc.steps[i].copy(type = t)
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 2f))
            row.addView(line1)

            val line2 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val beatsText = TextView(this).apply { textSize = 16f; gravity = Gravity.CENTER; maxLines = 1 }
            fun showBeats() { val n = acc.steps[i].beats; beatsText.text = if (n == 1) "1 temps" else "$n temps" }
            showBeats()
            val small = { LinearLayout.LayoutParams((52 * dp).toInt(), LinearLayout.LayoutParams.WRAP_CONTENT) }
            line2.addView(Button(this).apply { text = "−"; setOnClickListener {
                acc.steps[i] = acc.steps[i].copy(beats = (acc.steps[i].beats - 1).coerceAtLeast(1)); showBeats() } }, small())
            line2.addView(beatsText, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            line2.addView(Button(this).apply { text = "+"; setOnClickListener {
                acc.steps[i] = acc.steps[i].copy(beats = (acc.steps[i].beats + 1).coerceAtMost(Limits.BEATS)); showBeats() } }, small())
            line2.addView(Button(this).apply { text = "Treu"; maxLines = 1; setOnClickListener { acc.steps.removeAt(i); renderSteps() } },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = (8 * dp).toInt() })
            row.addView(line2)
            stepsBox.addView(row)
            stepRows += row
        }
        if (acc.steps.isEmpty()) stepsBox.addView(TextView(this).apply {
            text = "Cap acord: «Tocar» farà sonar només el clic."; setPadding(0, pad / 4, 0, pad / 4)
        })
        Celmat.style(stepsBox)
    }

    // ---------------------------------------------------------------- desar i obrir

    private fun showCurrentName() {
        val isSaved = saved.any { it.name == acc.name }
        currentName.text = when {
            acc.name.isBlank() -> "Seqüència nova (sense desar)"
            isSaved -> acc.name
            else -> "${acc.name} (sense desar)"
        }
    }

    /** Llista dels acompanyaments desats, per obrir-ne un, i opció d'importar-ne un fitxer. */
    private fun openDialog() {
        val b = AlertDialog.Builder(this).setTitle("Obre una seqüència")
        if (saved.isEmpty()) b.setMessage("Encara no n'hi ha cap de desat.")
        // Només el nom, una fila per seqüència separada per una línia; la que tens oberta, en taronja.
        var dialog: AlertDialog? = null
        if (saved.isNotEmpty()) {
            val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(pad, pad / 4, pad, 0) }
            saved.forEachIndexed { i, a ->
                if (i > 0) box.addView(View(this).apply { setBackgroundColor(getColor(R.color.celmat_line)) }, LinearLayout.LayoutParams(-1, 1))
                box.addView(TextView(this).apply {
                    text = a.name.ifBlank { "Sense nom" }; textSize = 18f
                    typeface = Celmat.font(this@AccompanimentActivity, if (a.name == acc.name) 600 else 400)
                    setTextColor(if (a.name == acc.name) Celmat.accent(context) else Celmat.ink(context))
                    setPadding(0, pad * 3 / 4, 0, pad * 3 / 4)
                    val ripple = android.util.TypedValue()
                    theme.resolveAttribute(android.R.attr.selectableItemBackground, ripple, true)
                    setBackgroundResource(ripple.resourceId)
                    setOnClickListener { acc = saved[i].copyDeep(); fillEditor(); dialog?.dismiss() }
                })
            }
            b.setView(ScrollView(this).apply { addView(box) })
        }
        b.setNeutralButton("Importa un fitxer") { _, _ ->
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            }, REQUEST_IMPORT)
        }
        dialog = b.setNegativeButton("Tanca", null).show()
    }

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

    @Deprecated("API d'Activity sense AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMPORT && resultCode == RESULT_OK) data?.data?.let { importFrom(it) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncoming(intent)
    }

    /** Fitxer rebut des d'una altra app (WhatsApp, correu, gestor de fitxers…). */
    private fun handleIncoming(intent: Intent?) {
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            @Suppress("DEPRECATION")
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
        if (uri != null) importFrom(uri, external = true)
        setIntent(Intent(this, AccompanimentActivity::class.java))     // no el tornis a importar
    }

    /** Obre un fitxer compartit: una seqüència programada es queda aquí; una del mode Manual va a Manual. */
    private fun importFrom(uri: Uri, external: Boolean = false) {
        val text = readSequenceFile(this, uri) ?: return
        if (importSession(this, text) { if (playing) stop(); if (external) finish() }) return
        val imported = AccompanimentFile.decode(text)
        if (imported == null) {
            Toast.makeText(this, "Aquest fitxer no és una seqüència de Purgatònic", Toast.LENGTH_LONG).show(); return
        }
        imported.name = Limits.cleanName(imported.name).ifEmpty { "Importada" }
        confirmImport(this, imported.name, imported.steps.size, Modes.AUTO) {
            if (playing) stop()
            imported.name = AccompanimentFile.uniqueName(imported.name, saved.map { it.name })
            saved += imported.copyDeep()
            saved.sortBy { it.name.lowercase() }
            store.save(saved)
            acc = imported
            fillEditor()
            Toast.makeText(this, "Importada i desada: ${imported.name}", Toast.LENGTH_LONG).show()
        }
    }

    private fun saveCurrent() {
        if (acc.name.isBlank()) { Toast.makeText(this, "Posa-li un nom abans de desar-lo", Toast.LENGTH_SHORT).show(); return }
        val i = saved.indexOfFirst { it.name == acc.name }
        if (i >= 0) saved[i] = acc.copyDeep() else saved += acc.copyDeep()
        saved.sortBy { it.name.lowercase() }
        store.save(saved)
        fillEditor()
        Toast.makeText(this, "Desat: ${acc.name}", Toast.LENGTH_SHORT).show()
    }

    private fun deleteCurrent() {
        val i = saved.indexOfFirst { it.name == acc.name }
        if (i < 0) { Toast.makeText(this, "Aquesta seqüència no està desada", Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(this)
            .setMessage("Vols esborrar «${acc.name}»?")
            .setPositiveButton("Esborra") { _, _ ->
                saved.removeAt(i); store.save(saved)
                acc = saved.firstOrNull()?.copyDeep() ?: fresh()
                fillEditor()
            }
            .setNegativeButton("Cancel·la", null)
            .show()
    }

    // ---------------------------------------------------------------- tocar

    private fun changeTempo(d: Int) {
        acc.tempo = (acc.tempo + d).coerceIn(Accompaniment.MIN_TEMPO, Accompaniment.MAX_TEMPO)
        player.tempo = acc.tempo.toDouble()          // s'aplica de seguida, també mentre sona
        showTempo()
    }

    private fun showTempo() {
        val unit = if (acc.meter.label.endsWith("/8")) "♪" else "♩"
        tempoText.text = "$unit = ${acc.tempo}"
    }

    private fun play(metronomeOnly: Boolean) {
        val steps = if (metronomeOnly) emptyList() else acc.steps.toList()
        val tl = Timeline(steps, acc.meter, acc.countInBars, acc.loop)
        val partials = steps.map { s -> s.type?.let { DroneDesign.chordPartials(Chord(s.root, it), acc.natural, acc.a4, acc.width) } }
        player.tempo = acc.tempo.toDouble()
        player.start(tl, partials, clickOn = metronomeOnly || acc.click || steps.isEmpty())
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
        stepRows.forEach { it.setBackgroundColor(0) }
        lastHighlight = -1
        status.text = "Prem «Tocar» o «Metrònom»"
    }

    private var lastHighlight = -1

    private fun tick(tl: Timeline, steps: List<Step>) {
        if (!playing) return
        if (player.finished) { stop(); status.text = "Final"; return }
        val b = player.beat
        if (b >= 0) {
            val (bar, inBar) = tl.barAndBeat(b)
            val s = player.step
            status.text = when {
                tl.inCountIn(b) -> "Entrada: ${inBar + 1}"
                tl.metronomeOnly -> "Compàs $bar · temps ${inBar + 1}"
                else -> "Compàs $bar · temps ${inBar + 1}\n${if (s >= 0) steps[s].label else ""}"
            }
            if (s != lastHighlight) {
                stepRows.getOrNull(lastHighlight)?.setBackgroundColor(0)
                stepRows.getOrNull(s)?.setBackgroundColor(Celmat.accentSoft(this))
                lastHighlight = s
            }
        }
        ui.postDelayed({ tick(tl, steps) }, 30)
    }

    companion object { private const val REQUEST_IMPORT = 7 }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean { Modes.addSettings(menu); AboutMenu.create(menu); return true }

    override fun onOptionsItemSelected(item: android.view.MenuItem) =
        Modes.handleSettings(this, item) || AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)

    override fun onPause() {
        if (playing) stop()
        super.onPause()
    }
}
