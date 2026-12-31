package cat.cellodrone.proves

import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Repte d'arpegis (Jordi, 30-12-2026): els de Galamian i els de Flesch en una sola llista, on una lletra (G, F o G + F) diu
 * de quin sistema és cadascun; un de sol o uns quants seguits. Cada arpegi té les seves marques, que també s'actualitzen
 * quan es toca dins d'una seqüència; les seqüències es classifiquen per QUANTITAT. Tot el que no és propi dels arpegis és a
 * ChallengeActivity, compartit amb les escales.
 */
class ArpeggioActivity : ChallengeActivity() {
    private val all = Arpeggios.ALL
    private var sequenceMode = false
    private var one = all[0]
    private val many = sortedSetOf<Int>()          // números dels triats per a la seqüència
    private lateinit var chooser: LinearLayout
    /** La llista es plega en triar-ne un de sol, i en començar una seqüència (perquè el resultat quedi a prop); s'obre tocant el títol. */
    private var listOpen = true

    private val chosen: List<Arpeggios.Arp> get() = if (sequenceMode) Arpeggios.ordered(all.filter { it.number in many }) else listOf(one)

    override val store = "arpegis"
    override val name = "Arpegis"
    override val texts = Texts(
        instruction = "Puja i baixa cada arpegi, sempre des de la mateixa nota", half = "Arpegis a mitges",
        first = "🏆 Primera marca en aquesta categoria", bestBalloon = "Millor marca en aquesta categoria",
        rankingSubtitle = "Toca una marca per compartir-la.",
        rankingEmpty = "Encara no hi ha cap marca.",
        erase = "Vols esborrar tot el rànquing d'arpegis?", file = "purgatonic-arpegis.png")

    override fun loadChoices() {
        if (!prefs.getBoolean("arpegis_unificats", false)) unifyResults()
        sequenceMode = prefs.getBoolean("arpegis_sequencia", false)
        listOpen = sequenceMode
        one = all.getOrElse(prefs.getInt("arpegis_un", 0)) { all[0] }
        val mask = prefs.getInt("arpegis_triats", ALL_MASK)
        all.filter { mask and (1 shl (it.number - 1)) != 0 }.mapTo(many) { it.number }
    }

    /** Un sol cop: les marques de les proves en què Galamian i Flesch eren reptes diferents (vegeu Arpeggios.unify). */
    private fun unifyResults() {
        val list = Arpeggios.unify(Scales.load(prefs, "arpegis_resultats"), Scales.load(prefs, "flesch_resultats"))
        prefs.edit().putBoolean("arpegis_unificats", true).putString("arpegis_resultats", Scales.text(list)).also { e ->
            prefs.all.keys.filter { it.startsWith("flesch_") }.forEach { e.remove(it) } }.apply()
    }

    private fun changed() {
        prefs.edit().putBoolean("arpegis_sequencia", sequenceMode).putInt("arpegis_un", all.indexOf(one))
            .putInt("arpegis_triats", many.fold(0) { m, n -> m or (1 shl (n - 1)) }).commit()      // al moment: la tria s'ha de recordar encara que es tanqui l'app de cop
        prepare()
    }

