package cat.cellodrone.proves

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Repte d'escales (Jordi, 30-12-2026, versió de prova): l'alumne toca una escala pujant i baixant, i l'app
 * compta quina part del temps de cada nota ha estat en verd, amb una tolerància que depèn de la dificultat.
 * Afinació TEMPERADA (tot 0 cents) o NATURAL: desviacions de cada grau de la taula que va donar Jordi el 30-12-2026
 * (límit 5; VII menor = 9:5, +17,6). Només per a aquest repte: la taula d'acords del PDF no canvia.
 */
object Scales {
    private val LETTER_PC = listOf(0, 2, 4, 5, 7, 9, 11)

    class Type(val code: String, val name: String, val up: List<Int>, val upCents: List<Double>,
               val down: List<Int> = up, val downCents: List<Double> = upCents)
    private val MAJOR_C = listOf(0.0, 3.9, -13.7, -2.0, 2.0, -15.6, -11.7)
    private val MINOR_C = listOf(0.0, 3.9, 15.6, -2.0, 2.0, 13.7, 17.6)
    val TYPES = listOf(
        Type("M", "major", listOf(0, 2, 4, 5, 7, 9, 11), MAJOR_C),
        Type("m", "menor natural", listOf(0, 2, 3, 5, 7, 8, 10), MINOR_C),
        Type("mh", "menor harmònica", listOf(0, 2, 3, 5, 7, 8, 11), listOf(0.0, 3.9, 15.6, -2.0, 2.0, 13.7, -11.7)),
        Type("mm", "menor melòdica", listOf(0, 2, 3, 5, 7, 9, 11), listOf(0.0, 3.9, 15.6, -2.0, 2.0, -15.6, -11.7),
            listOf(0, 2, 3, 5, 7, 8, 10), MINOR_C),
    )

    class Level(val name: String, val cents: Double) {
        val label: String get() = "$name (±${fmt(cents)} cents)"
    }
    /** Jordi, 30-12-2026: 4 dificultats (Principiant, ±15), i ±1 només per a la més difícil, «Llegenda». */
    val LEVELS = listOf(Level("Principiant", 15.0), Level("Avançat", 7.0), Level("Virtuós", 3.0), Level("Llegenda", 1.0))

    /** 0 = automàtic: l'app ho dedueix del que es toca (Jordi, 30-12-2026). */
    const val AUTO = 0
    val START_OCTAVES = listOf(AUTO, 2, 3, 4)
    val OCTAVES = listOf(AUTO, 1, 2, 3, 4)
    /** Nota més aguda que l'afinador sent bé (fa6, uns 1400 Hz). */
    const val TOP_MIDI = 89

    fun fmt(v: Double) = if (v == v.roundToInt().toDouble()) "${v.roundToInt()}" else "%.1f".format(java.util.Locale.ROOT, v).replace('.', ',')

    /**
     * Una nota de l'escala (o de l'arpegi): el MIDI i el nom amb l'octava («fa♯3»). Als arpegis, group és el número
     * d'ordre de l'arpegi, i link vol dir que la nota tanca un arpegi i obre el següent: pot durar el doble.
     */
    data class Step(val midi: Int, val name: String, val up: Boolean, val cents: Double = 0.0, val group: Int = 0, val link: Boolean = false) {
        /**
         * Si n (MIDI amb decimals) és aquesta nota: la temperada més propera. Quan l'objectiu natural n'és molt lluny (la
         * sèptima de dominant, −31), també mig semitò al voltant de l'objectiu; si no, una mica baixa ja seria una altra nota.
         */
        fun hears(n: Double) = n.roundToInt() == midi || (farTarget && abs((n - midi) * 100 - cents) < 50)
        val farTarget: Boolean get() = abs(cents) > 20
    }

    internal fun step(rootLetter: Int, degree: Int, midi: Int, up: Boolean, cents: Double): Step {
        val letter = (rootLetter + degree) % 7
        val pc = ((midi % 12) + 12) % 12
        var acc = ((pc - LETTER_PC[letter]) % 12 + 12) % 12
        if (acc > 6) acc -= 12
        val octave = Math.floorDiv(midi - acc, 12) - 1          // l'octava de la lletra: si♯2 és un do3
        return Step(midi, "${Tonality.spell(letter, pc)}$octave", up, cents)
    }

