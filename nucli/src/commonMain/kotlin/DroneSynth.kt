package cat.cellodrone.proves

import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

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

/**
 * Tipus de so (Jordi, 25-12-2026). Tots fan sonar NOMÉS notes de l'acord: la nota i les seves octaves. Cap harmònic
 * 3, 5, 7…, perquè afegeixen notes estranyes (en Re menor se sentien la setena i la novena).
 * - octaves: força de la mateixa nota 1, 2 i 3 octaves més amunt.
 * - cutoff: freqüència on comencen a caure els aguts, suaument (0 = no cauen).
 * - low: força de les notes que no són fonamental ni quinta per sota de 160 Hz (tan juntes enterboleixen).
 * - move: quant es mou, molt a poc a poc, el volum de cada nota. La freqüència no es mou mai.
 */
enum class Timbre(val code: String, val label: String, val octaves: List<Double>, val cutoff: Double, val low: Double, val move: Double) {
    PURE("pur", "Pur", emptyList(), 0.0, 1.0, 0.0),
    WARM("calid", "Càlid", listOf(0.25, 0.06), 620.0, 0.4, 0.34),
    ORGAN("orgue", "Orgue", listOf(0.6, 0.35, 0.15), 2200.0, 0.6, 0.05);

    companion object {
        fun byCode(code: String?) = entries.firstOrNull { it.code == code } ?: PURE
    }
}

/** El que ha de sonar, amb el nivell definitiu a volum màxim. */
class Sound(val partials: List<Partial>, val move: Double)

object DroneDesign {
    /** Octaves de l'acord (la4 = La de referència) i el seu pes: sempre ample, de la 2 a la 6. */
    val OCTAVES = linkedMapOf(2 to 0.9, 3 to 1.0, 4 to 0.8, 5 to 0.55, 6 to 0.35)
    /** Cap octava afegida passa d'aquí. */
    const val MAX_FREQ = 7000.0
    const val FIFTH_WEIGHT = 0.85
    const val OTHER_WEIGHT = 0.7

    fun midiToFreq(midi: Double, a4: Double) = a4 * 2.0.pow((midi - 69) / 12.0)

