package cat.cellodrone.proves

import kotlin.test.Test
import kotlin.test.assertEquals

class TitleTest {
    @Test
    fun symbolOnTitle() {
        fun title(root: Int, code: String) = Chord(root, Chords.byCode(code)).title()
        assertEquals("Sol M", title(7, "M"))
        assertEquals("Mi♭ m7(b5)", title(3, "m7(b5)"))
        assertEquals("Do 5", title(0, "buit"))
        assertEquals("La", title(9, "nota"))
    }
}
