package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * Escales simulades amb so (harmònics com d'un instrument de corda) passades pel mateix detector que fa servir
 * l'app, a diverses velocitats, lligades i separades. Comprova que el repte d'escales les reconeix senceres.
 */
class ScalesAudioTest {
    private val sr = 48000

    /** Àudio d'una seqüència: notesPerMin, lligat (fase contínua) o separat (30 ms de silenci entre notes). */
    private fun audio(steps: List<Scales.Step>, notesPerMin: Int, legato: Boolean, cents: (Int) -> Double = { 0.0 }): FloatArray {
        val per = (sr * 60.0 / notesPerMin).toInt()
        val out = FloatArray(per * steps.size + sr)          // + 1 s de silenci al final
        var phase = 0.0
        val rnd = java.util.Random(7)
        steps.forEachIndexed { i, s ->
            val f = 442.0 * Math.pow(2.0, (s.midi - 69 + (s.cents + cents(i)) / 100) / 12)
            for (k in 0 until per) {
                phase += 2 * PI * f / sr
                val gap = !legato && k > per - sr * 30 / 1000
                val env = if (gap) 0.0 else minOf(1.0, k / (sr * 0.01))
                var v = 0.0
                for (h in 1..6) v += sin(phase * h) / h
                out[i * per + k] = (0.3 * env * v + 0.003 * rnd.nextGaussian()).toFloat()
            }
        }
        for (k in per * steps.size until out.size) out[k] = (0.003 * rnd.nextGaussian()).toFloat()
        return out
    }

    private fun run(x: FloatArray, auto: Boolean = true, root: Int = 7, type: Int = 0, tol: Double = 5.0): Scales.Session {
        val s = Scales.Session(Tonality.ROOTS[root], Scales.TYPES[type], true, tol,
            if (auto) listOf(2, 3, 4) else listOf(2), if (auto) listOf(1, 2, 3, 4) else listOf(1))
        return feed(s, x)
    }

    private fun feed(s: Scales.Session, x: FloatArray): Scales.Session {
        val det = PitchDetector(sr)
        val frame = FloatArray(det.frameSize)
        var pos = 0
        while (pos + 1024 <= x.size) {
            System.arraycopy(frame, 1024, frame, 0, frame.size - 1024)
            System.arraycopy(x, pos, frame, frame.size - 1024, 1024)
            pos += 1024
            s.feed(det.detect(frame), 442.0, 21)
            if (s.ended) break
        }
        return s
    }

    private fun report(octaves: Int, start: Int, speed: Int, legato: Boolean, root: Int = 7): Triple<Boolean, Int, Int> {
        val steps = Scales.sequence(Tonality.ROOTS[root], start, Scales.TYPES[0], octaves, true)
        val s = run(audio(steps, speed, legato), root = root)
        val c = s.pick()
        val ok = c.t.finished && c.octaves == octaves && c.start == start
        val missed = c.t.ms.count { it == 0L }
        println("${Tonality.ROOTS[root].name} $start, $octaves oct, $speed notes/min, ${if (legato) "lligat" else "separat"}: " +
            "${if (ok) "OK" else "MAL (${c.start}/${c.octaves}, acabada=${c.t.finished}, nota ${c.t.index}/${c.t.steps.lastIndex})"}, " +
            "verd ${c.t.percentNow} %, notes perdudes $missed, acaba sola=${s.ended}" +
            if (ok) "" else " | " + s.cands.joinToString { "${it.start}/${it.octaves}:${it.t.index},${it.t.ms.last()}" })
        return Triple(ok, c.t.percentNow, missed)
    }

    /** Arpegis amb so simulat: seqüències d'1 a 3 octaves, detectades soles, repetint o no la tònica entre arpegis. */
    @Test fun arpegis() {
        fun one(root: Int, numbers: List<Int>, octaves: Int, speed: Int, legato: Boolean, repeatTonic: Boolean) {
            val r = Tonality.ROOTS[root]; val arps = Arpeggios.ALL.filter { it.number in numbers }
            val seq = { st: Int, o: Int -> Arpeggios.sequence(r, st, arps, o, true) }
            val played = seq(2, octaves).flatMap { if (repeatTonic && it.link) listOf(it, it) else listOf(it) }
            val s = Scales.Session(5.0, listOf(2, 3, 4), listOf(1, 2, 3, 4), seq)
            feed(s, audio(played, speed, legato))
            val c = s.pick(); val what = "${r.name} $numbers $octaves oct $speed/min lligat=$legato repetida=$repeatTonic: ${c.start}/${c.octaves} ${c.t.percentNow} %"
            println(what)
            assertTrue(what, c.t.finished && c.start == 2 && c.octaves == octaves && s.ended)
            assertEquals(what, 0, c.t.ms.count { it == 0L })
            assertTrue(what, c.t.percentNow >= 95 && c.t.regularity() == 100)
        }
        for (speed in listOf(120, 240, 300)) for (legato in listOf(true, false)) for (rep in listOf(false, true)) {
            one(0, listOf(1, 2, 3, 4, 5, 6, 7, 8, 9), 1, speed, legato, rep)
            one(7, listOf(2, 5, 8), 2, speed, legato, rep)
        }
        for (n in 1..9) one(3, listOf(n), 2, 180, true, false)
        one(0, listOf(3, 6), 3, 180, true, false)
        val flesch = Arpeggios.FLESCH.map { it.number }
        for (speed in listOf(120, 240, 300)) for (legato in listOf(true, false)) for (rep in listOf(false, true)) for (set in listOf(flesch, (1..11).toList())) one(0, set, 1, speed, legato, rep)
        for (n in listOf(10, 11)) for (root in listOf(3, 6)) one(root, listOf(n), 2, 180, true, false)
        one(0, flesch, 3, 240, true, false)
    }

    @Test fun velocitats() {
        // sol: 1-3 octaves des de sol2 i 2 des de sol3; do: 4 octaves des de do2 (sol2 + 4 octaves passa del que sent l'afinador)
        val cases = listOf(Triple(1, 2, 7), Triple(2, 2, 7), Triple(3, 2, 7), Triple(2, 3, 7), Triple(4, 2, 0))
        for (speed in listOf(120, 180, 240, 300, 360, 480, 600)) for (legato in listOf(true, false)) for ((o, st, root) in cases) {
            val (ok, green, missed) = report(o, st, speed, legato, root)
            if (speed > 360) continue
            assertTrue("$speed $o oct", ok)                       // fins a 360 notes/min, l'escala es reconeix sencera
            assertEquals("$speed $o oct", 0, missed)               // i fins a 360, sense perdre cap nota
            assertTrue("$speed $o oct verd $green", green >= 95)
        }
    }
}
