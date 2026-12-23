package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Comprova que la llista de parcials coincideix amb el prototip Python. */
class DroneSynthTest {
    @Test
    fun partialsMatchPythonPrototype() {
        val ref = File(System.getProperty("cellodrone.reference") ?: return)
        val lines = ref.readLines().filter { it.isNotBlank() }
        var checked = 0
        for (line in lines) {
            // format: fonamental;tipus;natural(0/1);a4;amplitud;freq:amp,freq:amp,...
            val f = line.split(";")
            val (root, kind, natural, a4, width) = f
            val list = f[5]
            val expected = list.split(",").map { it.split(":").let { (f, a) -> f.toDouble() to a.toDouble() } }
            val got = DroneDesign.chordPartials(Chord(root.toInt(), Chords.byCode(kind)), natural == "1", a4.toDouble(),
                Width.entries.first { it.code == width })
            assertEquals(line.take(40), expected.size, got.size)
            expected.zip(got).forEach { (e, g) ->
                assertEquals(e.first, g.freq, 1e-9)
                assertEquals(e.second, g.amp, 1e-12)
            }
            checked++
        }
        println("Configuracions comprovades: $checked")
    }
}
