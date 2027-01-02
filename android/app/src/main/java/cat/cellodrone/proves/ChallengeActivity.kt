package cat.cellodrone.proves

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * La part comuna dels reptes d'escales (ScaleActivity) i d'arpegis (ArpeggioActivity), segons Jordi, 30-12-2026. Es tria
 * què es toca i la dificultat; l'alumne ho toca pujant i baixant i l'app segueix nota a nota quina part del temps és en
 * verd. En acabar: percentatge, estrelles, notes que tendeixen a anar altes o baixes, millor marca, i una targeta.
 * Cada repte només hi posa les seves notes, els seus selectors, els seus textos i com es comparen les marques.
 */
abstract class ChallengeActivity : Activity() {
    /** Prefix de tot el que es desa d'aquest repte («escales», «arpegis»). */
    protected abstract val store: String
    /** El nom del repte, a la barra de dalt. */
    protected abstract val name: String
    protected abstract val texts: Texts
    class Texts(val instruction: String, val half: String, val first: String, val bestBalloon: String,
                val rankingSubtitle: String, val rankingEmpty: String, val erase: String, val file: String)

    /** Llegeix de les preferències el que és propi del repte. */
    protected abstract fun loadChoices()
    /** Els selectors propis: row és la fila de la tonalitat, i card la targeta que la conté (ja hi és afegida). */
    protected abstract fun addChooser(row: LinearLayout, card: LinearLayout)
    protected abstract fun sequence(start: Int, octaves: Int): List<Scales.Step>
    /** El que es veu abans de començar, si les octaves es detecten soles. */
    protected abstract val shortTitle: String
    protected abstract fun title(octaves: Int): String
    protected open val detail: String get() = ""
    protected abstract fun key(start: Int, octaves: Int): String
    /** Si una marca desada és de la mateixa categoria que el que hi ha triat ara (per dir la millor abans de començar). */
    protected abstract fun sameCategory(r: Scales.Result): Boolean
    /** La marca anterior amb què es compara la nova. */
    protected abstract fun previousBest(all: List<Scales.Result>, r: Scales.Result): Scales.Result?
    /** Si no es pot començar, per què. */
    protected open val blocked: String? get() = null
    /** Un text per a la nota d'ara (l'arpegi que sona), o null. */
    protected open fun nowPlaying(st: Scales.Step): String? = null
    /** Etiqueta davant de la primera nota de cada grup de la tira, o null. */
    protected open fun groupLabel(group: Int): String? = null
    /** Noms dels grups al resultat (arpegi per arpegi); buit si no n'hi ha. */
    protected open val groupNames: List<String> get() = emptyList()
    /** El que es tria a dalt del rànquing (vegeu ScaleRankingView), o null. */
    protected open val rankingHeader: ((LinearLayout, ((Scales.Result) -> Boolean) -> Unit) -> Unit)? get() = null
    /** Les marques de cada part d'un repte combinat, que també es desen (arpegis: una per grup, en ordre); si no, cap. */
    protected open fun partResults(t: Scales.Tracker, start: Int, octaves: Int, at: Long): List<Scales.Result> = emptyList()

    private val dp get() = resources.displayMetrics.density
    protected fun px(v: Int) = (v * dp).toInt()
    protected val prefs get() = Drone.prefs

    private lateinit var dial: TunerDial
    private lateinit var status: TextView
    private lateinit var live: TextView
    /** En acabar, sota el missatge: les estrelles; i a partir del 95 %, l'enhorabona en lloc del missatge. */
    private lateinit var starsLine: TextView
    private lateinit var congrats: TextView
    private lateinit var strip: LinearLayout
    private lateinit var stripScroll: HorizontalScrollView
    private lateinit var startButton: Button
    private lateinit var resultBox: LinearLayout
    private lateinit var micNote: TextView
    private lateinit var body: ScrollView

    protected var root = Tonality.ROOTS[0]
        private set
    private var startOctave = 2
    private var octaves = 1
    protected var level = Scales.LEVELS[0]
        private set
    protected var natural = Drone.DEFAULT_NATURAL
        private set

    private var steps: List<Scales.Step> = emptyList()
    /** Mentre es toca (vegeu Scales.Session); null quan no. */
    private var session: Scales.Session? = null
    /** La que es mostra a la tira (la que mana mentre es toca; l'escala feta en acabar). */
    private var shown: Scales.Session.Cand? = null
    private val tracker get() = shown?.t
    private val cands get() = session
    private var mic: TunerMic? = null
    private var lastAt = 0L
    private lateinit var trend: TrendBar
    private lateinit var notesZone: LinearLayout
    private lateinit var choicesCard: View
    private lateinit var dialCard: LinearLayout

