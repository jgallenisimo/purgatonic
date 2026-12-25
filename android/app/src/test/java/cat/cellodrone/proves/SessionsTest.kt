package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class SessionsTest {
    @Test fun roundTrip() {
        val f = File.createTempFile("sessions", ".json")
        val s = Session("Minuet en sol major", mutableListOf(
            Chord(7, Chords.byCode("M")), Chord(2, Chords.byCode("7")), Chord(4, Chords.byCode("m")), Chord(7, Chords.byCode("buit"))))
        SessionStore(f).save(listOf(s, Session("Buida")))
        val back = SessionStore(f).load()
        assertEquals(listOf(s, Session("Buida")), back)
        f.delete()
    }

    @Test fun missingFileIsEmpty() {
        assertEquals(0, SessionStore(File("/no/existeix.json")).load().size)
    }
}

class SymbolTest {
    @org.junit.Test fun symbols() {
        fun s(r: Int, c: String) = Chord(r, Chords.byCode(c)).symbol()
        org.junit.Assert.assertEquals("Sol M", s(7, "M"))
        org.junit.Assert.assertEquals("Re m", s(2, "m"))
        org.junit.Assert.assertEquals("Sol 5", s(7, "buit"))
        org.junit.Assert.assertEquals("Mi", s(4, "nota"))
        org.junit.Assert.assertEquals("Si♭ m7(b5)", s(10, "m7(b5)"))
    }
}

class LoudnessTest {
    @org.junit.Test fun curve() {
        org.junit.Assert.assertEquals(1.0, Loudness.gain(1.0), 1e-12)
        org.junit.Assert.assertEquals(0.0, Loudness.gain(0.0), 0.0)
        org.junit.Assert.assertEquals(0.1, Loudness.gain(0.5), 1e-12)          // meitat del lliscador = −20 dB
        org.junit.Assert.assertEquals(0.37, Loudness.position(Loudness.gain(0.37)), 1e-12)
        // El volum desat abans (0,6 lineal amb nivell 0,18) sona igual amb el nivell nou
        val p = Loudness.migrate(0.6)
        org.junit.Assert.assertEquals(0.6 * 0.18, Loudness.gain(p) * Loudness.LEVEL_RMS, 1e-9)
    }

    @org.junit.Test fun limiterNeverExceedsCeilingAndLeavesQuietSoundAlone() {
        val sr = 48000
        val lim = Limiter(sr)
        val n = sr
        val x = DoubleArray(n) { 1.6 * kotlin.math.sin(2 * Math.PI * 220 * it / sr) * (if (it > n / 2) 0.3 else 1.0) }
        val y = x.copyOf()
        val z = DoubleArray(n)                                            // l'altre costat, en silenci
        for ((from, to) in listOf(0 to n / 3, n / 3 to n)) {              // per blocs de mida qualsevol
            val l = y.copyOfRange(from, to); val r = z.copyOfRange(from, to)
            lim.process(l, r, to - from)
            l.copyInto(y, from); r.copyInto(z, from)
        }
        org.junit.Assert.assertTrue(z.all { it == 0.0 })
        org.junit.Assert.assertTrue(y.maxOf { kotlin.math.abs(it) } <= Limiter.CEILING + 1e-12)
        // Un so fluix passa intacte (amb 5 ms de retard)
        val quiet = DoubleArray(4800) { 0.5 * kotlin.math.sin(it * 0.05) }
        val q = quiet.copyOf(); Limiter(sr).process(q, q.copyOf(), q.size)
        for (i in 240 until q.size) org.junit.Assert.assertEquals(quiet[i - 240], q[i], 1e-12)
    }
}

class SessionFileTest {
    @org.junit.Test fun shareRoundTripAndFormatsDoNotMix() {
        val s = Session("Minuet", mutableListOf(Chord(7, Chords.byCode("M")), Chord(7, Chords.byCode("buit"))))
        val text = SessionFile.encode(s)
        org.junit.Assert.assertEquals(s, SessionFile.decode(text))
        org.junit.Assert.assertNull(AccompanimentFile.decode(text))           // no s'obre com a Programat
        org.junit.Assert.assertNull(SessionFile.decode(AccompanimentFile.encode(Accompaniment(name = "x"))))
        org.junit.Assert.assertEquals("Minuet.json", SessionFile.fileName(s))
    }
}
