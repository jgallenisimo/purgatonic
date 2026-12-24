package cat.cellodrone.proves

import android.content.Context
import java.io.File

/**
 * Seqüències d'exemple que porta l'app, als modes Manual i Programat.
 * S'afegeixen una sola vegada (al final de les llistes, sense tocar res del que ja hi ha). Si l'usuari
 * n'esborra una, no torna. Per afegir-ne de noves en una versió futura, apugeu VERSION: només s'afegeixen
 * les que porten un número més gran que el que ja s'havia instal·lat.
 * La web (web/exemples.js) porta les mateixes: canvieu-les als dos llocs.
 */
object Examples {
    const val VERSION = 2
    private const val PREF = "exemples_versio"

    class Example(val since: Int, val name: String, val meter: Meter, val tempo: Int, val steps: List<Step>)

    private fun s(root: Int, code: String, beats: Int) = Step(root, Chords.byCode(code), beats)

    // Acords tret de les partitures (IMSLP: Mutopia per a Bach, edició Mandozzi per a Haydn i Saint-Saëns).
    // Les inversions i les notes pedal no es poden fer: sona l'acord en estat fonamental.
    val ALL = listOf(
        // Compassos 1-4, 4/4. Sol | Do (sobre sol) | Re7 (sobre sol) | Sol
        Example(1, "Bach · Preludi de la Suite 1", Meter.M4_4, 66, listOf(
            s(7, "M", 4),
            s(0, "M", 4),
            s(2, "7", 4),
            s(7, "M", 4))),
        // Compassos 1-9, 6/4 (l'app no té 6/4: es fa amb 6/8, comptant negres). Sol | Sol | La m7 (sobre sol) |
        // La m7, Re7 (sobre sol) | Sol | Sol | La♯ dis7 (= si♭), Fa♯7 | Si m (sobre fa♯), Fa♯7 | Si m
        Example(1, "Saint-Saëns · El cigne", Meter.M6_8, 60, listOf(
            s(7, "M", 6),
            s(7, "M", 6),
            s(9, "m7", 6),
            s(9, "m7", 3), s(2, "7", 3),
            s(7, "M", 6),
            s(7, "M", 6),
            s(10, "dis7", 3), s(6, "7", 3),
            s(11, "m", 3), s(6, "7", 3),
            s(11, "m", 6))),
    )

    /** Noms que portaven a la 3.7 (Jordi els va trobar massa llargs). */
    private val OLD_NAMES = mapOf(
        "Bach · Preludi de la Suite núm. 1 (c. 1-4)" to "Bach · Preludi de la Suite 1",
        "Saint-Saëns · El cigne (c. 1-9)" to "Saint-Saëns · El cigne",
    )

    // Era a la 3.7; Jordi el va treure el 24-12-2026. Do | Re m (sobre fa), Sol7, Do | Do, Sol7, Do | Do
    private val HAYDN_3_7 = Example(1, "Haydn · Concert per a violoncel núm. 1 en Do (c. 1-4)", Meter.M4_4, 92, listOf(
            s(0, "M", 4),
            s(2, "m", 2), s(7, "7", 1), s(0, "M", 1),
            s(0, "M", 1), s(7, "7", 2), s(0, "M", 1),
            s(0, "M", 4)))

    /** De la 3.7 a la 3.8: noms més curts i fora el Haydn, només si no l'has canviat. */
    private fun migrateFrom1(sessions: MutableList<Session>, accs: MutableList<Accompaniment>) {
        OLD_NAMES.forEach { (old, new) ->
            if (sessions.none { it.name == new }) sessions.filter { it.name == old }.forEach { it.name = new }
            if (accs.none { it.name == new }) accs.filter { it.name == old }.forEach { it.name = new }
        }
        val h = HAYDN_3_7
        sessions.removeAll { it.name == h.name && it.chords == chordsOf(h) }
        accs.removeAll { it.name == h.name && it.steps == h.steps && it.meter == h.meter && it.tempo == h.tempo }
    }

    /** Per al mode Manual: els acords en ordre, sense repetir el mateix dues vegades seguides. */
    fun chordsOf(e: Example): MutableList<Chord> = e.steps.mapNotNull { st -> st.type?.let { Chord(st.root, it) } }
        .fold(mutableListOf()) { acc, c -> if (acc.lastOrNull() != c) acc.add(c); acc }

    /** Afegeix les que falten. natural/a4/width: els que fa servir l'app (els de per defecte la primera vegada). */
    fun install(c: Context, natural: Boolean, a4: Double, width: Width) {
        val prefs = c.getSharedPreferences("ajustos", Context.MODE_PRIVATE)
        val done = prefs.getInt(PREF, 0)
        if (done >= VERSION) return
        runCatching {
            val manual = SessionStore(File(c.filesDir, "sessions.json"))
            val sessions = manual.load()
            val auto = AccompanimentStore(File(c.filesDir, "acompanyaments.json"))
            val accs = auto.load()
            upgrade(done, sessions, accs, natural, a4, width)
            manual.save(sessions); auto.save(accs)
            prefs.edit().putInt(PREF, VERSION).apply()
        }
    }

    /** Sense fitxers, per a les proves: deixa les dues llistes com han de quedar després d'instal·lar. */
    fun upgrade(done: Int, sessions: MutableList<Session>, accs: MutableList<Accompaniment>,
                natural: Boolean, a4: Double, width: Width) {
        if (done == 1) migrateFrom1(sessions, accs)
        ALL.filter { it.since > done }.forEach { e ->
            if (sessions.none { it.name == e.name }) sessions.add(Session(e.name, chordsOf(e)))
            if (accs.none { it.name == e.name })
                accs.add(Accompaniment(name = e.name, meter = e.meter, tempo = e.tempo, natural = natural, a4 = a4,
                    width = width, steps = e.steps.toMutableList()))
        }
    }

    /** Com quedaven les llistes a la 3.7, per a les proves. */
    fun asIn37(): Pair<MutableList<Session>, MutableList<Accompaniment>> {
        val old = listOf(ALL[0], HAYDN_3_7, ALL[1])
        val names = OLD_NAMES.entries.associate { (k, v) -> v to k }
        return old.map { Session(names[it.name] ?: it.name, chordsOf(it)) }.toMutableList() to
            old.map { Accompaniment(name = names[it.name] ?: it.name, meter = it.meter, tempo = it.tempo, steps = it.steps.toMutableList()) }.toMutableList()
    }
}
