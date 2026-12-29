package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    private var t = 0L
    private fun r(ms: Long, note: String = "sol4") = Record(ms, note, "0", ++t)

    @Test fun ranquingAbsolutIPerNota() {
        var list = emptyList<Record>()
        assertEquals(-1, Records.insert(list, r(900)).absolute)                 // menys d'1 s no compta
        Records.insert(list, r(3000)).let { list = it.list; assertEquals(0, it.absolute); assertEquals(0, it.inNote) }
        Records.insert(list, r(2000)).let { list = it.list; assertEquals(1, it.absolute); assertEquals(1, it.inNote) }
        // 6 marques llargues d'una altra nota: omplen el top 5 absolut...
        repeat(6) { i -> list = Records.insert(list, r(10_000L + i, "re3")).list }
        assertEquals(List(5) { "re3" }, Records.top(list).map { it.note })
        // ...però els 2 temps de sol4 es guarden igual, perquè són dels 3 millors de la seva nota.
        assertEquals(listOf(3000L, 2000L), Records.byNote(list).first { it.first == "sol4" }.second.map { it.millis })
        // re3 només en guarda 5 (els del top) i com a molt 3 a la llista per nota
        assertEquals(3, Records.byNote(list).first { it.first == "re3" }.second.size)
        val small = Records.insert(list, r(1500, "re3"))
        assertEquals(-1, small.absolute); assertEquals(-1, small.inNote)
        val third = Records.insert(list, r(1500))
        assertEquals(-1, third.absolute); assertEquals(2, third.inNote)
    }

    @Test fun ordreDeNotes() {
        assertTrue(Records.noteOrder("do2") < Records.noteOrder("si2"))
        assertTrue(Records.noteOrder("si2") < Records.noteOrder("do3"))
    }

    @Test fun textPerCompartir() {
        val t = Record(12_345, "sol4", "0", 0).shareText("el meu rècord")
        assertTrue(t, t.contains("He mantingut el sol4 afinat durant 12,3 s seguits amb l'afinador de Purgatònic (el meu rècord)"))
        assertTrue(t, t.contains("https://jgallenisimo.github.io/purgatonic/instala/"))
        assertTrue(Record(2000, "mi4", "−14", 0).shareText().contains("afinat a −14 cents"))
    }
}
