package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.sin

class PitchTest {
    private val sr = 48000
    private val det = PitchDetector(sr)

    /** So de corda sintètic: harmònics que baixen, fases a l'atzar i una mica de soroll. */
    private fun tone(hz: Double, seed: Long, noise: Double = 0.005, start: Int = 0): FloatArray {
        val r = java.util.Random(seed)
        val ph = DoubleArray(8) { r.nextDouble() * 2 * PI }
        return FloatArray(det.frameSize) { i ->
            val t = (i + start).toDouble() / sr
            var v = 0.0
            for (k in 1..8) if (hz * k < sr / 2.2) v += sin(2 * PI * hz * k * t + ph[k - 1]) * 0.3 / k
            (v + noise * (r.nextDouble() * 2 - 1)).toFloat()
        }
    }

    @Test fun precisioDeDecimesDeCent() {
        var worst = 0.0
        for (hz0 in listOf(65.41, 73.42, 98.0, 130.8, 146.8, 196.0, 220.0, 293.7, 329.6, 440.0, 587.3, 659.3, 880.0, 1174.7)) {
            for (cents in listOf(-14.0, 2.0, 16.0, 0.0)) {
                val hz = hz0 * Math.pow(2.0, cents / 1200)
                val f = det.detect(tone(hz, (hz * 1000).toLong()))!!
                val err = abs(1200 * log2(f / hz))
                worst = maxOf(worst, err)
            }
        }
        println("Pitch: error màxim ${"%.3f".format(worst)} cents")
        assertTrue("error $worst", worst < 0.3)
    }

    @Test fun silenciISoroll() {
        assertNull(det.detect(FloatArray(det.frameSize)))
        val r = java.util.Random(3)
        assertNull(det.detect(FloatArray(det.frameSize) { (r.nextGaussian() * 0.2).toFloat() }))
    }

    @Test fun llegeixNota() {
        val q = Reading.of(442.0 * Math.pow(2.0, 2.0 / 1200), 442.0)
        assertEquals("la", q.noteName); assertEquals(4, q.octave); assertEquals(2.0, q.cents, 1e-9)
        val c2 = Reading.of(65.0, 440.0)
        assertEquals("do", c2.noteName); assertEquals(2, c2.octave)
    }
}
