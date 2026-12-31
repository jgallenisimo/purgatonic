package cat.cellodrone.proves

/**
 * Els 11 arpegis (Jordi, 30-12-2026): els 9 de Galamian i els 7 de Flesch, sense repetir els 5 que són als dos sistemes.
 * Tots contenen la tònica, i tots hi comencen i hi acaben; per això molts són inversions. El motor (Tracker, Session,
 * puntuació) és el de Scales.
 *
 * NATURAL: les desviacions de cada acord són les del PDF (Chords.TYPES, respecte de la fonamental de l'acord),
 * desplaçades perquè la nota comuna sigui sempre 0. El suspès no és al PDF: la quarta i la quinta són justes (−2 i +2).
 */
object Arpeggios {
    private val SUS4 = ChordType("sus4", "suspès amb 4a", listOf(Interval(5, -2.0), Interval(7, 2.0)))

    /**
     * root i letter: semitons i lletres de la tònica a la fonamental de l'acord; omit: nota de l'acord que no es toca;
     * spelling: si l'original escriu les notes d'una altra manera, les lletres de cada nota (segons la tònica), i el nom diu les notes;
     * galamian i flesch: el lloc que té a cada sistema (0 si no hi és).
     */
    class Arp(val number: Int, private val chord: ChordType, private val root: Int, private val letter: Int,
              private val inversion: Int = 0, private val omit: Int = -1, private val quality: String = chord.spoken,
              private val spelling: ((tonicPc: Int, semis: Int) -> Int)? = null, val galamian: Int = 0, val flesch: Int = 0) {
        /** Una nota sobre la tònica: semitons (0-11), lletres i desviació NATURAL. */
        class Tone(val semis: Int, val letters: Int, val cents: Double)

        val tones: List<Tone> = run {
            val all = (listOf(Interval(0, 0.0)) + chord.intervals).filter { it.semitones != omit }
            val common = all.first { (root + it.semitones) % 12 == 0 }.cents
            all.map { Tone((root + it.semitones) % 12, (letter + Tonality.letterSteps(chord, it.semitones)) % 7, it.cents - common) }
                .sortedBy { it.semis }
        }

        /** Quantes lletres hi ha de la tònica a la nota. */
        fun letters(tonic: Tonality.Root, t: Tone) = spelling?.invoke(tonic.pc, t.semis) ?: t.letters

        /** «La♭ major · 1a inversió», amb la fonamental de l'acord que toca a cada tonalitat. */
        fun name(tonic: Tonality.Root): String = if (spelling != null)
            "${quality.replaceFirstChar { it.uppercase() }} · " + tones.joinToString(" ") { Tonality.spell(tonic.letter + letters(tonic, it), (tonic.pc + it.semis) % 12) }
        else "${Tonality.spell(tonic.letter + letter, (tonic.pc + root) % 12).replaceFirstChar { it.uppercase() }} $quality" +
                if (inversion > 0) " · ${inversion}a inversió" else ""

        /** Al selector, on les notes van a sota: el nom sense notes. (name no es pot canviar: és el títol de les marques desades.) */
        fun label(tonic: Tonality.Root): String = if (spelling != null) quality.replaceFirstChar { it.uppercase() } else name(tonic)

        /** Les notes, de la tònica en amunt, com les escriu Jordi: «Do-mi♭-sol». */
        fun notes(tonic: Tonality.Root): String =
            tones.joinToString("-") { Tonality.spell(tonic.letter + letters(tonic, it), (tonic.pc + it.semis) % 12) }.replaceFirstChar { it.uppercase() }

        /** El mateix, sense la tonalitat: «Major · 1a inversió». */
        val kind: String = quality.replaceFirstChar { it.uppercase() } + if (inversion > 0) " · ${inversion}a inversió" else ""

        /** De quin sistema és: «G», «F» o «G + F». */
        val systems: String = listOfNotNull("G".takeIf { galamian > 0 }, "F".takeIf { flesch > 0 }).joinToString(" + ")
    }

