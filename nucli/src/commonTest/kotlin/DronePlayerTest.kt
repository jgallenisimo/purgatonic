package cat.cellodrone.proves

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DronePlayerTest {
    private fun sound(root: Int) = DroneDesign.sound(Chord(root, Chords.byCode("M")), true, 442.0, Timbre.ORGAN)
    private fun DronePlayer.take(n: Int): List<Double> = List(n / 128) { render(128); left.take(128) }.flatten()

    /** Canviar d'acord, engegar i aturar no fan cap salt: cap pas entre mostres és més gran que el del so sostingut. */
    @Test
    fun noClicks() {
        val p = DronePlayer(48000)
        p.setSound(sound(0)); p.setVolume(1.0); p.start()
        val out = p.take(51200).toMutableList()
        val steady = out.takeLast(6400).zipWithNext { a, b -> abs(b - a) }.max()
        p.setSound(sound(7)); out += p.take(12800)
        p.stop(); out += p.take(64000)
        assertTrue(out.zipWithNext { a, b -> abs(b - a) }.max() < steady * 2)
        assertTrue(p.silent)
        assertEquals(0.0, out.last())
    }

    @Test
    fun silentUntilStarted() {
        val p = DronePlayer(44100)
        p.setSound(sound(2)); p.setVolume(0.6)
        assertTrue(p.take(1280).all { it == 0.0 })
    }
}
