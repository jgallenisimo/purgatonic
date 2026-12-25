package cat.cellodrone.proves

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.floor

/** Un pas de l'acompanyament: un acord (o silenci, type = null) que dura un nombre de temps. */
data class Step(val root: Int, val type: ChordType?, val beats: Int) {
    val label: String get() = if (type == null) "silenci" else Chord(root, type).label
}

/**
 * Compàs. El tempo compta la unitat del denominador (negra a x/4, corxera a x/8).
 * secondary = temps amb accent secundari (el primer temps sempre té l'accent principal).
 */
enum class Meter(val label: String, val beats: Int, val secondary: Set<Int>) {
    M2_4("2/4", 2, emptySet()), M3_4("3/4", 3, emptySet()), M4_4("4/4", 4, setOf(2)),
    M5_4("5/4", 5, setOf(3)), M3_8("3/8", 3, emptySet()), M6_8("6/8", 6, setOf(3)),
    M9_8("9/8", 9, setOf(3, 6)), M12_8("12/8", 12, setOf(3, 6, 9)),
}

/** Un acompanyament desat. Una llista d'acords buida = metrònom sol. */
data class Accompaniment(
    var name: String = "",
    var meter: Meter = Meter.M4_4,
    var tempo: Int = 80,
    var countInBars: Int = 1,
    var loop: Boolean = true,
    var click: Boolean = true,
    var natural: Boolean = false,
    var a4: Double = 440.0,
    val steps: MutableList<Step> = mutableListOf(),
) {
    fun toJson(): JSONObject = JSONObject()
        .put("nom", name).put("compas", meter.label).put("tempo", tempo).put("entrada", countInBars)
        .put("bucle", loop).put("clic", click).put("mode", if (natural) "natural" else "temperat")
        .put("a4", a4)
        .put("amplitud", "ampli")     // sempre ample; el camp es queda perquè les versions anteriors i la web l'entenguin
        .put("acords", JSONArray().apply {
            steps.forEach { put(JSONObject().put("nota", it.root).put("tipus", it.type?.code ?: SILENCE).put("temps", it.beats)) }
        })

    companion object {
        const val SILENCE = "silenci"
        const val MIN_TEMPO = 20
        const val MAX_TEMPO = 300
        val LA = listOf(440.0, 441.0, 442.0)

        fun fromJson(j: JSONObject) = Accompaniment(
            name = j.optString("nom"),
            meter = Meter.entries.firstOrNull { it.label == j.optString("compas") } ?: Meter.M4_4,
            tempo = j.optInt("tempo", 80).coerceIn(MIN_TEMPO, MAX_TEMPO),
            countInBars = j.optInt("entrada", 1).coerceIn(0, 2),
            loop = j.optBoolean("bucle", true),
            click = j.optBoolean("clic", true),
            natural = j.optString("mode") == "natural",
            a4 = j.optDouble("a4", 440.0).takeIf { it in LA } ?: 440.0,
            steps = j.optJSONArray("acords").let { arr ->
                MutableList(arr?.length() ?: 0) { i ->
                    val s = arr!!.getJSONObject(i)
                    val code = s.optString("tipus")
                    Step(s.optInt("nota").coerceIn(0, 11), if (code == SILENCE) null else Chords.TYPES.firstOrNull { it.code == code },
                        s.optInt("temps", 4).coerceIn(1, Limits.BEATS))
                }
            },
        )
    }
}

/** Fitxer per compartir un acompanyament amb un altre mòbil (JSON amb una marca de format). */
object AccompanimentFile {
    private const val FORMAT = "cellodrone-acompanyament"

    fun encode(a: Accompaniment): String = a.toJson().put("format", FORMAT).put("versio", 1).toString(1)

    /** null si el text no és un acompanyament de CELLO DRONE. */
    fun decode(text: String): Accompaniment? = runCatching {
        val j = JSONObject(text)
        if (j.optString("format") != FORMAT || !j.has("acords")) null else Accompaniment.fromJson(j)
    }.getOrNull()

