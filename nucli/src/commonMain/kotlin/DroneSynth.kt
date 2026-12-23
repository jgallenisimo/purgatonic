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
        // Valor eficaç de 0,18 a volum 1: amb fases aleatòries el pic queda per sota de ~0,8.
        val rms = kotlin.math.sqrt(partials.sumOf { it.amp * it.amp } / 2)
        amp = DoubleArray(partials.size) { partials[it].amp * 0.18 / max(rms, 1e-9) }
    }

    private var mixBuf = DoubleArray(0)

    fun render(out: ShortArray, frames: Int) {
        if (mixBuf.size < frames) mixBuf = DoubleArray(frames)
        mixBuf.fill(0.0, 0, frames)
        mix(mixBuf, frames)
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