    override fun addChooser(row: LinearLayout, card: LinearLayout) {
        row.addView(segmented(listOf(false, true), ::modeName, sequenceMode) {
            sequenceMode = it; listOpen = it; fillChooser(); changed() }, LinearLayout.LayoutParams(0, -2, 6f))
        chooser = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        card.addView(chooser, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(8) })
        fillChooser()
    }
    private fun modeName(sequence: Boolean) = if (sequence) "Seqüència" else "Un arpegi"

    /** Els noms depenen de la tonalitat. */
    override fun rootChanged() = fillChooser()
    override fun onStarted() { if (listOpen) { listOpen = false; fillChooser() } }

    private fun words(size: Float = 15f, weight: Int = 400) = TextView(this).apply {
        tag = Celmat.KEEP; textSize = size; typeface = Celmat.font(this@ArpeggioActivity, weight); setTextColor(Celmat.ink(this@ArpeggioActivity))
    }
    /**
     * Un arpegi: el número, el nom, a sota les notes amb lletra més petita (Jordi, 31-12-2026) i, a la dreta, la lletra del
     * sistema. El nom i les notes s'encongeixen si no hi caben. mark: amb el lloc de la marca de triat a l'esquerra.
     */
    private inner class Line(mark: Boolean) {
        private fun text(size: Float) = Doors.OneLine(this@ArpeggioActivity, size).apply {
            tag = Celmat.KEEP; typeface = Celmat.font(this@ArpeggioActivity); setTextColor(Celmat.ink(this@ArpeggioActivity)); includeFontPadding = false }
        private val check = words()
        private val number = words()
        private val name = text(15f)
        private val notes = text(13f)
        private val systems = words(13f)
        val box = LinearLayout(this@ArpeggioActivity).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            val column = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL; addView(name, LinearLayout.LayoutParams(-1, -2)); addView(notes, LinearLayout.LayoutParams(-1, -2)) }
            fun wide(sp: Int) = (sp * resources.displayMetrics.density * resources.configuration.fontScale).toInt()
            if (mark) addView(check, LinearLayout.LayoutParams(wide(18), -2))
            addView(number, LinearLayout.LayoutParams(wide(27), -2))
            addView(column, LinearLayout.LayoutParams(0, -2, 1f)); addView(systems, LinearLayout.LayoutParams(-2, -2))
            listOf(check, number, systems).forEach { it.maxLines = 1 }
            listOf(notes, systems).forEach { it.setTextColor(Celmat.muted(context)) }
            systems.setPadding(px(6), 0, 0, 0)
            minimumHeight = px(52); isClickable = true; isFocusable = true
        }
        fun show(arp: Arpeggios.Arp, on: Boolean = false, strong: Boolean = true) {
            check.text = if (on) "✓" else ""; number.text = "${arp.number}."; name.text = arp.label(root); notes.text = arp.notes(root); systems.text = arp.systems
            listOf(check, number, name).forEach { it.typeface = Celmat.font(this@ArpeggioActivity, if (on) 600 else 400); it.setTextColor(if (strong) Celmat.ink(this@ArpeggioActivity) else Celmat.muted(this@ArpeggioActivity)) }
        }
    }

    /** La llista, la mateixa per a un de sol i per a la seqüència; canvia què passa en tocar una fila. */
    private fun fillChooser() {
        chooser.removeAllViews()
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val legend = words(13f).apply { text = "G  Galamian   ·   F  Flesch"; setTextColor(Celmat.muted(this@ArpeggioActivity)); setPadding(px(4), px(8), 0, 0) }
        val title = words(weight = 600)          // seqüència: quants n'hi ha de triats
        val picked = Line(mark = false)          // un arpegi: el triat
        val rows = mutableListOf<Pair<Arpeggios.Arp, Line>>()
        fun paint() {
            if (sequenceMode) title.text = (if (many.isEmpty()) "Cap de triat" else "${many.size} de ${all.size} triats") + if (listOpen) "  ▴" else "  ▾"
            else picked.show(one)
            list.visibility = if (listOpen) View.VISIBLE else View.GONE
            legend.visibility = if (listOpen || !sequenceMode) View.VISIBLE else View.GONE
            rows.forEach { (arp, row) ->
                val on = if (sequenceMode) arp.number in many else arp == one
                val box = row.box
                row.show(arp, on, strong = on || !sequenceMode)
                box.isSelected = on
                box.contentDescription = "${arp.label(root)}, ${arp.notes(root)}, ${arp.systems}, ${if (on) "triat" else "no triat"}"
                box.background = GradientDrawable().apply {
                    cornerRadius = 10 * resources.displayMetrics.density
                    setColor(if (on) Celmat.accentSoft(this@ArpeggioActivity) else 0)
                    setStroke(px(1), if (on) Celmat.accent(this@ArpeggioActivity) else getColor(R.color.celmat_line))
                }
            }
        }
        fun fold() { listOpen = !listOpen; paint() }
        if (sequenceMode) {
            val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            title.setPadding(0, px(12), 0, px(12)); title.setOnClickListener { fold() }
            head.addView(title, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = px(4) })
            listOf("Tots" to true, "Cap" to false).forEach { (name, every) ->
                head.addView(Button(this).apply {
                    text = name; Celmat.button(this, false)
                    setOnClickListener { many.clear(); if (every) all.mapTo(many) { it.number }; paint(); changed() }
                }, LinearLayout.LayoutParams(px(76), px(48)).apply { leftMargin = px(6) })
            }
            chooser.addView(head)
        } else chooser.addView(SelectorBox.apply(picked.box).apply { setPadding(px(12), px(5), px(34), px(5)); setOnClickListener { fold() } },
            LinearLayout.LayoutParams(-1, -2))
        all.forEach { arp ->
            val row = Line(mark = true)
            val box = row.box
            box.setPadding(px(10), px(5), px(12), px(5))
            box.setOnClickListener {
                if (sequenceMode) { if (!many.remove(arp.number)) many.add(arp.number) } else { one = arp; listOpen = false }
                paint(); changed()
            }
            rows += arp to row
            list.addView(box, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(4) })
        }
        chooser.addView(list); chooser.addView(legend)
        paint()
    }

    override fun sequence(start: Int, octaves: Int) =
        Arpeggios.sequence(root, start, chosen.ifEmpty { listOf(one) }, octaves, natural)
    private val tonic get() = root.name.replaceFirstChar { it.uppercase() }
    override val shortTitle get() = when { chosen.isEmpty() -> "Cap arpegi triat"; chosen.size == 1 -> chosen[0].name(root); else -> "$tonic · ${Arpeggios.countName(chosen.size)}" }
    override fun title(octaves: Int) = Arpeggios.title(root, chosen, octaves)
    override val detail get() = Arpeggios.detail(chosen)
    override fun key(start: Int, octaves: Int) = Arpeggios.key(root, chosen, start, octaves, level, natural)
    override fun sameCategory(r: Scales.Result) = Arpeggios.categoryOf(r.key) == Arpeggios.category(chosen) && r.key.split("|").getOrNull(2) == "${root.pc}" && r.level.name == level.name
    /** Només es comparen reptes equivalents: el mateix arpegi (o la mateixa quantitat), tonalitat, dificultat i octaves. */
    override fun previousBest(all: List<Scales.Result>, r: Scales.Result) =
        all.filter { it.title == r.title && it.level.name == r.level.name }.maxByOrNull { it.percent }

    /** D'una seqüència, la marca de cada arpegi: la mateixa que si s'hagués tocat sol, amb el percentatge que ja surt al resultat. */
    override fun partResults(t: Scales.Tracker, start: Int, octaves: Int, at: Long) = chosen.takeIf { it.size > 1 }.orEmpty().mapIndexed { g, arp ->
        Scales.Result(Arpeggios.title(root, listOf(arp), octaves), level, t.groupPercent(g), at, key = Arpeggios.key(root, listOf(arp), start, octaves, level, natural))
    }

    override val blocked get() = if (chosen.isEmpty()) "Tria almenys un arpegi" else null
    override fun nowPlaying(st: Scales.Step) = chosen.getOrNull(st.group)?.let { (if (chosen.size > 1) "${st.group + 1} de ${chosen.size} · " else "") + it.name(root) }
    override fun groupLabel(group: Int) = if (chosen.size > 1) chosen.getOrNull(group)?.let { "${it.number}." } else null
    override val groupNames get() = chosen.map { "${it.number}.  ${it.name(root)}" }

    /** Rànquings: un per a cada arpegi (a totes les tonalitats) i un per a cada quantitat; s'obre pel que hi ha triat. */
    override val rankingHeader get() = { box: LinearLayout, show: ((Scales.Result) -> Boolean) -> Unit ->
        var sequence = chosen.size > 1
        var arp = chosen.singleOrNull() ?: one
        var count = chosen.size.coerceAtLeast(2)
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun filter() { val c = if (sequence) "$count" else "1:${arp.number}"; show { Arpeggios.categoryOf(it.key) == c } }
        fun fill() {
            holder.removeAllViews()
            val counts = (2..all.size).toList()
            holder.addView(SelectorBox.apply(
                if (sequence) choiceSpinner(this, "Nombre d'arpegis", counts, { Arpeggios.countName(it) }, counts.indexOf(count), tight = true) { count = it; filter() }
                else choiceSpinner(this, "Arpegi", all, { "${it.number}.  ${it.kind}" }, all.indexOf(arp), tight = true) { arp = it; filter() }), LinearLayout.LayoutParams(-1, px(48)))
        }
        box.addView(segmented(listOf(false, true), ::modeName, sequence) { sequence = it; fill() }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(6) })
        box.addView(holder); fill()
    }

    companion object { private const val ALL_MASK = 0x7FF }
}
