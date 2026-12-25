package cat.cellodrone.proves

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SequencePlayerTest {
    private val sr = 48000
    private val lookahead = 240                    // retard del limitador
    private fun sound(root: Int) = DroneDesign.sound(Chord(root, Chords.byCode("M")), true, 442.0, Timbre.PURE)
    private fun SequencePlayer.take(n: Int): List<Double> = List(n / 128) { render(128); left.take(128) }.flatten()

    /** Mostres on comença a sonar alguna cosa després d'un silenci. */
    private fun onsets(x: List<Double>) = x.indices.filter { i ->
        abs(x[i]) > 1e-9 && (maxOf(0, i - 2000) until i).all { abs(x[it]) <= 1e-9 }
    }

    @Test
    fun clicksFallOnTheExactSample() {
        val p = SequencePlayer(sr, Timeline(emptyList(), Meter.M4_4, 0, true), emptyList(), clickOn = true)
        p.tempo = 90.0; p.clickVolume = 0.5
        val on = onsets(p.take(sr * 10))
        assertEquals(15, on.size)                  // 90 per minut durant 10 s
        // La primera mostra d'un clic és un zero (sin 0): el so comença una mostra després.
        on.forEachIndexed { k, i -> assertTrue(abs(i - (k * 32000 + lookahead + 1)) <= 1, "clic $k a $i") }
    }

    @Test
    fun tempoChangeKeepsTheBeatRunning() {
        val p = SequencePlayer(sr, Timeline(emptyList(), Meter.M4_4, 0, true), emptyList(), clickOn = true)
        p.tempo = 60.0; p.clickVolume = 0.5
        p.take(24064)                              // mig temps a 60…
        p.tempo = 120.0
        val on = onsets(p.take(sr))                // …i l'altre mig a 120: 0,25 s
        assertTrue(abs(on[0] - (12000 + lookahead)) < 200, "$on")
    }

    @Test
    fun countInThenChordsThenEnd() {
        val steps = listOf(Step(0, Chords.byCode("M"), 2), Step(0, null, 1), Step(7, Chords.byCode("M"), 1))
        val p = SequencePlayer(sr, Timeline(steps, Meter.M2_4, 1, loop = false), listOf(sound(0), null, sound(7)), clickOn = false)
        p.tempo = 120.0; p.chordVolume = 1.0; p.clickVolume = 0.0
        fun rms(x: List<Double>) = kotlin.math.sqrt(x.sumOf { it * it } / x.size)
        assertEquals(0.0, rms(p.take(47872)))                          // entrada, fins a 48.000: cap acord
        assertEquals(-1, p.step)
        p.take(4096); assertEquals(0, p.step); assertTrue(rms(p.take(38400)) > 0.2)
        p.take(9600); assertEquals(1, p.step); assertTrue(rms(p.take(9600)) < 1e-3)     // silenci, de 96.000 a 120.000
        p.take(19200); assertEquals(2, p.step)
        assertFalse(p.finished)
        p.take(57600); assertTrue(p.finished)
        assertEquals(0.0, rms(p.take(1280)))
    }

    @Test
    fun chordChangesAndStopDoNotClick() {
        val steps = listOf(Step(0, Chords.byCode("M"), 1), Step(7, Chords.byCode("M"), 1))
        val p = SequencePlayer(sr, Timeline(steps, Meter.M2_4, 0, loop = true), listOf(sound(0), sound(7)), clickOn = false)
        p.tempo = 120.0; p.chordVolume = 1.0
        val out = p.take(sr * 3).toMutableList()
        p.stop(); out += p.take(12800)
        // El pas més gran entre mostres no passa del doble del que té un acord sostingut.
        val steady = out.subList(6000, 20000).zipWithNext { a, b -> abs(b - a) }.max()
        assertTrue(out.zipWithNext { a, b -> abs(b - a) }.max() < steady * 2)
        assertTrue(p.finished)
    }
}
