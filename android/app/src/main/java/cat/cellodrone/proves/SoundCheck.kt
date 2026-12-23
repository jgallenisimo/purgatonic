package cat.cellodrone.proves

import kotlin.math.log10

/**
 * Comprova si la veu arribarà prou per sobre del drone perquè l'escolta contínua funcioni.
 * Llindars mesurats amb les preses de Jordi (22-12-2026): amb la veu ~13 dB per sobre del drone
 * s'entenen totes les ordres; amb 8 dB alguna falla; per sota, la majoria.
 */
object SoundCheck {
    const val GOOD_MARGIN_DB = 13.0
    const val MIN_MARGIN_DB = 8.0

    enum class Verdict { GOOD, TIGHT, BAD }

    data class Result(val droneDb: Double, val voiceDb: Double, val heard: String) {
        val margin get() = voiceDb - droneDb
        val verdict get() = when {
            margin >= GOOD_MARGIN_DB -> Verdict.GOOD
            margin >= MIN_MARGIN_DB -> Verdict.TIGHT
            else -> Verdict.BAD
        }
    }

    /** Nivell (dBFS) de cada tros de 50 ms. */
    fun frameLevels(buf: ShortArray, n: Int, rate: Int): List<Double> {
        val w = rate / 20
        val out = ArrayList<Double>(n / w + 1)
        var i = 0
        while (i + w <= n) {
            var e = 0.0
            for (j in i until i + w) { val v = buf[j] / 32768.0; e += v * v }
            out += 10 * log10(e / w + 1e-12)
            i += w
        }
        return out
    }

    /** Nivell mitjà (potència) d'una sèrie de trossos: el del drone sol. */
    fun meanDb(levels: List<Double>): Double {
        if (levels.isEmpty()) return -120.0
        return 10 * log10(levels.sumOf { Math.pow(10.0, it / 10) } / levels.size)
    }

    /** Percentil 90 dels trossos: el nivell de la veu mentre es parla. */
    fun voiceDb(levels: List<Double>): Double {
        if (levels.isEmpty()) return -120.0
        val s = levels.sorted()
        return s[((s.size - 1) * 0.9).toInt()]
    }

}