    fun fileName(a: Accompaniment): String {
        val base = a.name.trim().replace(Regex("[^\\p{L}\\p{N} ._-]"), "").replace(' ', '_').take(60)
        return "${base.ifBlank { "sequencia" }}.json"
    }

    /** «Nom», o «Nom (2)», «Nom (3)»… si ja n'hi ha un amb aquest nom. */
    fun uniqueName(name: String, existing: Collection<String>): String {
        if (name !in existing) return name
        var i = 2
        while ("$name ($i)" in existing) i++
        return "$name ($i)"
    }
}

/** Desa tots els acompanyaments en un fitxer JSON dins l'app. */
class AccompanimentStore(private val file: File) {
    fun load(): MutableList<Accompaniment> = SafeFile.load(file) { arr ->
        MutableList(arr.length()) { Accompaniment.fromJson(arr.getJSONObject(it)) }
    } ?: mutableListOf()

    fun save(all: List<Accompaniment>) = SafeFile.save(file, JSONArray().apply { all.forEach { put(it.toJson()) } })
}

/**
 * On som dins l'acompanyament, comptat en temps des del principi (inclosos els compassos d'entrada).
 * Funcions pures: el reproductor i les proves unitàries fan servir les mateixes.
 */
class Timeline(steps: List<Step>, val meter: Meter, countInBars: Int, val loop: Boolean) {
    private val beats = steps.map { it.beats }
    val countInBeats = if (steps.isEmpty()) 0 else countInBars * meter.beats
    val totalBeats = beats.sum()
    /** Temps on comença cada pas, sense comptar l'entrada. */
    private val starts = beats.runningFold(0) { a, b -> a + b }

    val metronomeOnly get() = totalBeats == 0

    /** Temps que dura aquest pas (0 si no n'hi ha cap). */
    fun stepBeats(step: Int) = beats.getOrElse(step) { 0 }

    /** Temps dins l'acompanyament (sense l'entrada, i dins del bucle), o null si ha acabat o som a l'entrada. */
    fun songBeat(beat: Long): Long? {
        if (metronomeOnly) return beat
        val b = beat - countInBeats
        if (b < 0) return null
        if (!loop && b >= totalBeats) return null
        return b % totalBeats
    }

    fun finished(beat: Long) = !metronomeOnly && !loop && beat >= countInBeats + totalBeats

    fun inCountIn(beat: Long) = beat < countInBeats

    /** Cert si en aquest temps comença un pas. */
    fun isStepStart(beat: Long): Boolean {
        if (metronomeOnly) return false
        val b = songBeat(beat) ?: return false
        return starts.binarySearch(b.toInt()) >= 0
    }

    /** Índex del pas que sona en aquest temps, o -1 (entrada, final o metrònom sol). */
    fun stepAt(beat: Long): Int {
        if (metronomeOnly) return -1
        val b = songBeat(beat) ?: return -1
        var i = starts.binarySearch(b.toInt())
        if (i < 0) i = -i - 2
        return i.coerceIn(0, beats.size - 1)
    }

    /** Compàs (des d'1) i temps dins del compàs (des de 0). L'entrada té compassos negatius: -2, -1. */
    fun barAndBeat(beat: Long): Pair<Long, Int> {
        val b = if (inCountIn(beat)) beat - countInBeats else songBeat(beat) ?: (beat - countInBeats)
        val bar = floor(b.toDouble() / meter.beats).toLong()
        val inBar = (b - bar * meter.beats).toInt()
        return (if (b < 0) bar else bar + 1) to inBar
    }

    /** 2 = accent principal, 1 = secundari, 0 = normal. */
    fun accent(beat: Long): Int {
        val inBar = barAndBeat(beat).second
        return when {
            inBar == 0 -> 2
            inBar in meter.secondary -> 1
            else -> 0
        }
    }
}