    /**
     * Com escriu Flesch la sèptima disminuïda sobre cada tònica (exercici 5; la pàgina de la tonalitat major, i a do♯ i fa♯
     * la de la menor): la segona nota és una 2a augmentada (do re♯) a do, mi♭, fa, la♭ i si♭, i una 3a menor a la resta;
     * la tercera, una 4a augmentada (fa♯), menys a do♯ (sol); la quarta, sempre una 6a (la).
     */
    private fun fleschSeventh(tonicPc: Int, semis: Int) = when (semis) {
        0 -> 0
        3 -> if (tonicPc in setOf(0, 3, 5, 8, 10)) 1 else 2
        6 -> if (tonicPc == 1) 4 else 3
        else -> 5
    }

    /**
     * Tots, en l'ordre de la llista: primer els 9 de Galamian (llista de Jordi) i després els 2 que només són a Flesch.
     * El número és també el que identifica l'arpegi a les marques desades: no s'ha de canviar mai.
     *
     * Flesch («Das Skalensystem», Berlín, 1926, exercici 5), comprovat a l'original: sempre els mateixos 7, a les
     * tonalitats majors i a les menors, i sempre des de la tònica. L'original és per a violí i en tres octaves: el
     * registre i el nombre d'octaves d'aquí són una adaptació per a violoncel. No hi ha la nota amb què Flesch resol al
     * final la sèptima de dominant. NATURAL de la sèptima disminuïda: la del PDF, amb la tònica com a fonamental.
     */
    val ALL = listOf(
        Arp(1, Chords.byCode("m"), 0, 0, galamian = 1, flesch = 1),
        Arp(2, Chords.byCode("M"), 8, 5, 1, galamian = 2),
        Arp(3, Chords.byCode("aug"), 8, 5, 1, galamian = 3),
        Arp(4, Chords.byCode("m"), 9, 5, 1, galamian = 4, flesch = 3),
        Arp(5, Chords.byCode("7"), 0, 0, omit = 7, quality = "7a de dominant, sense 5a", galamian = 5),
        Arp(6, Chords.byCode("M"), 5, 3, 2, galamian = 6, flesch = 4),
        Arp(7, Chords.byCode("m"), 5, 3, 2, galamian = 7, flesch = 5),
        Arp(8, SUS4, 0, 0, quality = "suspès amb 4a (4-3)", galamian = 8),
        Arp(9, Chords.byCode("M"), 0, 0, galamian = 9, flesch = 2),
        Arp(10, Chords.byCode("dis7"), 0, 0, quality = "7a disminuïda", spelling = ::fleschSeventh, flesch = 6),
        Arp(11, Chords.byCode("7"), 0, 0, quality = "7a de dominant", flesch = 7),
    )
    val GALAMIAN = ALL.filter { it.galamian > 0 }.sortedBy { it.galamian }
    val FLESCH = ALL.filter { it.flesch > 0 }.sortedBy { it.flesch }

    /** En quin ordre es toquen: el de la llista (el de Galamian); si són justament els 7 de Flesch, el de Flesch. */
    fun ordered(chosen: Collection<Arp>): List<Arp> = if (chosen.toSet() == FLESCH.toSet()) FLESCH else chosen.sortedBy { it.number }

    /**
     * Els arpegis triats, en el seu ordre (ordered), cadascun pujant i baixant. La tònica que tanca un arpegi és
     * la mateixa que obre el següent (link): es pot tocar una vegada o repetir-la.
     */
    fun sequence(tonic: Tonality.Root, startOctave: Int, chosen: Collection<Arp>, octaves: Int, natural: Boolean): List<Scales.Step> {
        val base = (startOctave + 1) * 12 + tonic.pc
        val arps = ordered(chosen)
        val out = mutableListOf<Scales.Step>()
        arps.forEachIndexed { g, arp ->
            fun note(o: Int, t: Arp.Tone, up: Boolean, link: Boolean = false) =
                Scales.step(tonic.letter, arp.letters(tonic, t), base + 12 * o + t.semis, up, if (natural) t.cents else 0.0).copy(group = g, link = link)
            val up = (0 until octaves).flatMap { o -> arp.tones.map { note(o, it, true) } } + note(octaves, arp.tones[0], true)
            val down = (octaves - 1 downTo 0).flatMap { o -> arp.tones.reversed().map { note(o, it, false) } }
            out += if (g == 0) up else up.drop(1)
            out += down.dropLast(1) + down.last().copy(link = g < arps.lastIndex)
        }
        return out
    }

