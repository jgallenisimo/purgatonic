package cat.cellodrone.proves

import kotlin.math.floor

/** Un pas d'una seqüència programada: un acord (o silenci, type = null) que dura un nombre de temps. */
data class Step(val root: Int, val type: ChordType?, val beats: Int)

/**
 * Compàs. El tempo compta la unitat del denominador (negra a x/4, corxera a x/8).
 * secondary = temps amb accent secundari (el primer temps sempre té l'accent principal).
 */
enum class Meter(val label: String, val beats: Int, val secondary: Set<Int>) {
    M2_4("2/4", 2, emptySet()), M3_4("3/4", 3, emptySet()), M4_4("4/4", 4, setOf(2)),
    M5_4("5/4", 5, setOf(3)), M3_8("3/8", 3, emptySet()), M6_8("6/8", 6, setOf(3)),
    M9_8("9/8", 9, setOf(3, 6)), M12_8("12/8", 12, setOf(3, 6, 9)),
}

/**
 * On som dins la seqüència, comptat en temps des del principi (inclosos els compassos d'entrada).
 * Igual que a l'app, però amb Int en lloc de Long, que a JavaScript és molt lent.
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

    /** Temps dins la seqüència (sense l'entrada, i dins del bucle), o null si ha acabat o som a l'entrada. */
    fun songBeat(beat: Int): Int? {
        if (metronomeOnly) return beat
        val b = beat - countInBeats
        if (b < 0) return null
        if (!loop && b >= totalBeats) return null
        return b % totalBeats
    }

    fun finished(beat: Int) = !metronomeOnly && !loop && beat >= countInBeats + totalBeats

    fun inCountIn(beat: Int) = beat < countInBeats

    /** Cert si en aquest temps comença un pas. */
    fun isStepStart(beat: Int): Boolean {
        if (metronomeOnly) return false
        val b = songBeat(beat) ?: return false
        return starts.binarySearch(b) >= 0
    }

    /** Índex del pas que sona en aquest temps, o -1 (entrada, final o metrònom sol). */
    fun stepAt(beat: Int): Int {
        if (metronomeOnly) return -1
        val b = songBeat(beat) ?: return -1
        var i = starts.binarySearch(b)
        if (i < 0) i = -i - 2
        return i.coerceIn(0, beats.size - 1)
    }

    /** Compàs (des d'1) i temps dins del compàs (des de 0). L'entrada té compassos negatius: -2, -1. */
    fun barAndBeat(beat: Int): Pair<Int, Int> {
        val b = if (inCountIn(beat)) beat - countInBeats else songBeat(beat) ?: (beat - countInBeats)
        val bar = floor(b.toDouble() / meter.beats).toInt()
        val inBar = b - bar * meter.beats
        return (if (b < 0) bar else bar + 1) to inBar
    }

    /** 2 = accent principal, 1 = secundari, 0 = normal. */
    fun accent(beat: Int): Int {
        val inBar = barAndBeat(beat).second
        return when {
            inBar == 0 -> 2
            inBar in meter.secondary -> 1
            else -> 0
        }
    }
}
