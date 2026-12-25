package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.sqrt

class DroneSynthTest {
    private val sr = AudioEngine.SAMPLE_RATE

    private fun configs(run: (Chord, Boolean, Double) -> Unit) {
        for (type in Chords.TYPES) for (root in 0 until 12) for (natural in listOf(false, true)) for (a4 in Accompaniment.LA)
            run(Chord(root, type), natural, a4)
    }

    /** Cap timbre fa sonar res que no sigui una nota de l'acord, i l'afinació és la de sempre. */
    @Test fun onlyChordNotes() {
        var checked = 0
        configs { chord, natural, a4 ->
            val classes = (listOf(0.0) + chord.type.intervals.map { it.semitones + if (natural) it.cents / 100 else 0.0 }).map { it + chord.root - 9 }
            for (t in Timbre.entries) {
                val s = DroneDesign.sound(chord, natural, a4, t)
                for (p in s.partials) {
                    val semis = 12 * log2(p.freq / a4)
                    val off = classes.minOf { c -> val d = (semis - c).mod(12.0); minOf(d, 12 - d) }
                    assertTrue("$chord $natural $a4 $t ${p.freq}", off * 100 < 1e-6)
                    checked++
                }
                val freqs = s.partials.map { it.freq }
                DroneDesign.chordNotes(chord, natural, a4).forEach { (f, _) -> assertTrue(freqs.any { abs(it / f - 1) < 1e-12 }) }
            }
        }
        println("Parcials comprovats: $checked")
    }

    /** El Pur és exactament el so de la 4.0: una sinusoide per nota, valor eficaç 0,30. */
    @Test fun pureIsUnchanged() = configs { chord, natural, a4 ->
        val raw = DroneDesign.chordPartials(chord, natural, a4)
        val rms = sqrt(raw.sumOf { it.amp * it.amp } / 2)
        val s = DroneDesign.sound(chord, natural, a4, Timbre.PURE)
        assertEquals(5 * (1 + chord.type.intervals.size), s.partials.size)
        raw.zip(s.partials).forEach { (r, p) -> assertEquals(r.freq, p.freq, 0.0); assertEquals(r.amp * 0.30 / rms, p.amp, 1e-12) }
    }

    @Test fun sameLoudness() = configs { chord, natural, a4 ->
        val l = Timbre.entries.map { Loudness.weighted(DroneDesign.sound(chord, natural, a4, it).partials) }
        l.forEach { assertEquals(l[0], it, 1e-9) }
    }

    private fun render(voices: List<DroneVoice>, seconds: Double): Pair<DoubleArray, DoubleArray> {
        val n = (seconds * sr).toInt() / 480 * 480
        val l = DoubleArray(n); val r = DoubleArray(n)
        for (i in 0 until n step 480) voices.forEach { it.mix(l, r, 480, i) }
        return l to r
    }

    /** L'oscil·lador dona el mateix que la fórmula sin(2πft) després de 30 s: la freqüència no deriva. */
    @Test fun oscillatorDoesNotDrift() {
        val f = 1234.567
        val v = DroneVoice(Sound(listOf(Partial(f, 0.5)), 0.0), sr, 1.0, attackS = 0.01)
        val (l, r) = render(listOf(v), 30.0)
        val p0 = java.util.Random(1).nextDouble() * 2 * Math.PI
        for (i in l.size - 4800 until l.size) {
            assertEquals(0.5 * kotlin.math.sin(p0 + 2 * Math.PI * f * i / sr), l[i], 1e-6)
            assertEquals(l[i], r[i], 0.0)
        }
    }

    /** Engegar, canviar i aturar: cap salt més gran que el del so sostingut, i acaba en silenci. */
    @Test fun noClicks() {
        // Diferència sisena: gairebé no deixa passar l'acord (tot per sota de 7 kHz) i multiplica per 20 qualsevol salt.
        val k = doubleArrayOf(1.0, -6.0, 15.0, -20.0, 15.0, -6.0, 1.0)
        fun jump(x: DoubleArray, a: Int, b: Int) = (a + 6 until b).maxOf { i -> abs(k.indices.sumOf { k[it] * x[i - it] }) }
        val chords = listOf(Chord(0, Chords.byCode("M")), Chord(2, Chords.byCode("m")))
        for (t in Timbre.entries) {
            val a = DroneVoice(DroneDesign.sound(chords[0], true, 442.0, t), sr, 1.0)
            val (l1, r1) = render(listOf(a), 3.0)
            val b = DroneVoice(DroneDesign.sound(chords[1], true, 442.0, t), sr, 1.0, DroneVoice.CHANGE_S, previous = a)
            a.release(DroneVoice.CHANGE_S)
            val (l2, r2) = render(listOf(a, b), 3.0)
            assertTrue(a.silent)
            b.release(DroneVoice.RELEASE_S)
            val (l3, r3) = render(listOf(b), 2.0)
            assertTrue(b.silent)
            val x = l1 + l2 + l3; val y = r1 + r2 + r3
            val steady = max(jump(x, 2 * sr, 3 * sr - 100), jump(x, 5 * sr, 6 * sr - 100))
            val worst = listOf(0, 3 * sr, 6 * sr).maxOf { jump(x, max(0, it - 10), it + sr) }
            println("${t.label}: canvis ${"%.4f".format(worst)}, so sostingut ${"%.4f".format(steady)}")
            assertTrue("$t", worst < 1.5 * steady + 1e-4)
            // La prova és capaç de trobar un salt petit
            x[4 * sr] += 0.005
            assertTrue(jump(x, 4 * sr - 10, 4 * sr + 20) > 1.5 * steady + 1e-4)
            x[4 * sr] -= 0.005
            assertEquals(0.0, x.last(), 1e-12); assertEquals(0.0, y.last(), 1e-12)
        }
    }

    /** A volum màxim cap acord no retalla. Escriu quant treballa el limitador. */
    @Test fun limiterHolds() {
        for (code in listOf("M", "m", "7", "9/7", "b9/7")) for (t in Timbre.entries) {
            val v = DroneVoice(DroneDesign.sound(Chord(0, Chords.byCode(code)), true, 442.0, t), sr, 1.0)
            val (l, r) = render(listOf(v), 15.0)
            val raw = l.maxOf { abs(it) }
            Limiter(sr).process(l, r, l.size)
            assertTrue(l.maxOf { abs(it) } <= 0.98 + 1e-9 && r.maxOf { abs(it) } <= 0.98 + 1e-9)
            println("$code ${t.label}: pic abans del limitador ${"%.2f".format(raw)}")
        }
    }

    /** Una seqüència feta amb «Estret» a una versió anterior s'obre igual, i ara sona ample. */
    @Test fun oldNarrowFileOpens() {
        val a = Accompaniment(name = "x", steps = mutableListOf(Step(2, Chords.byCode("m"), 4)))
        val old = AccompanimentFile.encode(a).replace("\"ampli\"", "\"estret\"")
        assertTrue(old.contains("estret"))
        assertEquals(a, AccompanimentFile.decode(old))
        assertTrue(AccompanimentFile.encode(a).contains("\"amplitud\": \"ampli\""))
    }
}