    private fun octavesName(octaves: Int) = "$octaves ${if (octaves == 1) "octava" else "octaves"}"
    fun countName(count: Int) = "$count ${if (count == 1) "arpegi" else "arpegis"}"

    /**
     * La categoria del rècord (Jordi, 30-12-2026): si és un de sol, aquell arpegi, sigui del sistema que sigui; si en són
     * uns quants, la tonalitat i QUANTS (no quins). I les octaves. La dificultat és a part.
     */
    fun title(tonic: Tonality.Root, chosen: Collection<Arp>, octaves: Int) =
        (chosen.singleOrNull()?.name(tonic) ?: "${tonic.name.replaceFirstChar { it.uppercase() }} · ${countName(chosen.size)}") + " · ${octavesName(octaves)}"

    /** D'una marca d'un arpegi sol: el nom i les octaves, per posar-los en línies diferents. Null si no ho és. */
    fun nameAndOctaves(r: Scales.Result): Pair<String, String>? =
        arpOf(r.key)?.let { r.title.substringBeforeLast(" · ") to r.title.substringAfterLast(" · ") }

    /** Quins s'han tocat, si en són més d'un: «Arpegis 1, 3 i 5», o el nom del conjunt. */
    fun detail(chosen: Collection<Arp>): String = when (chosen.toSet()) {
        ALL.toSet() -> "Tots els arpegis"
        GALAMIAN.toSet() -> "Els nou de Galamian"
        FLESCH.toSet() -> "Els set de Flesch"
        else -> chosen.sortedBy { it.number }.let { a -> if (a.size < 2) "" else "Arpegis ${a.dropLast(1).joinToString(", ") { "${it.number}" }} i ${a.last().number}" }
    }

    // Clau d'una marca: «arp|quins|tònica|octava inicial|octaves|dificultat», i «|N» si és natural. quins: «1:4» és
    // l'arpegi número 4, sol; «3», una seqüència de 3.
    fun key(tonic: Tonality.Root, chosen: Collection<Arp>, start: Int, octaves: Int, level: Scales.Level, natural: Boolean) =
        "arp|${category(chosen)}|${tonic.pc}|$start|$octaves|${level.name}" + if (natural) "|N" else ""
    /** «1:4» o «3»: cada arpegi sol i cada quantitat té el seu rànquing. Null si és una escala. */
    fun categoryOf(key: String): String? = if (key.startsWith("arp|")) key.split("|").getOrNull(1) else null
    fun category(chosen: Collection<Arp>) = chosen.singleOrNull()?.let { "1:${it.number}" } ?: "${chosen.size}"
    fun arpOf(key: String): Arp? = categoryOf(key)?.substringAfter("1:", "")?.toIntOrNull()?.let { n -> ALL.firstOrNull { it.number == n } }

    /**
     * Les marques de les proves 14 a 18, on Galamian i Flesch anaven a part i els arpegis sols es comptaven tots junts:
     * cadascuna passa al seu arpegi (el nom era al detall) o a la seva quantitat. No se'n perd cap.
     */
    fun unify(galamian: List<Scales.Result>, flesch: List<Scales.Result>): List<Scales.Result> = (galamian + flesch).sortedBy { it.at }.map { r ->
        val part = r.key.split("|").toMutableList()
        val tonic = part.getOrNull(2)?.toIntOrNull()?.let { Tonality.ROOTS.getOrNull(it) }
        val octaves = part.getOrNull(4)?.toIntOrNull()
        if (tonic == null || octaves == null || part[1].contains(':')) return@map r
        val arp = if (part[1] == "1") ALL.firstOrNull { it.name(tonic) == r.detail } else null
        part[0] = "arp"
        if (arp != null) part[1] = "1:${arp.number}"
        Scales.Result(if (arp != null) title(tonic, listOf(arp), octaves) else r.title, r.level, r.percent, r.at, key = part.joinToString("|"),
            detail = when { arp != null -> ""; r.detail == "Tots els arpegis" -> detail(GALAMIAN); r.detail == "Els set arpegis" -> detail(FLESCH); else -> r.detail })
    }
}
