package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ImportsTest {
    private fun acc(fields: String) = AccompanimentFile.decode("""{"format":"cellodrone-acompanyament","nom":"A",$fields}""")!!

    @Test fun tooBigFilesAreNotRead() {
        assertNull(Limits.read(ByteArray(Limits.BYTES + 1) { 32 }.inputStream()))
        assertEquals(Limits.BYTES, Limits.read(ByteArray(Limits.BYTES) { 32 }.inputStream())!!.length)
        assertEquals("ñ♯", Limits.read("\uFEFFñ♯".byteInputStream())!!)
    }

    /** La seqüència més llarga permesa, exportada per l'app, cap de sobres dins del límit de mida. */
    @Test fun longestSequenceFits() {
        val a = Accompaniment(name = "x".repeat(Limits.NAME), steps = MutableList(Limits.CHORDS) { Step(10, Chords.byCode("m7(b5)"), 999) })
        val text = AccompanimentFile.encode(a)
        assertTrue(text.toByteArray().size < Limits.BYTES / 4)
        assertEquals(a, AccompanimentFile.decode(text))
    }

    @Test fun impossibleValuesAreCorrected() {
        val a = acc(""""entrada":2000000000,"a4":"NaN","tempo":-5,"acords":[{"nota":99,"tipus":"M","temps":2147483647},{"nota":-3,"tipus":"M","temps":0}]""")
        assertEquals(listOf(11, 0), a.steps.map { it.root })
        assertEquals(listOf(Limits.BEATS, 1), a.steps.map { it.beats })
        assertEquals("si major", a.steps[0].label)
        assertEquals(2, a.countInBars); assertEquals(440.0, a.a4, 0.0); assertEquals(20, a.tempo)
        assertTrue(Timeline(a.steps, a.meter, a.countInBars, true).totalBeats > 0)
        assertEquals(441.0, acc(""""a4":441,"acords":[]""").a4, 0.0)
    }

    @Test fun namesAreOneShortLine() {
        assertEquals("Bach, preludi 1", Limits.cleanName("  Bach,\npreludi\u202E 1 "))
        assertEquals(Limits.NAME, Limits.cleanName("x".repeat(5000)).length)
        assertEquals("", Limits.cleanName("\n\u200B"))
    }

    @Test fun damagedFileRecoversFromTheBackup() {
        val dir = kotlin.io.path.createTempDirectory("prova").toFile()
        val f = File(dir, "sessions.json")
        val one = listOf(Session("Una")); val two = one + Session("Dues")
        SessionStore(f).save(one); SessionStore(f).save(two)
        assertEquals(two, SessionStore(f).load())
        f.writeText("[{\"nom\":")
        assertEquals(one, SessionStore(f).load())                  // la versió anterior
        SessionStore(f).save(two)
        assertEquals(two, SessionStore(f).load())
        assertEquals("[{\"nom\":", File(dir, "sessions.json.malmes").readText())
        dir.deleteRecursively()
    }
}
