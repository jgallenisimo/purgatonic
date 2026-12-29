package cat.cellodrone.proves

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Afinador (Jordi, 28-12-2026): ocupa tota la pantalla sota les pestanyes. A dalt, el dial recte (TunerDial);
 * a sota, la fonamental i els acords del PDF sobre aquella fonamental, amb la desviació de cada nota respecte
 * de la fonamental. Tocar una nota la posa com a objectiu al dial. El micròfon només s'obre aquí.
 */
class TunerActivity : Activity() {
    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()
    private lateinit var dial: TunerDial
    private lateinit var listBox: LinearLayout
    private lateinit var micNote: TextView
    private var mic: TunerMic? = null
    private var selected: Button? = null

    // Suavitzat de les lectures: mediana de les darreres, i silenci després de diverses lectures buides.
    private val recent = ArrayDeque<Double>()
    private var lastMidi = -1
    private var misses = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Drone.init(this); Drone.stop()      // el micròfon sentiria el so de l'app
        val mode = intent.getIntExtra("mode", Modes.FREE)

        val top = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), 0) }
        val dialCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        Celmat.card(dialCard)
        dialCard.setPadding(0, px(8), 0, px(8))
        dial = TunerDial(this)
        dialCard.addView(dial, LinearLayout.LayoutParams(-1, -2))
        micNote = TextView(this).apply {
            tag = Celmat.MUTED; textSize = 13f; gravity = Gravity.CENTER; visibility = View.GONE
            setPadding(px(16), 0, px(16), px(4))
        }
        dialCard.addView(micNote)
        top.addView(dialCard, LinearLayout.LayoutParams(-1, -2))

        // Repte: comptador del temps seguit en verd, i rànquing (es pot activar i desactivar).
        timerText = TextView(this).apply {
            textSize = 22f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD); setPadding(0, 0, 0, px(6))
        }
        dialCard.addView(timerText)
        val challengeRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(8), 0, 0) }
        challengeButton = Button(this).apply { setOnClickListener { setChallenge(!challengeOn) } }
        challengeRow.addView(challengeButton, LinearLayout.LayoutParams(0, px(48), 1f).apply { rightMargin = px(4) })
        challengeRow.addView(Button(this).apply { text = "Rànquing"; setOnClickListener { showRanking() } },
            LinearLayout.LayoutParams(0, px(48), 1f))
        top.addView(challengeRow)

        val rootRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(px(4), px(10), 0, px(4)) }
        rootRow.addView(TextView(this).apply { text = "Fonamental"; textSize = 16f; setPadding(0, 0, px(12), 0) })
        val prefs = Drone.prefs
        val initial = prefs.getInt(PREF_ROOT, 0).coerceIn(0, 11)
        rootRow.addView(choiceSpinner(this, Tonality.ROOTS, { it.name.replaceFirstChar { c -> c.uppercase() } }, initial) { r ->
            prefs.edit().putInt(PREF_ROOT, r.pc).apply()
            fillList(r)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(rootRow)
        top.addView(TextView(this).apply {
            text = "Desviació NATURAL de cada nota respecte de la fonamental, en cents. Toca una nota per posar-la al dial."
            tag = Celmat.MUTED; textSize = 13f; setPadding(px(4), 0, px(4), px(8))
        })

        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), 0, px(16), px(16)) }
        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(top)
        screen.addView(ScrollView(this).apply { addView(listBox) }, LinearLayout.LayoutParams(-1, 0, 1f))
        setScreen(screen, mode = mode, tuner = true)
        AboutMenu.showVersionInTitle(this)
        Celmat.style(findViewById(android.R.id.content))
        fillList(Tonality.ROOTS[initial])
        setChallenge(Drone.prefs.getBoolean(PREF_CHALLENGE, false))
    }

    private var rootPc = 0

    private fun fillList(root: Tonality.Root) {
        rootPc = root.pc
        streak(false, null)
        listBox.removeAllViews()
        selected = null; setTarget(null, null)
        Tonality.chords(root).forEachIndexed { i, ch ->
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            Celmat.card(card)
            card.setPadding(px(14), px(10), px(14), px(10))
            val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM }
            head.addView(TextView(this).apply { text = ch.symbol; textSize = 17f; setTypeface(typeface, Typeface.BOLD) })
            head.addView(TextView(this).apply { text = "  ${ch.spoken}"; textSize = 13f; tag = Celmat.MUTED })
            card.addView(head)
            val chips = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(6), 0, 0) }
            ch.notes.forEach { n ->
                val c = n.cents.roundToInt()
                val label = "${n.name}\n${if (c > 0) "+$c" else if (c < 0) "−${-c}" else "0"}"
                // Dues línies: la nota i, a sota, la desviació que marcarà la línia verda del dial.
                chips.addView(Button(this).apply {
                    text = label; isAllCaps = false; maxLines = 2
                    setPadding(px(2), px(4), px(2), px(4))
                    setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
                    setOnClickListener { pick(this, n) }
                }, LinearLayout.LayoutParams(0, px(60), 1f).apply { rightMargin = px(4) })
            }
            repeat(5 - ch.notes.size) { chips.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f)) }   // mateixa amplada a totes les files
            card.addView(chips)
            listBox.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(if (i == 0) 0 else 8) })
        }
        Celmat.style(listBox)
    }

    /** Una nota tocada és l'objectiu del dial (una altra vegada: es treu). */
    private fun pick(b: Button, n: Tonality.Note) {
        selected?.let { Celmat.button(it, false) }
        if (selected === b) { selected = null; setTarget(null, null); return }
        selected = b
        Celmat.button(b, true)
        setTarget(n.cents, n.name)
    }

    private fun onHz(hz: Double?) {
        if (hz == null) {
            if (++misses >= 6) { recent.clear(); lastMidi = -1; shownStep = null; dial.setReading(null, null); streak(false, null) }
            return
        }
        misses = 0
        val r = Reading.of(hz, Drone.a4)
        // Nota nova: es comença de zero. Si no, mediana de les 5 darreres lectures (treu els salts sols).
        if (r.midi != lastMidi) { recent.clear(); lastMidi = r.midi; shownStep = null }
        recent.addLast(r.cents); if (recent.size > 5) recent.removeFirst()
        if (recent.size < 2) return
        val sorted = recent.sorted()
        val cents = if (sorted.size % 2 == 1) sorted[sorted.size / 2] else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        // Passos de mig cent (Jordi): l'agulla i el número salten de 0,5 en 0,5. Una mica d'histèresi perquè
        // no tremoli entre dos passos quan la nota cau just a la frontera.
        val q = shownStep
        if (q == null || abs(cents - q) > 0.35) shownStep = Math.round(cents * 2) / 2.0
        dial.setReading("${r.noteName}${r.octave}", shownStep)
        val step = shownStep
        // Repte només amb la fonamental triada (Jordi): la nota ha de ser aquesta i entre −0,5 i +0,5 cents.
        streak(step != null && (r.midi % 12) == rootPc && abs(step) <= Records.GREEN_CENTS, "${r.noteName}${r.octave}")
    }

    // ---------------------------------------------------------------- repte

    private lateinit var timerText: TextView
    private lateinit var challengeButton: Button
    private var challengeOn = false
    private var greenSince = 0L          // 0 = ara no és en verd
    private var greenNote = ""

    private fun setTarget(cents: Double?, name: String?) = dial.setTarget(cents, name)

    private fun setChallenge(on: Boolean) {
        challengeOn = on
        Drone.prefs.edit().putBoolean(PREF_CHALLENGE, on).apply()
        challengeButton.text = if (on) "Repte: activat" else "Repte: desactivat"
        Celmat.button(challengeButton, on)
        greenSince = 0L
        timerText.visibility = if (on) View.VISIBLE else View.GONE
        showTimer(0L)
    }

    private fun showTimer(ms: Long) {
        val best = Records.load(Drone.prefs).firstOrNull()
        timerText.text = "%.1f s".format(java.util.Locale.ROOT, ms / 1000.0).replace('.', ',') +
            (best?.let { "   ·   rècord ${it.seconds}" } ?: "")
        timerText.setTextColor(if (ms > 0) 0xFF2E9E5B.toInt() else Celmat.muted(this))
    }

    /** Porta el compte del temps seguit en verd. En acabar, si dura prou, entra al rànquing. */
    private fun streak(green: Boolean, note: String?) {
        if (!challengeOn) return
        val now = android.os.SystemClock.elapsedRealtime()
        if (green) {
            if (greenSince != 0L && note != greenNote) streak(false, null)   // una altra nota: el temps anterior es tanca
            if (greenSince == 0L) { greenSince = now; greenNote = note ?: "" }
            showTimer(now - greenSince)
            return
        }
        if (greenSince == 0L) return
        val ms = now - greenSince
        greenSince = 0L
        val list = Records.load(Drone.prefs)
        val r = Record(ms, greenNote, "0", System.currentTimeMillis())
        val (updated, pos) = Records.insert(list, r)
        if (pos >= 0) Records.save(Drone.prefs, updated)
        showTimer(0L)
        if (pos == 0) celebrate(r)
        else if (pos > 0) android.widget.Toast.makeText(this, "${r.seconds}: ${pos + 1}a posició del rànquing", android.widget.Toast.LENGTH_SHORT).show()
    }

    private fun celebrate(r: Record) {
        android.app.AlertDialog.Builder(this)
            .setTitle("Rècord nou: ${r.seconds}")
            .setMessage("Has mantingut el ${r.note} en verd (${r.target} cents) durant ${r.seconds} seguits.\n${r.date}")
            .setPositiveButton("Comparteix") { _, _ -> share(r) }
            .setNegativeButton("Tanca", null)
            .show()
    }

    private fun share(r: Record) {
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, r.shareText())
        }
        startActivity(android.content.Intent.createChooser(send, "Comparteix el rècord"))
    }

    private fun showRanking() {
        val list = Records.load(Drone.prefs)
        val b = android.app.AlertDialog.Builder(this).setTitle(if (list.isEmpty()) "Rànquing" else "Rànquing (toca un temps per compartir-lo)")
        if (list.isEmpty()) b.setMessage("Encara no hi ha cap temps. Activa el repte i mantén la fonamental entre −0,5 i +0,5 cents almenys 1 segon.")
        else {
            b.setItems(list.mapIndexed { i, r -> "${i + 1}. ${r.seconds} · ${r.note} (${r.target}) · ${r.date}" }.toTypedArray()) { _, i -> share(list[i]) }
            b.setNeutralButton("Esborra'l") { _, _ ->
                android.app.AlertDialog.Builder(this).setMessage("Vols esborrar tot el rànquing?")
                    .setPositiveButton("Esborra") { _, _ -> Records.save(Drone.prefs, emptyList()); showTimer(0L) }
                    .setNegativeButton("Cancel·la", null).show()
            }
        }
        b.setNegativeButton("Tanca", null).show()
    }

    private var shownStep: Double? = null

    // ---------------------------------------------------------------- micròfon

    override fun onResume() {
        super.onResume()
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) startMic()
        else requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), REQUEST_MIC)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_MIC) return
        if (grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) startMic()
        else {
            micNote.text = "L'afinador necessita el micròfon per sentir la nota. Pots donar-li permís als ajustos d'Android."
            micNote.visibility = View.VISIBLE
        }
    }

    private fun startMic() {
        micNote.visibility = View.GONE
        if (mic == null) mic = TunerMic(this) { onHz(it) }
        mic?.start()
    }

    override fun onPause() {
        mic?.stop()
        streak(false, null)
        super.onPause()
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean { Modes.addSettings(menu); AboutMenu.create(this, menu); return true }

    override fun onOptionsItemSelected(item: android.view.MenuItem) =
        Modes.handleSettings(this, item) || AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)

    companion object {
        private const val REQUEST_MIC = 50
        private const val PREF_ROOT = "afinador_fonamental"
        private const val PREF_CHALLENGE = "afinador_repte"
    }
}
