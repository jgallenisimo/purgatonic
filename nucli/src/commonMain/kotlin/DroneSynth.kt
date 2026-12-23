package cat.cellodrone.proves

import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/**
 * Port del prototip Python (fase0/cellodrone/synth.py). Ha de generar exactament
 * la mateixa llista de parcials: l'anàlisi la llegeix del fitxer JSON de la sessió.
 */
data class Partial(val freq: Double, val amp: Double, val fundamental: Boolean = false)

/** El que sona: una fonamental (0 = do … 11 = si) i un tipus del catàleg (Chords.kt). */
data class Chord(val root: Int, val type: ChordType) {
    val label: String get() = "${NOTE_NAMES[root]} ${type.spoken}".trim()
}

val NOTE_NAMES = listOf("do", "do♯", "re", "mi♭", "mi", "fa", "fa♯", "sol", "la♭", "la", "si♭", "si")

/** Amplitud: ample = octaves 2 a 6 (la4 = La de referència), més suaus com més agudes; estret = només l'octava 4. */
enum class Width(val code: String, val label: String, val octaves: Map<Int, Double>) {
    WIDE("ampli", "Ample (5 octaves)", linkedMapOf(2 to 0.9, 3 to 1.0, 4 to 0.8, 5 to 0.55, 6 to 0.35)),
    NARROW("estret", "Estret (1 octava)", linkedMapOf(4 to 1.0)),
}

object DroneDesign {
    const val FIFTH_WEIGHT = 0.85
    const val OTHER_WEIGHT = 0.7

    fun midiToFreq(midi: Double, a4: Double) = a4 * 2.0.pow((midi - 69) / 12.0)

    /**
     * Notes com a (freqüència, pes). TEMPERAT: tot en temperament igual. NATURAL: cada nota
     * excepte la fonamental es desvia els cents del catàleg, f = f_temperada × 2^(cents/1200).
     */
    fun chordNotes(chord: Chord, natural: Boolean, a4: Double, width: Width = Width.WIDE): List<Pair<Double, Double>> {
        val notes = mutableListOf<Pair<Double, Double>>()
        for ((octave, w) in width.octaves) {
            val rootMidi = 12 * (octave + 1) + chord.root
            notes += midiToFreq(rootMidi.toDouble(), a4) to w
            for (iv in chord.type.intervals) {
                var f = midiToFreq((rootMidi + iv.semitones).toDouble(), a4)
                if (natural) f *= 2.0.pow(iv.cents / 1200.0)
                notes += f to w * (if (iv.semitones == 7) FIFTH_WEIGHT else OTHER_WEIGHT)
            }
        }
        return notes
    }

    /** So pur: una sinusoide per nota, de greu a agut, sense vibrat. */
    fun chordPartials(chord: Chord, natural: Boolean, a4: Double, width: Width = Width.WIDE): List<Partial> =
        chordNotes(chord, natural, a4, width).map { (f, w) -> Partial(f, w, true) }.sortedBy { it.freq }
}

/**
 * Oscil·lador additiu. Fase en doble precisió per mostra, sense reservar memòria
 * dins de render(). El volum canvia amb rampa per evitar clics.
 */
class DroneVoice(partials: List<Partial>, private val sampleRate: Int, seed: Long = 1) {
    private val inc = DoubleArray(partials.size) { 2 * PI * partials[it].freq / sampleRate }
    private val amp: DoubleArray
    private val phase: DoubleArray
    private var gain = 0.0
    @Volatile var targetGain = 0.0

    init {
        val rnd = JavaRandom(seed)
        phase = DoubleArray(partials.size) { rnd.nextDouble() * 2 * PI }
        // Valor eficaç Loudness.LEVEL_RMS a volum màxim; els pics que passin del sostre els agafa el limitador.
        val rms = kotlin.math.sqrt(partials.sumOf { it.amp * it.amp } / 2)
        amp = DoubleArray(partials.size) { partials[it].amp * Loudness.LEVEL_RMS / max(rms, 1e-9) }
    }

    private var mixBuf = DoubleArray(0)
    private val limiter = Limiter(sampleRate)

    fun render(out: ShortArray, frames: Int) {
        if (mixBuf.size < frames) mixBuf = DoubleArray(frames)
        mixBuf.fill(0.0, 0, frames)
        mix(mixBuf, frames)
        limiter.process(mixBuf, 0, frames)
        for (i in 0 until frames) out[i] = (mixBuf[i].coerceIn(-1.0, 1.0) * 32767).toInt().toShort()
    }

    /** Suma el drone (amb el volum i la rampa de 50 ms) a out[from until from + frames], sense retallar. */
    fun mix(out: DoubleArray, frames: Int, from: Int = 0) {
        val step = 1.0 / (0.05 * sampleRate)        // rampa de 50 ms
        for (i in from until from + frames) {
            val tg = targetGain
            gain += (tg - gain).coerceIn(-step, step)
            var s = 0.0
            for (j in inc.indices) {
                s += amp[j] * sin(phase[j])
                phase[j] += inc[j]
                if (phase[j] > 2 * PI) phase[j] -= 2 * PI
            }
            out[i] += s * gain
        }
    }