    /** Quan la targeta del dial es pot tocar per començar, porta la vora taronja. */
    private fun cardReady(on: Boolean) {
        val pads = intArrayOf(dialCard.paddingLeft, dialCard.paddingTop, dialCard.paddingRight, dialCard.paddingBottom)
        dialCard.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 14 * dp; setColor(getColor(R.color.celmat_card))
            setStroke(px(if (on) 2 else 1), if (on) Celmat.accent(this@ChallengeActivity) else getColor(R.color.celmat_line))
        }
        dialCard.setPadding(pads[0], pads[1], pads[2], pads[3])
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Drone.init(this); Drone.stop()
        root = Tonality.ROOTS[prefs.getInt(pref("fonamental"), prefs.getInt("afinador_fonamental", 0)).coerceIn(0, 11)]
        startOctave = Scales.START_OCTAVES.getOrElse(prefs.getInt(pref("octava"), 0)) { Scales.AUTO }
        octaves = Scales.OCTAVES.getOrElse(prefs.getInt(pref("octaves"), 0)) { Scales.AUTO }
        level = Scales.LEVELS.getOrElse(prefs.getInt(pref("nivell"), 0)) { Scales.LEVELS[0] }
        natural = prefs.getBoolean(pref("natural"), Drone.DEFAULT_NATURAL)
        loadChoices()
        Rankings.refresh(this)          // només si ja es participa en algun rànquing: quines marques hi encaixen ara

