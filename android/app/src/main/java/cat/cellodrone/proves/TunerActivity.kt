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
        dialCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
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
        // Globus de les marques (sense finestra que s'hagi de tancar), a sobre de tot.
        val frame = android.widget.FrameLayout(this)
        frame.addView(screen, android.widget.FrameLayout.LayoutParams(-1, -1))
        balloon = TextView(this).apply {
            textSize = 16f; gravity = Gravity.CENTER; visibility = View.GONE; elevation = 8 * dp
            setPadding(px(18), px(12), px(18), px(12))
        }
        frame.addView(balloon, android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = px(20); leftMargin = px(16); rightMargin = px(16)
        })
        setScreen(frame, mode = mode, tuner = true)
        AboutMenu.showVersionInTitle(this)
        Celmat.style(findViewById(android.R.id.content))
        fillList(Tonality.ROOTS[initial])
        setChallenge(Drone.prefs.getBoolean(PREF_CHALLENGE, false))
    }

    private fun fillList(root: Tonality.Root) {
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
        // Repte amb qualsevol nota (Jordi, 29-12-2026), en verd igual que al dial: entre −0,5 i +0,5 cents
        // de l'objectiu triat (per exemple −14) o, si no n'hi ha, de la nota temperada.
        streak(step != null && abs(step - (targetCents ?: 0.0)) <= Records.GREEN_CENTS, "${r.noteName}${r.octave}")
    }

    // ---------------------------------------------------------------- repte

    private lateinit var timerText: TextView
    private lateinit var challengeButton: Button
    private var challengeOn = false
    private var greenSince = 0L          // 0 = ara no és en verd
    private var greenNote = ""

    private var targetCents: Double? = null
    private var targetLabel = "0"

    private fun setTarget(cents: Double?, name: String?) {
        dial.setTarget(cents, name)
        streak(false, null)                  // canviar la referència tanca el temps que corria
        targetCents = cents
        val c = (cents ?: 0.0).roundToInt()
        targetLabel = if (c > 0) "+$c" else if (c < 0) "−${-c}" else "0"
    }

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
        val best = Records.top(Records.load(Drone.prefs)).firstOrNull()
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
        val r = Record(ms, greenNote, targetLabel, System.currentTimeMillis())
        val res = Records.insert(Records.load(Drone.prefs), r)
        showTimer(0L)
        if (res.absolute < 0 && res.inNote < 0) return
        Records.save(Drone.prefs, res.list)
        val text = when {
            res.absolute == 0 -> "🏆  Rècord!  ${r.seconds} · ${r.note}"
            res.absolute > 0 -> "${r.seconds} · ${r.note} · ${ordinal(res.absolute + 1)} del rànquing"
            else -> "${r.seconds} · ${ordinal(res.inNote + 1)} de ${r.note}"
        }
        showBalloon(text, gold = res.absolute == 0, r = r, place = place(res, r))
    }

    private fun ordinal(n: Int) = when (n) { 1 -> "1r"; 2 -> "2n"; 3 -> "3r"; 4 -> "4t"; else -> "${n}è" }

    private fun place(res: Records.Result, r: Record): String? = when {
        res.absolute == 0 -> "el meu rècord"
        res.absolute > 0 -> "${ordinal(res.absolute + 1)} del meu rànquing"
        res.inNote >= 0 -> "${ordinal(res.inNote + 1)} amb el ${r.note}"
        else -> null
    }

    private lateinit var balloon: TextView
    private lateinit var dialCard: LinearLayout
    private val hideBalloon = Runnable { balloon.animate().alpha(0f).setDuration(250).withEndAction { balloon.visibility = View.GONE } }

    /** Globus amb la marca: daurat i 4 s si és rècord, normal i 2,5 s si no. Tocar-lo la comparteix. */
    private fun showBalloon(text: String, gold: Boolean, r: Record, place: String?) {
        balloon.removeCallbacks(hideBalloon)
        balloon.text = "$text\nToca per compartir-ho"
        balloon.setTextColor(if (gold) 0xFF3A2A00.toInt() else Celmat.ink(this))
        balloon.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 22 * dp
            if (gold) {
                colors = intArrayOf(0xFFFFE08A.toInt(), 0xFFE0A526.toInt())
                orientation = android.graphics.drawable.GradientDrawable.Orientation.TL_BR
                setStroke(px(2), 0xFFB8860B.toInt())
            } else { setColor(getColor(R.color.celmat_card)); setStroke(px(1), getColor(R.color.celmat_line)) }
        }
        balloon.setOnClickListener { share(r, place) }
        balloon.alpha = 0f; balloon.visibility = View.VISIBLE
        // A sota del dial, sobre el comptador, perquè no tapi els cents.
        balloon.post {
            val f = IntArray(2).also { (balloon.parent as View).getLocationInWindow(it) }
            val c = IntArray(2).also { dialCard.getLocationInWindow(it) }
            balloon.translationY = (c[1] - f[1] + dialCard.height - balloon.height + px(10)).toFloat().coerceAtLeast(0f)
        }
        balloon.animate().alpha(1f).setDuration(200).start()
        balloon.postDelayed(hideBalloon, if (gold) 4000L else 2500L)
    }

    /** Comparteix la marca com a imatge (no es pot falsejar escrivint); el text només diu on baixar l'app. */
    private fun share(r: Record, place: String? = null) {
        val uri = ShareProvider.publishBytes(this, "purgatonic-repte.png", ShareCard.png(this, r, place))
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_TEXT, r.shareText())
            clipData = android.content.ClipData.newRawUri("", uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(android.content.Intent.createChooser(send, "Comparteix la marca"))
    }

    private fun showRanking() {
        val list = Records.load(Drone.prefs)
        val dialog = android.app.AlertDialog.Builder(this)
        dialog.setView(RankingView.build(this, list) { r, place -> share(r, place) })
        if (list.isNotEmpty()) dialog.setNeutralButton("Esborra'l") { _, _ ->
            android.app.AlertDialog.Builder(this).setMessage("Vols esborrar tot el rànquing?")
                .setPositiveButton("Esborra") { _, _ -> Records.save(Drone.prefs, emptyList()); showTimer(0L) }
                .setNegativeButton("Cancel·la", null).show()
        }
        dialog.setPositiveButton("Tanca", null).show()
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