    /** L'escala pujant i baixant (la nota de dalt una sola vegada). */
    fun sequence(root: Tonality.Root, startOctave: Int, type: Type, octaves: Int, natural: Boolean = false): List<Step> {
        val base = (startOctave + 1) * 12 + root.pc
        val up = (0 until octaves).flatMap { o -> type.up.mapIndexed { d, s -> step(root.letter, d, base + 12 * o + s, true, if (natural) type.upCents[d] else 0.0) } } +
            step(root.letter, 0, base + 12 * octaves, true, 0.0)
        val down = (octaves - 1 downTo 0).flatMap { o -> type.down.indices.reversed().map { d ->
            step(root.letter, d, base + 12 * o + type.down[d], false, if (natural) type.downCents[d] else 0.0) } }
        return up + down
    }

    /** Resum d'una nota (pujant i baixant junts): temps, temps en verd i desviació mitjana. */
    class NoteStat(val name: String, val ms: Long, val greenMs: Long, val meanCents: Double) {
        val percent: Int get() = if (ms == 0L) 0 else (100.0 * greenMs / ms).roundToInt()
    }

    /** Resultat d'una escala, amb el que cal per a la targeta i els consells. */
    class Result(
        val title: String, val level: Level, val percent: Int, val at: Long,
        val notes: List<NoteStat> = emptyList(), val tips: List<String> = emptyList(), val key: String = "",
        val regularity: Int = 100, val detail: String = "",
    ) {
        val stars: Int get() = starsOf(percent)
        /** Per registrar una marca cal passar del 49 % (Jordi, 30-12-2026). */
        val counts: Boolean get() = percent >= MIN_RECORD
        val date: String get() = java.text.SimpleDateFormat("dd/MM/yyyy HH:mm", java.util.Locale.ROOT).format(java.util.Date(at))
        fun toJson() = JSONObject().put("t", title).put("l", level.name).put("p", percent).put("a", at).put("k", key).apply { if (detail.isNotEmpty()) put("d", detail) }
        companion object {
            fun fromJson(o: JSONObject) = Result(o.getString("t"), LEVELS.firstOrNull { it.name == o.getString("l") } ?: LEVELS[0],
                o.getInt("p"), o.getLong("a"), key = o.optString("k"), detail = o.optString("d"))
        }
    }

    fun title(root: Tonality.Root, type: Type, octaves: Int) =
        "${root.name.replaceFirstChar { it.uppercase() }} ${type.name} · $octaves ${if (octaves == 1) "octava" else "octaves"}"

    /**
     * Segueix l'escala lectura a lectura. Comença quan sona la primera nota, passa a la següent quan aquesta
     * sona unes quantes lectures seguides, i les notes que no són ni l'actual ni la següent no compten.
     */
    class Tracker(val steps: List<Step>, val tolerance: Double) {
        var index = 0; private set
        var started = false; private set
        private var pending = 0
        /** Temps sentit de cada nota (sencer). */
        val ms = LongArray(steps.size)
        /** Lectures de cada nota, en ordre: desviació i durada. Per puntuar només se'n mira el principi (vegeu cap). */
        private val samples = List(steps.size) { mutableListOf<Pair<Double, Long>>() }

        val finished: Boolean get() = index == steps.lastIndex && ms[index] + queue.sumOf { it.second } >= HEARD_MS

        private var pendingTo = -1
        // Les lectures de la nota actual s'apunten amb 2 de retard: quan es canvia de nota, les 2 darreres (on la
        // finestra del detector ja barreja la nota següent) es descarten, i també la primera de la nota nova.
        private val queue = ArrayDeque<Pair<Double, Long>>()
        private var settle = 0

        /** En un silenci, les lectures guardades ja es poden apuntar (no hi ha cap nota següent barrejada). */
        fun flush() { while (queue.isNotEmpty()) queue.removeFirst().let { (d, t) -> commit(d, t) } }

        private fun commit(dev: Double, dt: Long) {
            ms[index] += dt; samples[index] += dev to dt
        }

        /**
         * Contra les trampes (Jordi, 30-12-2026: allargar unes notes ben afinades al final pujava molt la nota): de
         * cada nota només compta el principi, com a molt el doble de la durada típica (la mediana) de les notes
         * tocades fins ara, i totes les notes pesen igual. Sense metrònom: la referència és el teu propi ritme.
         */
        private fun cap(upTo: Int): Long {
            val heard = (0..upTo).map { ms[it] }.filter { it >= HEARD_MS }.sorted()
            if (heard.isEmpty()) return Long.MAX_VALUE
            return maxOf(2 * heard[heard.size / 2], 200L)
        }