        val top = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), 0) }
        dialCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        Celmat.card(dialCard)
        dialCard.setPadding(0, px(4), 0, 0)
        dial = TunerDial(this).apply { tau = 0.22; compact = true; zones = true }        // més suau que a l'afinador (Jordi)
        dialCard.addView(dial, LinearLayout.LayoutParams(-1, -2))
        status = TextView(this).apply { textSize = 16f; gravity = Gravity.CENTER; setTypeface(typeface, Typeface.BOLD); setPadding(px(12), 0, px(12), 0) }
        dialCard.addView(status)
        congrats = TextView(this).apply { tag = Celmat.KEEP; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(px(12), px(8), px(12), px(9)); golden(this, 14) }
        dialCard.addView(congrats, LinearLayout.LayoutParams(-1, -2).apply { leftMargin = px(14); rightMargin = px(14) })
        starsLine = TextView(this).apply { tag = Celmat.KEEP; textSize = 30f; gravity = Gravity.CENTER; maxLines = 1; includeFontPadding = false; visibility = View.GONE; setPadding(0, px(5), 0, px(3)) }
        dialCard.addView(starsLine, LinearLayout.LayoutParams(-1, -2))
        live = TextView(this).apply { textSize = 13f; gravity = Gravity.CENTER; tag = Celmat.MUTED; setPadding(px(12), 0, px(12), px(2)) }
        dialCard.addView(live)
        trend = TrendBar(this)
        // Zona de les notes: tocar-la no comença el repte, i s'hi pot lliscar des de qualsevol punt (Jordi, 30-12-2026).
        notesZone = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(0, px(8), 0, px(8)) }
        notesZone.addView(trend, LinearLayout.LayoutParams(-1, -2))
        strip = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(px(10), px(4), px(10), 0) }
        stripScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; addView(strip) }
        notesZone.addView(stripScroll)
        @Suppress("ClickableViewAccessibility")
        notesZone.setOnTouchListener { _, e -> stripScroll.onTouchEvent(e); true }
        dialCard.addView(notesZone, LinearLayout.LayoutParams(-1, -2))
        micNote = TextView(this).apply { tag = Celmat.MUTED; textSize = 13f; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(px(16), px(4), px(16), 0) }
        dialCard.addView(micNote)
        top.addView(dialCard, LinearLayout.LayoutParams(-1, -2))
        // La targeta del dial és el botó per començar (Jordi, 30-12-2026); mentre es toca no fa res.
        dialCard.isClickable = true
        dialCard.foreground = getDrawable(android.R.drawable.list_selector_background)
        dialCard.setOnClickListener { if (cands == null) start() }

        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(10), px(16), px(16)) }
        choicesCard = choices()
        content.addView(choicesCard, LinearLayout.LayoutParams(-1, -2))
        startButton = Button(this).apply { tag = Celmat.PRIMARY; setOnClickListener { if (cands == null) start() else end(manual = true) } }
        content.addView(startButton, LinearLayout.LayoutParams(-1, px(52)).apply { topMargin = px(10) })
        resultBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        content.addView(resultBox, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(10) })
        content.addView(moreCard(), LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(10) })
        body = ScrollView(this).apply { addView(content) }

        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(top)
        screen.addView(body, LinearLayout.LayoutParams(-1, 0, 1f))
        // Globus de les marques, com al repte de l'afinador: sense finestra que s'hagi de tancar.
        val frame = android.widget.FrameLayout(this)
        frame.addView(screen, android.widget.FrameLayout.LayoutParams(-1, -1))
        balloon = TextView(this).apply {
            textSize = 16f; gravity = Gravity.CENTER; visibility = View.GONE; elevation = 8 * dp
            setPadding(px(18), px(12), px(18), px(12))
        }
        frame.addView(balloon, android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = px(20); leftMargin = px(16); rightMargin = px(16)
        })
        setScreen(frame, section = Section.CHALLENGES, inner = name)
        Celmat.style(findViewById(android.R.id.content))
        prepare()
    }

    /** Fila de botons on només un està triat (afinació, dificultat). */
    protected fun <T> segmented(items: List<T>, label: (T) -> String, selected: T, onPick: (T) -> Unit): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false }
        val buttons = items.map { item ->
            Button(this).apply {
                text = label(item); isAllCaps = false; maxLines = 2; setPadding(px(2), px(2), px(2), px(2))
                setAutoSizeTextTypeUniformWithConfiguration(10, 15, 1, android.util.TypedValue.COMPLEX_UNIT_SP)
            }
        }
        fun paint(sel: T) = buttons.forEachIndexed { k, b -> Celmat.button(b, items[k] == sel) }
        buttons.forEachIndexed { k, b ->
            b.setOnClickListener { paint(items[k]); onPick(items[k]) }
            row.addView(b, LinearLayout.LayoutParams(0, px(if (label(items[k]).contains('\n')) 56 else 44), 1f).apply { if (k < items.lastIndex) rightMargin = px(4) })
        }
        row.post { paint(selected) }
        return row
    }

    protected open fun rootChanged() {}
    protected open fun onStarted() {}
    private fun pref(name: String) = "${store}_$name"
    private val stored get() = Scales.load(prefs, pref("resultats"))
    /** Les marques que compten. Les de sota del 50 % d'abans de la prova 20 continuen desades, però no surten enlloc. */
    protected val results get() = stored.filter { it.counts }
    private fun saveResults(list: List<Scales.Result>) = Scales.save(prefs, list, pref("resultats"))

    /** El que es tria cada vegada, a mà i a la vista: escala o arpegis, afinació i dificultat. */
    private fun choices(): View {
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        Celmat.card(card)
        card.setPadding(px(12), px(8), px(12), px(10))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        row.addView(SelectorBox.apply(choiceSpinner(this, "Primera nota", Tonality.ROOTS, { it.name.replaceFirstChar { c -> c.uppercase() } }, root.pc, tight = true) {
            if (it != root) { root = it; prefs.edit().putInt(pref("fonamental"), it.pc).apply(); rootChanged(); prepare() } }),
            LinearLayout.LayoutParams(0, px(48), 3f).apply { rightMargin = px(6) })
        card.addView(row)
        addChooser(row, card)
        fun caption(t: String) = card.addView(TextView(this).apply { text = t; textSize = 13f; tag = Celmat.MUTED; setPadding(px(4), px(8), 0, px(4)) })
        caption("Afinació")
        card.addView(segmented(listOf(false, true), ::tuningName, natural) {
            natural = it; prefs.edit().putBoolean(pref("natural"), it).apply(); prepare() })
        caption("Dificultat")
        card.addView(segmented(Scales.LEVELS, { "${it.name}\n±${Scales.fmt(it.cents)}" }, level) {
            level = it; prefs.edit().putInt(pref("nivell"), Scales.LEVELS.indexOf(it)).apply(); prepare() })
        card.addView(Button(this).apply { text = "🏆  Les meves marques"; setOnClickListener { showRanking() } },
            LinearLayout.LayoutParams(-1, px(48)).apply { topMargin = px(10) })
        return card
    }

    /** Opcions que gairebé mai cal tocar: l'octava i les octaves (per defecte, les detecta l'app). */
    private fun moreCard(): View {
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        Celmat.card(card)
        card.setPadding(px(12), px(4), px(12), px(8))
        val inner = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        val head = TextView(this).apply {
            text = "Més opcions  ▾"; textSize = 15f; setPadding(px(4), px(10), 0, px(10))
            setOnClickListener { val open = inner.visibility != View.VISIBLE; inner.visibility = if (open) View.VISIBLE else View.GONE; text = if (open) "Més opcions  ▴" else "Més opcions  ▾" }
        }
        card.addView(head)
        fun row(label: String, spinner: View) = inner.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(TextView(this@ChallengeActivity).apply { text = label; textSize = 15f }, LinearLayout.LayoutParams(px(104), -2))
            addView(spinner, LinearLayout.LayoutParams(0, -2, 1f))
        })
        row("Comença a", choiceSpinner(this, "Comença a", Scales.START_OCTAVES, { o -> if (o == Scales.AUTO) "Detectar-ho" else "Octava $o" }, Scales.START_OCTAVES.indexOf(startOctave)) {
            startOctave = it; prefs.edit().putInt(pref("octava"), Scales.START_OCTAVES.indexOf(it)).apply(); prepare() })
        row("Octaves", choiceSpinner(this, "Octaves", Scales.OCTAVES, { if (it == Scales.AUTO) "Detectar-ho" else "$it" }, Scales.OCTAVES.indexOf(octaves)) {
            octaves = it; prefs.edit().putInt(pref("octaves"), Scales.OCTAVES.indexOf(it)).apply(); prepare() })
        card.addView(inner)
        return card
    }


    /** Escala o arpegis nous (o tornar-hi): es mostra la seqüència i es deixa a punt per començar. */
    protected fun prepare() {
        session = null; shown = null; trend.clear(); trend.visibility = View.GONE
        hideOutcome()
        choicesCard.visibility = View.VISIBLE
        val s0 = if (startOctave == Scales.AUTO) 2 else startOctave
        val o0 = if (octaves == Scales.AUTO) 1 else octaves
        steps = sequence(s0, o0)
        dial.low = if (steps.any { it.farTarget }) -60.0 else -TunerDial.RANGE      // amb la sèptima de dominant (−31) cal més lloc per sota
        dial.tolerance = level.cents
        dial.setTarget(null, null)
        status.text = if (octaves == Scales.AUTO || blocked != null) shortTitle else title(octaves)
        val best = results.filter(::sameCategory).maxByOrNull { it.percent }
        live.text = "Afinació ${tuningName(natural).lowercase()} · ${level.name}" + (best?.let { " · millor ${it.percent} %" } ?: "")
        startButton.visibility = View.GONE
        dial.idleText = blocked ?: "Toca aquí per començar"
        cardReady(blocked == null)
        dial.setReading(null, null)
        fillStrip()
    }

    private fun fillStrip() {
        strip.removeAllViews(); chips.clear()
        // Abans de sentir la primera nota, si l'octava es detecta sola, caselles buides (Jordi: cada instrument comença en un lloc).
        val blank = startOctave == Scales.AUTO && tracker?.started != true
        val n = if (blank) 8 else steps.size
        (0 until n).forEach { i ->
            if (!blank && (i == 0 || steps[i].group != steps[i - 1].group)) groupLabel(steps[i].group)?.let { g ->
                strip.addView(TextView(this).apply { text = g; textSize = 12f; tag = Celmat.MUTED; setTextColor(Celmat.muted(this@ChallengeActivity)); typeface = Celmat.font(this@ChallengeActivity, 600)
                    setPadding(px(if (i == 0) 2 else 8), 0, px(4), 0) }, LinearLayout.LayoutParams(-2, -2).apply { gravity = Gravity.CENTER_VERTICAL })
            }
            strip.addView(TextView(this).apply {
                chips += this
                text = if (blank) "" else steps[i].name; minWidth = px(36); textSize = 13f; gravity = Gravity.CENTER; setPadding(px(7), px(6), px(7), px(6))
            }, LinearLayout.LayoutParams(-2, -2).apply { rightMargin = px(3) })
            paintChip(i)
        }
    }

    /** Les notes de la tira, sense les etiquetes dels arpegis. */
    private val chips = mutableListOf<TextView>()

    private fun paintChip(i: Int) {
        val v = chips.getOrNull(i) ?: return
        val t = tracker
        val current = session != null && t != null && i == t.index && t.started
        val tone = if (t != null && t.started) t.stepTone(i) else null
        val heard = tone?.let { PitchColors.color(it, level.cents) }      // el color que hi ha predominat (Jordi)
        val (bg, fg) = when {
            heard != null -> heard to PitchColors.textOn(heard)
            t != null && t.started && i < t.index -> getColor(R.color.celmat_line) to Celmat.muted(this)
            else -> 0 to Celmat.ink(this)
        }
        v.setTextColor(fg)
        v.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 10 * dp; setColor(bg)
            if (current) setStroke(px(3), Celmat.ink(this@ChallengeActivity))   // la nota d'ara: vora gruixuda
            else setStroke(px(1), getColor(R.color.celmat_line))
        }
        if (current) currentColor = bg
    }
    /** Color amb què s'ha pintat la nota d'ara, per no repintar-la a cada lectura. */
    private var currentColor = 0

    /** «mi3» o, en natural, «mi3 −13,7». */
    private fun label(st: Scales.Step) = st.name + if (natural && st.cents != 0.0)
        "  ${if (st.cents > 0) "+" else "−"}${Scales.fmt(kotlin.math.abs(st.cents))}" else ""

    private fun start() {
        if (blocked != null) return
        balloon.removeCallbacks(hideBalloon); balloon.animate().cancel(); balloon.visibility = View.GONE   // el de la vegada anterior
        onStarted()
        resultBox.visibility = View.GONE
        hideOutcome()
        val starts = if (startOctave == Scales.AUTO) Scales.START_OCTAVES.filter { it != Scales.AUTO } else listOf(startOctave)
        val counts = if (octaves == Scales.AUTO) Scales.OCTAVES.filter { it != Scales.AUTO } else listOf(octaves)
        val s = Scales.Session(level.cents, starts, counts, ::sequence)
        session = s; shown = s.lead; steps = s.lead.t.steps
        trend.clear(); trend.visibility = View.VISIBLE
        choicesCard.visibility = View.GONE                // mentre es toca, només el que cal mirar
        startButton.text = "Acabar"; startButton.visibility = View.VISIBLE
        cardReady(false)
        dial.idleText = "Toca la primera nota"
        status.text = "Toca la primera nota: " + if (startOctave == Scales.AUTO) root.name else label(steps[0])
        live.text = texts.instruction
        dial.setTarget(steps[0].cents.takeIf { natural }, null)
        fillStrip()
    }

    // ---------------------------------------------------------------- lectures

    private fun onHz(hz: Double?) {
        val now = android.os.SystemClock.elapsedRealtime()
        val dt = if (lastAt == 0L) 21L else (now - lastAt).coerceIn(5L, 60L)
        lastAt = now
        val s = session
        if (s == null) return                   // abans de començar (o en acabar) no s'escolta res
        val old = shown!!.t
        val wasStarted = old.started
        val before = old.index
        s.feed(hz, Drone.a4, dt)
        val m = s.smoothed
        if (m == null) {
            if (s.misses >= 6) dial.setReading(null, null)
        } else {
            // El dial mostra la desviació respecte de la nota temperada, amb el nom de l'escala si és aquesta.
            val near = m.roundToInt()
            val r = Reading.of(Drone.a4 * Math.pow(2.0, (m - 69) / 12), Drone.a4)
            val now = s.lead.t.let { it.steps[it.index] }
            if (now.farTarget && now.hears(m)) dial.setReading(now.name, Math.round((m - now.midi) * 200) / 2.0)
            else dial.setReading(steps.firstOrNull { it.midi == near }?.name ?: "${r.noteName}${r.octave}", Math.round(r.cents * 2) / 2.0)
        }
        if (s.lead !== shown) { shown = s.lead; steps = s.lead.t.steps; fillStrip() }
        val t = s.lead.t
        if (!wasStarted && t.started) { status.text = "Endavant!"; fillStrip() }
        if (t !== old || t.index != before || (!wasStarted && t.started)) {
            paintChip(before); paintChip(t.index)
            chips.getOrNull(t.index)?.let { c -> stripScroll.smoothScrollTo((c.left - stripScroll.width / 2 + c.width / 2).coerceAtLeast(0), 0) }
            dial.setTarget(steps[t.index].cents.takeIf { natural }, null)
            status.text = (if (t.index < steps.lastIndex) "Ara: " else "Última: ") + label(steps[t.index])
            nowPlaying(steps[t.index])?.let { live.text = it }
        }
        if (t.started && t.stepTone(t.index)?.let { PitchColors.color(it, level.cents) } ?: 0 != currentColor) paintChip(t.index)
        if (t.started) { trend.set(t.percentNow, t.meanNow, level.cents) }
        if (s.ended) end(manual = false)
    }

    /** Acaba l'escala (sola en arribar al final, o amb el botó) i ensenya el resultat. */
    private fun end(manual: Boolean) {
        val running = session ?: return
        val c = running.pick()                          // l'escala feta
        val t = c.t
        session = null
        shown = c; steps = t.steps; fillStrip()         // la tira, amb els colors de l'escala feta
        choicesCard.visibility = View.VISIBLE
        startButton.visibility = View.GONE
        dial.idleText = "Toca aquí per tornar-hi"
        cardReady(true)
        if (!t.started) { prepare(); return }
        val now = System.currentTimeMillis()
        val result = t.result(title(c.octaves), level, now, key(c.start, c.octaves), detail)
        val all = results
        val previous = previousBest(all, result)
        val complete = t.index == steps.lastIndex
        val isBest = complete && result.counts && (previous == null || result.percent > previous.percent)
        val isAbsolute = complete && result.counts && Scales.isAbsolute(all, result)
        val parts = partResults(t, c.start, c.octaves, now)
        if (complete) saveResults(stored + (parts + result).filter { it.counts })    // només compta el que s'ha tocat sencer, a partir del 50 %
        status.text = if (complete) Praise.pick(result.percent, prefs.getString(pref("missatge"), null))
            .also { prefs.edit().putString(pref("missatge"), it).apply() } else texts.half
        live.text = "En verd: ${result.percent} %" + if (complete && !result.counts) " · rècords a partir del ${Scales.MIN_RECORD} %" else ""
        starsLine.text = stars(result.stars); starsLine.visibility = View.VISIBLE
        starsLine.contentDescription = "${result.stars} de ${Scales.STARS} estrelles"
        if (complete && result.percent >= Praise.CONGRATS) {
            congrats.text = android.text.SpannableStringBuilder().apply {
                append("🎉 Enhorabona! 🎉", android.text.style.RelativeSizeSpan(1.55f), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE); append("\n${status.text}")
            }
            status.visibility = View.GONE; congrats.visibility = View.VISIBLE
        }
        showResult(result, previous, isBest, complete, groupNames.mapIndexed { g, name ->
            // Copa si la part ha superat la seva marca d'abans.
            val beaten = complete && parts.getOrNull(g)?.takeIf { it.counts }?.let { p -> previousBest(all, p)?.let { p.percent > it.percent } } == true
            Triple(name, t.groupPercent(g), beaten) }, if (complete) parts + result else emptyList())
        when {
            isAbsolute -> showBalloon("🏆 Rècord absolut!\n${Arpeggios.nameAndOctaves(result)?.let { "${it.first}\n${it.second}" } ?: result.title} · ${level.name}\n${result.percent} % en verd", gold = true, r = result)
            isBest -> showBalloon("${texts.bestBalloon}\n${result.percent} % en verd", gold = false, r = result)
        }
        if (!manual) body.post { body.smoothScrollTo(0, 0) }
    }

    private fun hideOutcome() { starsLine.visibility = View.GONE; congrats.visibility = View.GONE; status.visibility = View.VISIBLE }

    /** Les fetes, daurades; les que falten, grises. */
    private fun stars(n: Int): CharSequence = android.text.SpannableStringBuilder().apply {
        (0 until Scales.STARS).forEach { i ->
            append("★", android.text.style.ForegroundColorSpan(if (i < n) GOLD else getColor(R.color.celmat_line)), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (i < Scales.STARS - 1) append(" ")
        }
    }

    /** El daurat dels rècords i de l'enhorabona. */
    private fun golden(v: TextView, corner: Int) {
        v.setTextColor(0xFF3A2A00.toInt()); v.typeface = Celmat.font(this, if (corner < 20) 600 else 400)
        v.background = android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(0xFFFFE08A.toInt(), GOLD)).apply {
            cornerRadius = corner * dp; setStroke(px(2), 0xFFB8860B.toInt())
        }
    }

    private lateinit var balloon: TextView
    private val hideBalloon = Runnable { balloon.animate().alpha(0f).setDuration(250).withEndAction { balloon.visibility = View.GONE } }

    /** Globus amb la marca: daurat i 4 s si és rècord absolut de la dificultat, normal i 2,5 s si no. Tocar-lo la comparteix. */
    private fun showBalloon(text: String, gold: Boolean, r: Scales.Result) {
        balloon.removeCallbacks(hideBalloon)
        balloon.text = "$text\nToca per compartir-ho"
        balloon.setTextColor(Celmat.ink(this))
        if (gold) golden(balloon, 22) else balloon.background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = 22 * dp; setColor(getColor(R.color.celmat_card)); setStroke(px(1), getColor(R.color.celmat_line))
        }
        balloon.setOnClickListener { share(r, true) }
        balloon.alpha = 0f; balloon.visibility = View.VISIBLE
        balloon.post {   // a sota de les estrelles i el percentatge, que no s'han de tapar
            val f = IntArray(2).also { (balloon.parent as View).getLocationInWindow(it) }
            val c = IntArray(2).also { notesZone.getLocationInWindow(it) }
            balloon.translationY = (c[1] - f[1] - (balloon.layoutParams as android.widget.FrameLayout.LayoutParams).topMargin + px(4)).toFloat().coerceAtLeast(0f)
        }
        balloon.animate().alpha(1f).setDuration(200).start()
        balloon.postDelayed(hideBalloon, if (gold) 4000L else 2500L)
    }

    private fun showResult(r: Scales.Result, previous: Scales.Result?, isBest: Boolean, complete: Boolean, groups: List<Triple<String, Int, Boolean>>, played: List<Scales.Result>) {
        resultBox.removeAllViews()
        val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL }
        Celmat.card(card)
        card.setPadding(px(16), px(14), px(16), px(14))
        val starsView = TextView(this).apply {
            tag = Celmat.KEEP; text = stars(r.stars); contentDescription = "${r.stars} de ${Scales.STARS} estrelles"; textSize = 34f; gravity = Gravity.CENTER
        }
        card.addView(starsView)
        card.addView(TextView(this).apply {
            text = "${r.percent} % en verd"; textSize = 30f; setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = when {
                !complete -> "No has arribat al final: aquesta no es guarda."
                !r.counts && Rankings.fitting(this@ChallengeActivity, played).isNotEmpty() -> "No arriba al ${Scales.MIN_RECORD} % per ser rècord teu, però la pots pujar."
                !r.counts -> "Per registrar la marca cal arribar al ${Scales.MIN_RECORD} %."
                isBest && previous != null -> "🏆 Nova millor marca! (abans ${previous.percent} %)"
                isBest -> texts.first
                else -> "La teva millor marca: ${previous?.percent} %"
            }
            textSize = 15f; gravity = Gravity.CENTER; setPadding(0, px(2), 0, px(8))
        })
        card.addView(TextView(this).apply {
            text = "Regularitat: ${r.regularity} %" + if (r.regularity < 80) " · fes totes les notes més iguals" else ""
            textSize = 14f; gravity = Gravity.CENTER; tag = Celmat.MUTED; setPadding(0, 0, 0, px(8))
        })
        if (r.tips.isNotEmpty()) {
            card.addView(TextView(this).apply { text = "Consells"; textSize = 15f; setTypeface(typeface, Typeface.BOLD); setPadding(0, px(4), 0, px(2)) },
                LinearLayout.LayoutParams(-1, -2))
            r.tips.forEach { card.addView(TextView(this).apply { text = "• $it"; textSize = 14f; setPadding(0, px(2), 0, px(2)) }, LinearLayout.LayoutParams(-1, -2)) }
        }
        if (groups.size > 1) {
            card.addView(TextView(this).apply { text = "Arpegi per arpegi"; textSize = 15f; setTypeface(typeface, Typeface.BOLD); setPadding(0, px(10), 0, px(4)) },
                LinearLayout.LayoutParams(-1, -2))
            groups.forEach { (name, percent, beaten) ->
                val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(2), 0, px(2)) }
                line.addView(Doors.OneLine(this, 15f).apply { text = name }, LinearLayout.LayoutParams(0, -2, 1f))
                line.addView(TextView(this).apply {
                    text = if (beaten) "🏆 $percent %" else "$percent %"; textSize = 15f; setTypeface(typeface, Typeface.BOLD); gravity = Gravity.END; maxLines = 1; setPadding(px(8), 0, 0, 0)
                    if (beaten) contentDescription = "$percent %, nova millor marca"
                }, LinearLayout.LayoutParams(-2, -2))
                card.addView(line, LinearLayout.LayoutParams(-1, -2))
            }
        }
        card.addView(TextView(this).apply { text = "Nota per nota"; textSize = 15f; setTypeface(typeface, Typeface.BOLD); setPadding(0, px(10), 0, px(4)) },
            LinearLayout.LayoutParams(-1, -2))
        r.notes.forEach { n ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, px(2), 0, px(2)) }
            line.addView(TextView(this).apply { text = n.name; textSize = 15f }, LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(TextView(this).apply {
                text = if (n.ms < Scales.HEARD_MS) "—" else "${n.percent} %"; textSize = 15f; setTypeface(typeface, Typeface.BOLD); gravity = Gravity.END
                setTextColor(if (n.ms < Scales.HEARD_MS) Celmat.muted(this@ChallengeActivity) else Celmat.ink(this@ChallengeActivity))
            }, LinearLayout.LayoutParams(px(64), -2))
            line.addView(TextView(this).apply {
                val c = n.meanCents
                text = if (n.ms < Scales.HEARD_MS) "" else (if (c >= 0.25) "+" else if (c <= -0.25) "−" else "") + Scales.fmt(Math.round(abs(c) * 2) / 2.0) + " c"
                textSize = 14f; tag = Celmat.MUTED; gravity = Gravity.END
            }, LinearLayout.LayoutParams(px(72), -2))
            card.addView(line, LinearLayout.LayoutParams(-1, -2))
        }
        if (complete) card.addView(Button(this).apply {
            text = "Comparteix"; tag = Celmat.PRIMARY; setOnClickListener { share(r, isBest) }
        }, LinearLayout.LayoutParams(-1, px(50)).apply { topMargin = px(12) })
        resultBox.addView(card)
        addUploads(played)
        Celmat.style(resultBox)
        resultBox.visibility = View.VISIBLE
    }

    /** «Puja-la si vols»: només els rànquings on encaixa el que s'acaba de tocar. Hi entren totes les marques, també les de sota del 50 %. */
    private fun addUploads(played: List<Scales.Result>) {
        val fits = Rankings.fitting(this, played)
        if (fits.isEmpty()) return
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        Celmat.card(box); box.setPadding(px(16), px(12), px(16), px(14))
        box.addView(TextView(this).apply { text = if (fits.any { it.second.size > 1 }) "Puja-les si vols" else "Puja-la si vols"; textSize = 15f; setTypeface(typeface, Typeface.BOLD) })
        fits.forEach { (m, list) ->
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, px(8), 0, 0) }
            val words = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            words.addView(TextView(this).apply { text = m.name; textSize = 16f })
            val note = TextView(this).apply { tag = Celmat.MUTED; textSize = 13f; text = if (list.size > 1) "${list.size} arpegis, cadascun a la seva llista" else Rankings.trialOf(list[0])!!.let { "${it.name} · ${it.octaves} ${if (it.octaves == 1) "octava" else "octaves"}" } }
            words.addView(note)
            line.addView(words, LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(Button(this).apply {
                text = "Puja"; tag = Celmat.PRIMARY
                setOnClickListener {
                    isEnabled = false; text = "Pujant…"
                    Rankings.upload(this@ChallengeActivity, m.id, list) { problem ->
                        if (problem != null) { note.text = problem; note.setTextColor(Celmat.ink(this@ChallengeActivity)) }
                        text = if (problem == null) "Pujada ✓" else if (problem == Rankings.WAITING) "A la cua" else "Puja"
                        if (problem == null && list.size > 1) text = "Pujades ✓"
                        isEnabled = problem != null && problem != Rankings.WAITING
                    }
                }
            }, LinearLayout.LayoutParams(px(104), px(46)).apply { leftMargin = px(10) })
            box.addView(line, LinearLayout.LayoutParams(-1, -2))
        }
        resultBox.addView(box, 0, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(10) })
    }

    internal fun rankingView(list: List<Scales.Result> = results) =
        ScaleRankingView.build(this, list, texts.rankingSubtitle, texts.rankingEmpty, rankingHeader) { r, best -> share(r, best) }

    private fun showRanking() {
        val list = results
        val dialog = android.app.AlertDialog.Builder(this)
        dialog.setView(rankingView(list))
        if (list.isNotEmpty()) dialog.setNeutralButton("Esborra'l") { _, _ ->
            android.app.AlertDialog.Builder(this).setMessage(texts.erase)
                .setPositiveButton("Esborra") { _, _ -> saveResults(emptyList()); prepare() }
                .setNegativeButton("Cancel·la", null).show()
        }
        dialog.setPositiveButton("Tanca", null).show()
    }

    private fun share(r: Scales.Result, best: Boolean) {
        val uri = ShareProvider.publishBytes(this, texts.file, ShareCard.scalePng(this, r, best))
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_TEXT, "Baixa Purgatònic gratis: ${ShareCard.DOWNLOAD}")
            clipData = android.content.ClipData.newRawUri("", uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(android.content.Intent.createChooser(send, "Comparteix el resultat"))
    }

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
        else { micNote.text = "El repte necessita el micròfon per sentir les notes. Pots donar-li permís als ajustos d'Android."; micNote.visibility = View.VISIBLE }
    }

    private fun startMic() {
        micNote.visibility = View.GONE
        if (mic == null) mic = TunerMic(this) { onHz(it) }
        mic?.start()
    }

    override fun onPause() {
        mic?.stop()
        if (cands != null) prepare()   // si se surt a mitja escala, no compta
        super.onPause()
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean { Modes.addSettings(menu); AboutMenu.create(this, menu); return true }

    override fun onOptionsItemSelected(item: android.view.MenuItem) =
        Modes.handleSettings(this, item, inner = true) || AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)

    companion object {
        private const val REQUEST_MIC = 51
        private const val GOLD = 0xFFE0A526.toInt()
    }
}
