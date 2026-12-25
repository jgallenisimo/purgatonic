package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadows.ShadowAudioTrack

/** AudioTrack simulat que s'espera com un de debò (deu vegades més de pressa) i ensenya el que s'hi escriu. */
@Implements(android.media.AudioTrack::class)
class CapturingTrack : ShadowAudioTrack() {
    companion object { @Volatile var sink: (ShortArray, Int) -> Unit = { _, _ -> } }
    @Implementation fun write(data: ShortArray, offset: Int, size: Int): Int { sink(data, size); Thread.sleep(1); return size }
}

/** El motor de debò amb un AudioTrack simulat: engegar, canviar, aturar i tornar a engegar a mitja cua. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], shadows = [CapturingTrack::class])
class EngineTest {
    @Volatile private var maxJump = 0
    @Volatile private var last = 0
    @Volatile private var peak = 0
    @Volatile private var stereo = false
    private val threads get() = Thread.getAllStackTraces().keys.count { (it.name == "drone" || it.name == "acompanyament") && it.isAlive }

    @Before fun listen() {
        CapturingTrack.sink = { s, n ->
            for (i in 0 until n / 2) {
                val l = s[2 * i].toInt(); val r = s[2 * i + 1].toInt()
                maxJump = maxOf(maxJump, Math.abs(l - last)); last = l
                peak = maxOf(peak, Math.abs(l)); if (l != r) stereo = true
            }
        }
    }

    private fun sound(root: Int, code: String, t: Timbre) = DroneDesign.sound(Chord(root, Chords.byCode(code)), true, 442.0, t)
    private fun waitEnd() { val end = System.currentTimeMillis() + 20000; while (threads > 0 && System.currentTimeMillis() < end) Thread.sleep(20); assertEquals(0, threads) }

    @Test fun droneEngine() {
        val e = AudioEngine()
        e.start(sound(0, "M", Timbre.WARM), 0.8); Thread.sleep(300)
        repeat(30) { e.start(sound(it % 12, "m", Timbre.entries[it % 3]), 0.8); Thread.sleep(10) }
        repeat(30) { e.stop(); Thread.sleep((it % 7).toLong()); e.start(sound(2, "m", Timbre.ORGAN), 0.8); assertTrue(threads <= 2) }
        e.stop(); waitEnd()
        assertTrue(peak > 3000); assertTrue(stereo); assertEquals(0, last)
        println("motor: pic $peak, salt màxim entre mostres $maxJump")
        // Després d'acabar del tot, torna a engegar
        peak = 0; e.start(sound(9, "nota", Timbre.PURE), 0.8); Thread.sleep(300); assertEquals(1, threads); e.stop(); waitEnd()
        assertTrue(peak > 3000)
    }

    @Test fun sequence() {
        val steps = listOf(Step(0, Chords.byCode("M"), 1), Step(7, Chords.byCode("7"), 1), Step(0, null, 1), Step(0, Chords.byCode("M"), 2))
        val p = SequencePlayer().apply { tempo = 240.0; chordVolume = 0.8; clickVolume = 0.5 }
        p.start(Timeline(steps, Meter.M4_4, 1, false), steps.map { s -> s.type?.let { sound(s.root, it.code, Timbre.WARM) } }, true)
        val end = System.currentTimeMillis() + 20000
        while (!p.finished && System.currentTimeMillis() < end) Thread.sleep(10)
        assertTrue(p.finished); p.stop(); waitEnd(); assertEquals(0, last); assertTrue(peak > 3000)
        p.start(Timeline(steps, Meter.M4_4, 0, true), steps.map { s -> s.type?.let { sound(s.root, it.code, Timbre.ORGAN) } }, true)
        Thread.sleep(100); p.stop(); waitEnd()
    }
}