        /** zoneMs i zoneDev: temps i desviació acumulada de cada zona de color (vegeu PitchColors). */
        private class Score(val ms: Long, val green: Long, val dev: Double, val zoneMs: LongArray, val zoneDev: DoubleArray)
        private fun score(i: Int, cap: Long): Score {
            var t = 0L; var g = 0L; var d = 0.0
            val zm = LongArray(PitchColors.Zone.entries.size); val zd = DoubleArray(zm.size)
            for ((dev, dt) in samples[i]) {
                if (t >= cap) break
                val use = minOf(dt, cap - t)
                t += use; d += dev * use
                if (abs(dev) <= tolerance + 1e-9) g += use
                val z = PitchColors.zone(dev, tolerance).ordinal
                zm[z] += use; zd[z] += dev * use
            }
            return Score(t, g, d, zm, zd)
        }

        /** Desviació mitjana de la zona de color que ha predominat (en temps); null si no s'ha sentit prou. */
        fun stepTone(i: Int): Double? {
            if (i > index) return null
            val sc = score(i, cap(index))
            if (sc.ms < HEARD_MS) return null
            val z = sc.zoneMs.indices.maxBy { sc.zoneMs[it] }      // si empaten, mana el verd
            return sc.zoneDev[z] / sc.zoneMs[z]
        }

        /** Percentatge d'una nota (−1 si encara no s'hi ha arribat). */
        fun stepPercent(i: Int): Int {
            if (i > index) return -1
            val sc = score(i, cap(index))
            return if (sc.ms == 0L) 0 else (100.0 * sc.green / sc.ms).roundToInt()
        }

        /** Mitjana dels percentatges de les notes fins a la del final (les no sentides compten 0). */
        private fun average(last: Int): Int {
            if (!started) return 0
            val c = cap(last)
            val per = (0..last).map { val sc = score(it, c); if (sc.ms == 0L) 0.0 else 100.0 * sc.green / sc.ms }
            return per.average().roundToInt()
        }

        /** Notes tocades amb una durada semblant a la típica (entre la meitat i el doble), en %. */
        fun regularity(): Int {
            val heard = (0..index).filter { ms[it] >= HEARD_MS }
            if (heard.size < 3) return 100
            val med = heard.map { ms[it] }.sorted()[heard.size / 2]
            return (100.0 * heard.count { ms[it] in med / 2..med * (if (steps[it].link) 4 else 2) } / heard.size).roundToInt()
        }

        /**
         * n: nota en MIDI amb decimals; dt: temps de la lectura. Torna true si ha canviat de nota.
         * En escales ràpides alguna nota pot passar sense que se senti prou: si sona la nota que ve després
         * (fins a SKIP notes més enllà), se salta; la que s'ha perdut queda sense temps («no s'ha sentit»).
         */
        fun feed(n: Double, dt: Long): Boolean {
            if (!started) { if (!steps[0].hears(n)) return false; started = true }
            var moved = false
            val ahead = if (steps[index].hears(n)) -1
                else (index + 1..minOf(index + 1 + SKIP, steps.lastIndex)).firstOrNull { steps[it].hears(n) } ?: -1
            if (ahead >= 0) {
                if (ahead != pendingTo) { pendingTo = ahead; pending = 0 }
                if (++pending >= CONFIRM) { index = ahead; pending = 0; pendingTo = -1; moved = true; queue.clear(); settle = 1 }
                else return false
            } else { pending = 0; pendingTo = -1 }
            if (!steps[index].hears(n)) return moved
            if (settle > 0) { settle--; return moved }
            val dev = (n - steps[index].midi) * 100 - steps[index].cents   // respecte de l'objectiu (natural o 0)
            queue.addLast(dev to dt)
            if (queue.size > HOLD) queue.removeFirst().let { (d, t) -> commit(d, t) }
            return moved
        }

        /** Desviació mitjana fins ara respecte dels objectius (positiva = alt). */
        val meanNow: Double get() {
            val c = cap(index); val sc = (0..index).map { score(it, c) }
            val t = sc.sumOf { it.ms }; return if (t == 0L) 0.0 else sc.sumOf { it.dev } / t
        }