    val silent: Boolean get() = abs(gain) < 1e-6 && targetGain == 0.0
}

/**
 * Volum (Jordi, 23-12-2026: el lliscador només es notava a l'esquerra i volia més so).
 * - El lliscador va en decibels: posició p de 0 a 1 → guany 10^(RANGE_DB·(p−1)/20); p = 0 és silenci.
 *   Cada tram del lliscador canvia el volum la mateixa quantitat a l'oïda (de −40 dB a 0 dB).
 * - Nivell a volum màxim: valor eficaç 0,30 (abans 0,18): +4,4 dB. Amb els acords més densos (25 notes)
 *   això fa pics de fins a ~1,4: el limitador els rebaixa (fins a −3 dB, un 6 % del temps) sense retallar.
 * No depèn del volum del sistema. La web fa servir les mateixes xifres.
 */
object Loudness {
    const val LEVEL_RMS = 0.30
    const val OLD_LEVEL_RMS = 0.18
    const val RANGE_DB = 40.0

    fun gain(position: Double): Double =
        if (position <= 0.0) 0.0 else 10.0.pow(RANGE_DB * (position.coerceAtMost(1.0) - 1.0) / 20.0)

    fun position(gain: Double): Double =
        if (gain <= 0.0) 0.0 else (1.0 + 20.0 * kotlin.math.log10(gain) / RANGE_DB).coerceIn(0.0, 1.0)

    /** Volum desat per les versions anteriors (lineal, nivell 0,18) → posició nova que sona igual. */
    fun migrate(oldLinear: Double): Double = position(oldLinear * OLD_LEVEL_RMS / LEVEL_RMS)
}

/**
 * Limitador de pics amb 5 ms d'anticipació: mai no deixa passar res per sobre de CEILING i, com que
 * veu venir els pics, abaixa el guany a poc a poc en comptes de retallar (el so continua net).
 * Va mostra a mostra, així que no depèn de la mida dels blocs.
 *   need[n] = min(1, CEILING/|x[n]|)
 *   m[n]    = mínim de need en les últimes L+1 mostres (L = 5 ms)
 *   g[n]    = min(m[n], g[n−1] + (1 − g[n−1])·(1 − e^(−1/(RELEASE_S·sr))))
 *   y[n]    = x[n − L] · g[n]
 */
class Limiter(sampleRate: Int) {
    companion object {
        const val CEILING = 0.98
        const val LOOKAHEAD_S = 0.005
        const val RELEASE_S = 0.25
    }
    private val l = kotlin.math.round(LOOKAHEAD_S * sampleRate).toInt().coerceAtLeast(1)
    private val delay = DoubleArray(l)
    private var dPos = 0
    private val rel = 1 - kotlin.math.exp(-1.0 / (RELEASE_S * sampleRate))
    private var g = 1.0
    // Cua monòtona per al mínim de finestra: valors i número de mostra
    private val qVal = DoubleArray(l + 2)
    private val qIdx = DoubleArray(l + 2)     // Double i no Long: a JavaScript els Long són molt lents
    private var qHead = 0
    private var qSize = 0
    private var n = 0.0

    fun process(buf: DoubleArray, from: Int, frames: Int) {
        val cap = qVal.size
        for (i in from until from + frames) {
            val x = buf[i]
            val a = abs(x)
            val need = if (a > CEILING) CEILING / a else 1.0
            // treu de la cua els valors més grans (no poden ser mai el mínim) i els que ja han sortit
            while (qSize > 0 && qVal[(qHead + qSize - 1) % cap] >= need) qSize--
            qVal[(qHead + qSize) % cap] = need; qIdx[(qHead + qSize) % cap] = n; qSize++
            while (qIdx[qHead] < n - l) { qHead = (qHead + 1) % cap; qSize-- }
            val m = qVal[qHead]
            g = minOf(m, g + (1 - g) * rel)
            val delayed = delay[dPos]
            delay[dPos] = x
            dPos = (dPos + 1) % l
            buf[i] = delayed * g
            n++
        }
    }
}

/** El mateix generador que java.util.Random: així les fases inicials són idèntiques a Android i a la web. */
internal class JavaRandom(seed: Long) {
    private var state = (seed xor 0x5DEECE66DL) and MASK

    private fun next(bits: Int): Int {
        state = (state * 0x5DEECE66DL + 0xBL) and MASK
        return (state ushr (48 - bits)).toInt()
    }

    fun nextDouble(): Double = ((next(26).toLong() shl 27) + next(27)) * (1.0 / (1L shl 53))

    private companion object { const val MASK = (1L shl 48) - 1 }
}
