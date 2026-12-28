package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Test

class TonalityTest {
    private fun row(rootPc: Int, symbolEnd: String): String {
        val root = Tonality.ROOTS.first { it.pc == rootPc }
        val ch = Tonality.chords(root).first { it.symbol.endsWith(" $symbolEnd") }
        return ch.notes.joinToString(" ") { "${it.name} ${Math.round(it.cents)}" }
    }

    @Test fun vintTipusDelPdf() = assertEquals(20, Tonality.chords(Tonality.ROOTS[0]).size)

    @Test fun sobreDoComLaTaula() {
        assertEquals("do 0 mi -14 sol 2", row(0, "M"))
        assertEquals("do 0 mi♭ 16 sol 2", row(0, "m"))
        assertEquals("do 0 mi -14 sol♯ -4", row(0, "aug"))
        assertEquals("do 0 mi♭ 16 sol♭ -17 la♭ 14", row(0, "dis(b6)"))
        assertEquals("do 0 mi -14 sol 2 si♭ -31 re 4", row(0, "9/7"))
    }

    @Test fun altresFonamentals() {
        assertEquals("re 0 fa♯ -14 la 2", row(2, "M"))
        assertEquals("si 0 re♯ -14 fa♯ 2 la -31", row(11, "7"))
        assertEquals("mi♭ 0 sol♭ 16 si♭ 2", row(3, "m"))
        assertEquals("fa♯ 0 la 16 do -17 re♯ 19", row(6, "dis7"))
    }
}
