package cat.cellodrone.proves

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * Detecció de l'altura (YIN) per a l'afinador. Funció pura, sense Android: les proves la fan servir igual.
 *
 * Dos passos: primer YIN amb el senyal reduït a la meitat de mostres (ràpid) per trobar el període; després
 * es refina amb totes les mostres, només al voltant d'aquell període, i interpolació parabòlica. Així l'error
 * queda per sota d'una dècima de cent en sons estables (vegeu PitchTest).
 */
class PitchDetector(private val sampleRate: Int, private val minHz: Double = 55.0, private val maxHz: Double = 1400.0) {
    /** Mostres que cal passar a detect(): prou per a 2 períodes de la nota més greu i una finestra llarga. */
    val frameSize: Int = run {
        val maxTau = (sampleRate / minHz).toInt() + 2
        var n = 1; while (n < maxTau * 3) n *= 2; n
    }
    private val half = FloatArray(frameSize / 2)
    private val cmnd = DoubleArray(frameSize / 4 + 1)

    /** Freqüència en Hz, o null si no hi ha una nota clara (silenci, soroll, diverses notes). */
    fun detect(x: FloatArray): Double? {
        require(x.size >= frameSize)
        // 1) YIN amb mitja freqüència de mostreig (mitjana de parells: filtre passa-baixos senzill).
        for (i in half.indices) half[i] = (x[2 * i] + x[2 * i + 1]) * 0.5f
        val sr2 = sampleRate / 2.0
        val tauMin = (sr2 / maxHz).toInt().coerceAtLeast(2)
        val tauMax = (sr2 / minHz).toInt().coerceAtMost(half.size / 2 - 2)
        val w = half.size - tauMax - 1
        var energy = 0.0
        for (j in 0 until w) energy += half[j] * half[j]
        if (energy / w < 1e-7) return null                       // silenci
        cmnd[0] = 1.0
        var running = 0.0
        for (tau in 1..tauMax) {
            var d = 0.0
            for (j in 0 until w) { val e = half[j] - half[j + tau]; d += e * e }
            running += d
            cmnd[tau] = if (running > 0) d * tau / running else 1.0
        }
        var tau = -1
        for (t in tauMin..tauMax) {
            if (cmnd[t] < THRESHOLD) {
                var u = t
                while (u + 1 <= tauMax && cmnd[u + 1] < cmnd[u]) u++
                tau = u; break
            }
        }
        if (tau < 0) return null
        // 2) Refinament amb totes les mostres: mínim de la diferència al voltant d'un període (paràbola), i
        //    després a m períodes (tants com càpiguen en mig marc): l'error es divideix per m.
        val p1 = refine(x, 2.0 * (tau + parabola(cmnd, tau, tauMax)), 1) ?: return null
        val m = ((x.size / 2 - 8) / p1).toInt().coerceAtLeast(1)
        val p = if (m > 1) refine(x, p1, m) ?: p1 else p1
        return sampleRate / p
    }

    /** Període refinat buscant el mínim de la diferència a prop de m·period. */
    private fun refine(x: FloatArray, period: Double, m: Int): Double? {
        val centre = (m * period).roundToInt()
        val lo = (centre - 3).coerceAtLeast(2)
        val hi = (centre + 3).coerceAtMost(x.size / 2 - 2)
        if (lo > hi) return null
        val w = x.size - hi - 2
        val d = DoubleArray(hi + 2)
        var best = lo; var bestD = Double.MAX_VALUE
        for (t in (lo - 1)..(hi + 1)) {
            var s = 0.0
            for (j in 0 until w) { val e = x[j] - x[j + t]; s += e * e }
            d[t] = s
            if (t in lo..hi && s < bestD) { bestD = s; best = t }
        }
        return (best + parabola(d, best, hi + 1)) / m
    }

    private fun parabola(v: DoubleArray, i: Int, max: Int): Double {
        if (i < 1 || i >= max) return 0.0
        val den = v[i - 1] - 2 * v[i] + v[i + 1]
        return if (abs(den) > 1e-12) (0.5 * (v[i - 1] - v[i + 1]) / den).coerceIn(-0.5, 0.5) else 0.0
    }

    companion object { private const val THRESHOLD = 0.15 }
}

/** Una freqüència llegida com a nota temperada (amb el La triat) i desviació en cents. */
data class Reading(val midi: Int, val cents: Double) {
    val noteName: String get() = NOTE_NAMES[((midi % 12) + 12) % 12]
    val octave: Int get() = midi / 12 - 1          // numeració científica: la4 = 440 Hz

    companion object {
        fun of(hz: Double, a4: Double): Reading {
            val n = 69 + 12 * log2(hz / a4)
            val m = n.roundToInt()
            return Reading(m, (n - m) * 100)
        }
    }
}
