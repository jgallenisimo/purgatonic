package cat.cellodrone.proves

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Colors del repte d'escales segons la desviació respecte de l'objectiu (Jordi, 30-12-2026): verd dins la tolerància,
 * massa agut de groc cap a taronja, massa greu de blau fluix cap a blau marí, i vermell quan passa de ±30 cents.
 */
object PitchColors {
    const val LIMIT = 30.0
    const val GREEN = 0xFF2E9E5B.toInt()
    const val RED = 0xFFD02626.toInt()
    const val YELLOW = 0xFFFFDD4A.toInt()
    const val ORANGE = 0xFFF28A1C.toInt()
    const val LIGHT_BLUE = 0xFF9AD0F7.toInt()
    const val NAVY = 0xFF1C3A8A.toInt()

    enum class Zone { GREEN, SHARP, FLAT, RED }

    fun zone(dev: Double, tolerance: Double) = when {
        abs(dev) <= tolerance + 1e-9 -> Zone.GREEN
        abs(dev) > LIMIT -> Zone.RED
        dev > 0 -> Zone.SHARP
        else -> Zone.FLAT
    }

    fun color(dev: Double, tolerance: Double): Int {
        val k = ((abs(dev) - tolerance) / (LIMIT - tolerance)).coerceIn(0.0, 1.0)
        return when (zone(dev, tolerance)) {
            Zone.GREEN -> GREEN
            Zone.RED -> RED
            Zone.SHARP -> mix(YELLOW, ORANGE, k)
            Zone.FLAT -> mix(LIGHT_BLUE, NAVY, k)
        }
    }

    private fun mix(a: Int, b: Int, k: Double): Int {
        fun ch(s: Int): Int { val x = (a shr s) and 255; val y = (b shr s) and 255; return (x + (y - x) * k).roundToInt() shl s }
        return (255 shl 24) or ch(16) or ch(8) or ch(0)
    }

    /** Negre o blanc, el que es llegeixi millor a sobre del color. */
    fun textOn(color: Int): Int {
        val l = 0.299 * ((color shr 16) and 255) + 0.587 * ((color shr 8) and 255) + 0.114 * (color and 255)
        return if (l > 135) 0xFF111111.toInt() else 0xFFFFFFFF.toInt()
    }
}
