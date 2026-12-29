package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecordsTest {
    private fun r(ms: Long, at: Long = ms) = Record(ms, "sol4", "+2", at)

    @Test fun ranquing() {
        var list = emptyList<Record>()
        assertEquals(-1, Records.insert(list, r(900)).second)              // menys d'1 s no compta
        Records.insert(list, r(3000)).let { (l, p) -> list = l; assertEquals(0, p) }
        Records.insert(list, r(2000)).let { (l, p) -> list = l; assertEquals(1, p) }
        Records.insert(list, r(5000)).let { (l, p) -> list = l; assertEquals(0, p) }
        assertEquals(listOf(5000L, 3000L, 2000L), list.map { it.millis })
        repeat(12) { i -> list = Records.insert(list, r(10_000L + i)).first }
        assertEquals(Records.KEEP, list.size)
        assertEquals(-1, Records.insert(list, r(1500)).second)             // no entra entre els 10 millors
    }

    @Test fun textPerCompartir() {
        val t = Record(12_345, "sol4", "+2", 0).shareText()
        assertTrue(t, t.startsWith("He mantingut el sol4 afinat (+2 cents) durant 12,3 s seguits"))
    }
}