        /** Mentre es toca: la mitjana de les notes ja fetes i l'actual. */
        val percentNow: Int get() = average(index)

        /** Percentatge d'un grup de notes (un arpegi), comptades com a la puntuació. */
        fun groupPercent(g: Int): Int {
            val c = cap(steps.lastIndex)
            val per = steps.indices.filter { steps[it].group == g }.map { val sc = score(it, c); if (sc.ms == 0L) 0.0 else 100.0 * sc.green / sc.ms }
            return if (per.isEmpty()) 0 else per.average().roundToInt()
        }

        fun result(title: String, level: Level, at: Long, key: String, detail: String = ""): Result {
            val c = cap(steps.lastIndex)
            val byNote = steps.indices.groupBy { steps[it].name }.map { (name, idx) ->
                val sc = idx.map { score(it, c) }
                val t = sc.sumOf { it.ms }
                NoteStat(name, t, sc.sumOf { it.green }, if (t == 0L) 0.0 else sc.sumOf { it.dev } / t)
            }
            return Result(title, level, average(steps.lastIndex), at, byNote, tips(byNote), key, regularity(), detail)
        }

        /** Consells: notes que tendeixen a anar altes o baixes, la tendència general, i pujant contra baixant. */
        private fun tips(notes: List<NoteStat>): List<String> {
            val out = mutableListOf<String>()
            val limit = maxOf(tolerance / 2, 2.0)
            val played = notes.filter { it.ms >= HEARD_MS }
            played.filter { abs(it.meanCents) >= limit }.sortedByDescending { abs(it.meanCents) }.take(3).forEach {
                val c = it.meanCents.roundToInt()
                out += "Vigila el ${it.name}: tendeix a quedar-se ${if (c > 0) "alt" else "baix"} (${if (c > 0) "+" else "−"}${abs(c)} cents de mitjana)."
            }
            val total = played.sumOf { it.ms }
            if (total > 0) {
                val mean = played.sumOf { it.meanCents * it.ms } / total
                if (abs(mean) >= maxOf(tolerance / 3, 1.5)) out += "En general vas una mica ${if (mean > 0) "alt" else "baix"} (${if (mean > 0) "+" else "−"}${fmt(Math.round(abs(mean) * 2) / 2.0)} cents)."
            }
            val c = cap(steps.lastIndex)
            fun meanOf(up: Boolean): Double? {
                val sc = steps.indices.filter { steps[it].up == up && ms[it] > 0 }.map { score(it, c) }
                val t = sc.sumOf { it.ms }
                return if (t == 0L) null else sc.sumOf { it.dev } / t
            }
            val u = meanOf(true); val d = meanOf(false)
            if (u != null && d != null && abs(u - d) >= 3) out += "Baixant vas ${fmt(Math.round(abs(u - d) * 2) / 2.0)} cents més ${if (d > u) "alt" else "baix"} que pujant."
            val missed = notes.filter { it.ms < HEARD_MS }.map { it.name }
            if (missed.isNotEmpty()) out += "No s'han sentit prou (compten 0 %): ${missed.joinToString(", ")}."
            val long = steps.indices.filter { ms[it] > (if (steps[it].link) 2 * c else c) }.map { steps[it].name }.distinct()
            if (long.isNotEmpty()) out += "Han durat molt més que les altres (només compta el principi): ${long.joinToString(", ")}. Mira de fer totes les notes iguals."
            return out
        }
    }

    /** Lectures seguides que calen per canviar de nota (unes 2 a 48 kHz amb salts de 1024 mostres: 43 ms). */
    const val CONFIRM = 2
    /** Notes que es poden saltar d'una vegada si no s'han sentit. */
    const val SKIP = 2
    /** Lectures de retard abans d'apuntar-les (vegeu Tracker). */
    const val HOLD = 2
    /** Menys temps que això en una nota: no s'ha sentit prou per valorar-la. */
    const val HEARD_MS = 40L

    /**
     * Una escala en marxa, sense Android (les proves la fan servir amb so simulat): suavitza les lectures i porta
     * un seguiment per a cada octava inicial i nombre d'octaves possibles. Mana la que va més avançada.
     */
    class Session(tolerance: Double, starts: List<Int>, counts: List<Int>, sequence: (start: Int, octaves: Int) -> List<Step>) {
        constructor(root: Tonality.Root, type: Type, natural: Boolean, tolerance: Double, starts: List<Int>, counts: List<Int>) :
            this(tolerance, starts, counts, { st, o -> sequence(root, st, type, o, natural) })

