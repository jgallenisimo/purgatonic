package cat.cellodrone.proves

import android.widget.LinearLayout

/** Repte d'escales (Jordi, 30-12-2026). Tot el que no és propi de les escales és a ChallengeActivity. */
class ScaleActivity : ChallengeActivity() {
    private var type = Scales.TYPES[0]

    override val store = "escales"
    override val name = "Escales"
    override val texts = Texts(
        instruction = "Fes l'escala ascendent i descendent", half = "Escala a mitges",
        first = "🏆 Primera marca amb aquesta escala i dificultat", bestBalloon = "Millor marca amb aquesta escala",
        rankingSubtitle = "Les teves millors escales de cada dificultat. Toca una marca per compartir-la.",
        rankingEmpty = "Encara no hi ha cap marca. Fes una escala sencera, pujant i baixant.",
        erase = "Vols esborrar tot el rànquing d'escales?", file = "purgatonic-escala.png")

    override fun loadChoices() { type = Scales.TYPES.getOrElse(prefs.getInt("escales_tipus", 0)) { Scales.TYPES[0] } }

    override fun addChooser(row: LinearLayout, card: LinearLayout) {
        row.addView(SelectorBox.apply(choiceSpinner(this, "Tipus d'escala", Scales.TYPES, { it.name.replaceFirstChar { c -> c.uppercase() } }, Scales.TYPES.indexOf(type), tight = true) {
            if (it != type) { type = it; prefs.edit().putInt("escales_tipus", Scales.TYPES.indexOf(it)).apply(); prepare() } }),
            LinearLayout.LayoutParams(0, px(48), 5f))
    }

    override fun sequence(start: Int, octaves: Int) = Scales.sequence(root, start, type, octaves, natural)
    override val shortTitle get() = "${root.name.replaceFirstChar { it.uppercase() }} ${type.name}"
    override fun title(octaves: Int) = Scales.title(root, type, octaves)
    override fun key(start: Int, octaves: Int) = "${type.code}|${root.pc}|$start|$octaves|${level.name}" + if (natural) "|N" else ""
    override fun sameCategory(r: Scales.Result) =
        r.key.startsWith("${type.code}|${root.pc}|") && r.key.contains("|${level.name}") && r.key.endsWith("|N") == natural
    override fun previousBest(all: List<Scales.Result>, r: Scales.Result) = Scales.best(all, r.key)
}
