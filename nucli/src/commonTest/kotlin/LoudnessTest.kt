package cat.cellodrone.proves

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LoudnessTest {
    @Test
    fun sliderIsInDecibels() {
        assertEquals(1.0, Loudness.gain(1.0), 1e-12)
        assertEquals(0.1, Loudness.gain(0.5), 1e-12)
        assertEquals(0.0, Loudness.gain(0.0))
        assertEquals(0.7, Loudness.position(Loudness.gain(0.7)), 1e-12)
    }

    /** A volum màxim, cap acord passa del sostre i tots sonen al nivell previst. */
    @Test
    fun fullVolumeNeverClips() {
        for (type in Chords.TYPES) for (timbre in Timbre.entries) {
            val p = DronePlayer(44100)
            p.setSound(DroneDesign.sound(Chord(7, type), true, 442.0, timbre)); p.setVolume(1.0); p.start()
            repeat(320) { p.render(128) }
            val out = List(700) { p.render(128); p.left.take(128) }.flatten()
            assertTrue(out.maxOf { abs(it) } <= Limiter.CEILING + 1e-9, type.code)
            val rms = sqrt(out.sumOf { it * it } / out.size)
            if (timbre == Timbre.PURE) assertTrue(rms in 0.24..0.32, "${type.code}: $rms")
        }
    }
}
