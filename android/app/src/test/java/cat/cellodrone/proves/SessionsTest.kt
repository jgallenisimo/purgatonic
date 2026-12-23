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