    /**
     * Notes com a (freqüència, pes). TEMPERAT: tot en temperament igual. NATURAL: cada nota
     * excepte la fonamental es desvia els cents del catàleg, f = f_temperada × 2^(cents/1200).
     */
    fun chordNotes(chord: Chord, natural: Boolean, a4: Double): List<Pair<Double, Double>> {
        val notes = mutableListOf<Pair<Double, Double>>()
        for ((octave, w) in OCTAVES) {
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
    fun chordPartials(chord: Chord, natural: Boolean, a4: Double): List<Partial> =
        chordNotes(chord, natural, a4).map { (f, w) -> Partial(f, w, true) }.sortedBy { it.freq }

    /** L'acord amb aquest timbre. Els tres sonen igual de forts (mateix valor eficaç amb ponderació A que el Pur). */
    fun sound(chord: Chord, natural: Boolean, a4: Double, timbre: Timbre): Sound {
        val raw = chordPartials(chord, natural, a4)
        val rms = sqrt(raw.sumOf { it.amp * it.amp } / 2)
        val pure = raw.map { it.copy(amp = it.amp * Loudness.LEVEL_RMS / max(rms, 1e-9)) }
        if (timbre == Timbre.PURE) return Sound(pure, 0.0)

        // chordNotes dona, per a cada octava, la fonamental i després els intervals en ordre
        val perOctave = 1 + chord.type.intervals.size
        val all = mutableListOf<Partial>()
        chordNotes(chord, natural, a4).forEachIndexed { n, (f, w) ->
            val i = n % perOctave
            val core = i == 0 || chord.type.intervals[i - 1].semitones == 7
            val weight = w * if (f < 160 && !core) timbre.low else 1.0
            for ((up, force) in (listOf(1.0) + timbre.octaves).withIndex()) {
                val freq = f * (1 shl up)
                if (up > 0 && freq >= MAX_FREQ) break
                all += Partial(freq, weight * force / sqrt(1 + (freq / timbre.cutoff).pow(2)), up == 0)
            }
        }
        // La mateixa nota arriba des de diverses octaves, exactament a la mateixa freqüència: es fon en un sol parcial.
        val merged = mutableListOf<Partial>()
        for (p in all.sortedBy { it.freq }) {
            val last = merged.lastOrNull()
            if (last != null && p.freq / last.freq - 1 < 1e-9)
                merged[merged.size - 1] = Partial(last.freq, last.amp + p.amp, last.fundamental || p.fundamental)
            else merged += p
        }
        val k = Loudness.weighted(pure) / Loudness.weighted(merged)
        return Sound(merged.map { it.copy(amp = it.amp * k) }, timbre.move)
    }
}

/**
 * Un acord sonant: un oscil·lador per parcial, en doble precisió i sense reservar memòria dins de mix().
 * Entra i surt amb una corba suau. Surt en estèreo: el moviment del volum (move) és diferent a cada costat.
 * previous: la veu que substitueix; els parcials que tenen la mateixa freqüència continuen sense cap salt.
 */
class DroneVoice(sound: Sound, private val sampleRate: Int, volume: Double, attackS: Double = ATTACK_S, seed: Long = 1, previous: DroneVoice? = null) {
    companion object {
        const val ATTACK_S = 0.8
        const val RELEASE_S = 1.2
        const val CHANGE_S = 0.3
    }
    private val n = sound.partials.size
    private val freq = DoubleArray(n) { sound.partials[it].freq }
    private val amp = DoubleArray(n) { sound.partials[it].amp }
    private val move = sound.move
    private val re = DoubleArray(n)
    private val im = DoubleArray(n)
    private val cosW = DoubleArray(n) { cos(2 * PI * freq[it] / sampleRate) }
    private val sinW = DoubleArray(n) { sin(2 * PI * freq[it] / sampleRate) }
    // Per a cada parcial, dues ones molt lentes (cicles de 5 a 20 s) i les seves fases a cada costat
    private val v1 = DoubleArray(n); private val v2 = DoubleArray(n)
    private val l1 = DoubleArray(n); private val l2 = DoubleArray(n)
    private val r1 = DoubleArray(n); private val r2 = DoubleArray(n)
    private var time = 0.0

    private var gain = volume
    @Volatile var targetGain = volume
    private var env = 0.0
    private var envTarget = 1.0
    private var envStep = 1.0 / (attackS * sampleRate)
    private var bufL = DoubleArray(0)
    private var bufR = DoubleArray(0)

    init {
        val rnd = JavaRandom(seed)
        for (j in 0 until n) { val p = rnd.nextDouble() * 2 * PI; re[j] = cos(p); im[j] = sin(p) }
        for (j in 0 until n) {
            v1[j] = 2 * PI * (0.05 + 0.06 * rnd.nextDouble()); v2[j] = 2 * PI * (0.12 + 0.08 * rnd.nextDouble())
            l1[j] = 2 * PI * rnd.nextDouble(); l2[j] = 2 * PI * rnd.nextDouble()
            r1[j] = 2 * PI * rnd.nextDouble(); r2[j] = 2 * PI * rnd.nextDouble()
        }
        if (previous != null) for (j in 0 until n) {
            val i = previous.freq.indexOfFirst { abs(it / freq[j] - 1) < 1e-9 }
            if (i >= 0) { re[j] = previous.re[i]; im[j] = previous.im[i] }
        }
    }

    /** L'acord s'apaga en aquests segons. */
    fun release(seconds: Double) { envTarget = 0.0; envStep = 1.0 / (seconds * sampleRate) }

    private fun level(j: Int, t: Double, a: DoubleArray, b: DoubleArray) =
        if (move == 0.0) amp[j] else amp[j] * (1 + move * (0.6 * sin(v1[j] * t + a[j]) + 0.4 * sin(v2[j] * t + b[j])))

    /** Suma l'acord (amb el volum, que canvia amb una rampa de 50 ms) a left i right, sense retallar. */
    fun mix(left: DoubleArray, right: DoubleArray, frames: Int, from: Int = 0) {
        if (frames <= 0) return
        if (bufL.size < frames) { bufL = DoubleArray(frames); bufR = DoubleArray(frames) }
        bufL.fill(0.0, 0, frames)
        bufR.fill(0.0, 0, frames)
        val end = time + frames.toDouble() / sampleRate
        for (j in 0 until n) {
            var c = re[j]; var s = im[j]
            val cw = cosW[j]; val sw = sinW[j]
            var a = level(j, time, l1, l2); var b = level(j, time, r1, r2)
            val da = (level(j, end, l1, l2) - a) / frames; val db = (level(j, end, r1, r2) - b) / frames
            for (i in 0 until frames) {
                bufL[i] += a * s; bufR[i] += b * s
                a += da; b += db
                val x = c * cw - s * sw
                s = s * cw + c * sw
                c = x
            }
            val g = 1.5 - 0.5 * (c * c + s * s)        // manté l'oscil·lador a amplitud 1
            re[j] = c * g; im[j] = s * g
        }
        time = end
        val step = 1.0 / (0.05 * sampleRate)
        val tg = targetGain
        for (i in 0 until frames) {
            gain += (tg - gain).coerceIn(-step, step)
            env += (envTarget - env).coerceIn(-envStep, envStep)
            val g = gain * (0.5 - 0.5 * cos(PI * env))
            left[from + i] += bufL[i] * g
            right[from + i] += bufR[i] * g
        }
    }

    /** Cert quan ja s'ha apagat del tot. */
    val silent: Boolean get() = envTarget == 0.0 && env < 1e-9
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

    /** Valor eficaç amb ponderació A: s'acosta més al volum que sent l'oïda. */
    fun weighted(partials: List<Partial>): Double = sqrt(partials.sumOf { p ->
        val q = p.freq * p.freq
        val a = 12194.0.pow(2) * q * q / ((q + 20.6.pow(2)) * sqrt((q + 107.7.pow(2)) * (q + 737.9.pow(2))) * (q + 12194.0.pow(2)))
        (p.amp * a).pow(2) / 2
    })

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
 * En estèreo, tots dos costats abaixen el guany alhora (x = el més fort dels dos).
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
    private val delayL = DoubleArray(l)
    private val delayR = DoubleArray(l)
    private var dPos = 0
    private val rel = 1 - kotlin.math.exp(-1.0 / (RELEASE_S * sampleRate))
    private var g = 1.0
    // Cua monòtona per al mínim de finestra: valors i número de mostra
    private val qVal = DoubleArray(l + 2)
    private val qIdx = DoubleArray(l + 2)     // Double i no Long: a JavaScript els Long són molt lents
    private var qHead = 0
    private var qSize = 0
    private var n = 0.0

    fun process(left: DoubleArray, right: DoubleArray, frames: Int) {
        val cap = qVal.size
        for (i in 0 until frames) {
            val a = max(abs(left[i]), abs(right[i]))
            val need = if (a > CEILING) CEILING / a else 1.0
            // treu de la cua els valors més grans (no poden ser mai el mínim) i els que ja han sortit
            while (qSize > 0 && qVal[(qHead + qSize - 1) % cap] >= need) qSize--
            qVal[(qHead + qSize) % cap] = need; qIdx[(qHead + qSize) % cap] = n; qSize++
            while (qIdx[qHead] < n - l) { qHead = (qHead + 1) % cap; qSize-- }
            val m = qVal[qHead]
            g = minOf(m, g + (1 - g) * rel)
            val l0 = delayL[dPos]; val r0 = delayR[dPos]
            delayL[dPos] = left[i]; delayR[dPos] = right[i]
            dPos = (dPos + 1) % l
            left[i] = l0 * g; right[i] = r0 * g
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