        class Cand(val start: Int, val octaves: Int, val t: Tracker)
        val cands: List<Cand> = starts.flatMap { st -> counts.map { o -> Cand(st, o, Tracker(sequence(st, o), tolerance)) } }
            .filter { c -> c.t.steps.maxOf { it.midi } <= TOP_MIDI }.ifEmpty {
                listOf(Cand(starts.first(), counts.first(), Tracker(sequence(starts.first(), counts.first()), tolerance)))
            }
        var lead: Cand = cands.first(); private set
        private val recent = ArrayDeque<Double>()
        var misses = 0; private set
        /** Darrera lectura suavitzada (MIDI amb decimals), o null en silenci. */
        var smoothed: Double? = null; private set

        fun feed(hz: Double?, a4: Double, dt: Long) {
            if (hz == null) {
                misses++
                cands.forEach { it.t.flush() }
                if (misses >= 6) { recent.clear(); smoothed = null }
                return
            }
            misses = 0
            val n = 69 + 12 * kotlin.math.log2(hz / a4)
            if (recent.isNotEmpty() && abs(n - recent.last()) > 0.6) recent.clear()   // nota nova: comença de zero
            recent.addLast(n); if (recent.size > 3) recent.removeFirst()
            val m = recent.sorted()[recent.size / 2]
            smoothed = m
            cands.forEach { it.t.feed(m, dt) }
            lead = cands.maxWith(compareBy<Cand>({ if (it.t.started) it.t.index else -1 }, { -it.octaves }, { -it.start }))
        }

        /** S'ha acabat: la que mana és al final i hi ha mig segon de silenci, o la darrera nota dura 1,5 s. */
        val ended: Boolean get() = lead.t.finished && (misses >= 24 || lead.t.ms[lead.t.index] >= 1500)

        /** L'escala feta: la més llarga de les acabades o, si no n'hi ha cap, la que anava al davant. */
        fun pick(): Cand = cands.filter { it.t.finished }.maxByOrNull { it.t.steps.size } ?: lead
    }

    // ---------------------------------------------------------------- resultats desats (només al mòbil)

    /** On es desen les marques de cada repte (escales, arpegis): per separat. */
    const val STORE = "escales_resultats"
    private const val KEEP = 100
    const val STARS = 5
    /** De 1 a 5 estrelles (Jordi, 30-12-2026). */
    fun starsOf(percent: Int) = when { percent >= 90 -> 5; percent >= 80 -> 4; percent >= 70 -> 3; percent >= 50 -> 2; else -> 1 }
    const val MIN_RECORD = 50

    fun load(prefs: android.content.SharedPreferences, store: String = STORE): List<Result> = runCatching {
        val a = JSONArray(prefs.getString(store, "[]"))
        List(a.length()) { Result.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun save(prefs: android.content.SharedPreferences, list: List<Result>, store: String = STORE) =
        prefs.edit().putString(store, text(list)).apply()
    fun text(list: List<Result>): String = JSONArray().apply { kept(list).forEach { put(it.toJson()) } }.toString()

    /** Les últimes KEEP, més les millors de cada escala i de cada dificultat, perquè el rànquing no perdi cap marca. */
    fun kept(list: List<Result>): List<Result> {
        val keep = HashSet<Result>(list.takeLast(KEEP))
        list.groupBy { it.key }.values.forEach { g -> g.maxByOrNull { it.percent }?.let(keep::add) }
        list.groupBy { it.level.name to Arpeggios.categoryOf(it.key) }.values.forEach { g -> keep.addAll(g.sortedByDescending { it.percent }.take(5)) }
        return list.filter { it in keep }
    }

    /**
     * Rècord absolut, el del globus daurat: per a cada escala (tonalitat i mode), nombre d'octaves i dificultat
     * (Jordi, 30-12-2026). No separa ni l'octava on es comença ni l'afinació.
     */
    fun isAbsolute(list: List<Result>, r: Result) =
        list.none { it.title == r.title && it.level.name == r.level.name && it.percent >= r.percent }

    /** La millor marca anterior amb la mateixa escala i dificultat (o null). */
    fun best(list: List<Result>, key: String) = list.filter { it.key == key }.maxByOrNull { it.percent }
}
