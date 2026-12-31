package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Els set arpegis de Carl Flesch, contrastats amb l'edició original («Das Skalensystem», Berlín, 1926, exercici 5). */
class FleschTest {
    private val arps = Arpeggios.FLESCH
    private fun up(root: Int, n: Int) = Arpeggios.sequence(Tonality.ROOTS[root], 2, listOf(arps[n - 1]), 1, true).let { it.take(it.size / 2 + 1) }
    private fun plain(root: Int) = (1..7).map { n -> up(root, n).dropLast(1).joinToString(" ") { it.name.dropLast(1) } }

    /** Copiat a mà de l'original, tonalitat per tonalitat: la pàgina major, i a do♯ i fa♯ la menor (no n'hi ha de major). */
    private val original = mapOf(
        0 to "do mi♭ sol, do mi sol, do mi la, do fa la, do fa la♭, do re♯ fa♯ la, do mi sol si♭",
        1 to "do♯ mi sol♯, do♯ mi♯ sol♯, do♯ mi♯ la♯, do♯ fa♯ la♯, do♯ fa♯ la, do♯ mi sol la♯, do♯ mi♯ sol♯ si",
        2 to "re fa la, re fa♯ la, re fa♯ si, re sol si, re sol si♭, re fa sol♯ si, re fa♯ la do",
        3 to "mi♭ sol♭ si♭, mi♭ sol si♭, mi♭ sol do, mi♭ la♭ do, mi♭ la♭ do♭, mi♭ fa♯ la do, mi♭ sol si♭ re♭",
        4 to "mi sol si, mi sol♯ si, mi sol♯ do♯, mi la do♯, mi la do, mi sol la♯ do♯, mi sol♯ si re",
        5 to "fa la♭ do, fa la do, fa la re, fa si♭ re, fa si♭ re♭, fa sol♯ si re, fa la do mi♭",
        6 to "fa♯ la do♯, fa♯ la♯ do♯, fa♯ la♯ re♯, fa♯ si re♯, fa♯ si re, fa♯ la si♯ re♯, fa♯ la♯ do♯ mi",
        7 to "sol si♭ re, sol si re, sol si mi, sol do mi, sol do mi♭, sol si♭ do♯ mi, sol si re fa",
        8 to "la♭ do♭ mi♭, la♭ do mi♭, la♭ do fa, la♭ re♭ fa, la♭ re♭ fa♭, la♭ si re fa, la♭ do mi♭ sol♭",
        9 to "la do mi, la do♯ mi, la do♯ fa♯, la re fa♯, la re fa, la do re♯ fa♯, la do♯ mi sol",
        10 to "si♭ re♭ fa, si♭ re fa, si♭ re sol, si♭ mi♭ sol, si♭ mi♭ sol♭, si♭ do♯ mi sol, si♭ re fa la♭",
        11 to "si re fa♯, si re♯ fa♯, si re♯ sol♯, si mi sol♯, si mi sol, si re mi♯ sol♯, si re♯ fa♯ la")

    @Test fun comALOriginal() = original.forEach { (pc, notes) -> assertEquals(notes.split(", "), plain(pc)) }

    @Test fun noms() {
        assertEquals(listOf("Do menor", "Do major", "La menor · 1a inversió", "Fa major · 2a inversió", "Fa menor · 2a inversió",
            "7a disminuïda · do re♯ fa♯ la", "Do 7a de dominant"), arps.map { it.name(Tonality.ROOTS[0]) })
        Tonality.ROOTS.forEach { r -> arps.forEach { assertTrue(it.name(r), !it.name(r).contains("?")) } }
    }

    /** Les 12 tonalitats: els mateixos intervals, el nom diu l'altura, i sempre es comença i s'acaba a la tònica, a 0. */
    @Test fun alcades() {
        val semis = listOf(listOf(0, 3, 7), listOf(0, 4, 7), listOf(0, 4, 9), listOf(0, 5, 9), listOf(0, 5, 8), listOf(0, 3, 6, 9), listOf(0, 4, 7, 10))
        val letters = "do re mi fa sol la si".split(" "); val pcs = listOf(0, 2, 4, 5, 7, 9, 11)
        Tonality.ROOTS.forEach { r -> (1..7).forEach { n ->
            val steps = up(r.pc, n)
            assertEquals(semis[n - 1] + 12, steps.map { it.midi - 36 - r.pc })
            assertEquals(0.0, steps.first().cents, 0.0); assertEquals(0.0, steps.last().cents, 0.0)
            steps.forEach { st ->
                val m = Regex("(do|re|mi|fa|sol|la|si)([♯♭𝄪𝄫]*)(\\d)").matchEntire(st.name)!!
                val acc = mapOf("" to 0, "♯" to 1, "𝄪" to 2, "♭" to -1, "𝄫" to -2).getValue(m.groupValues[2])
                assertEquals(st.name, st.midi, (m.groupValues[3].toInt() + 1) * 12 + pcs[letters.indexOf(m.groupValues[1])] + acc)
            }
        } }
    }

    /** NATURAL: només desviacions del PDF. */
    @Test fun desviacions() {
        val want = listOf(listOf(0, 16, 2), listOf(0, -14, 2), listOf(0, -14, -16), listOf(0, -2, -16), listOf(0, -2, 14), listOf(0, 16, -17, 19), listOf(0, -14, 2, -31))
        assertEquals(want, (1..7).map { n -> up(0, n).dropLast(1).map { it.cents.toInt() } })
        assertTrue(Arpeggios.sequence(Tonality.ROOTS[0], 2, arps, 2, false).all { it.cents == 0.0 })
    }

    @Test fun elsSetSeguits() {
        val s = Arpeggios.sequence(Tonality.ROOTS[0], 2, arps, 1, true)
        assertEquals("do2 mi♭2 sol2 do3 sol2 mi♭2 do2 mi2 sol2 do3 sol2 mi2 do2 mi2 la2 do3 la2 mi2 do2 fa2 la2 do3 la2 fa2 do2 fa2 la♭2 do3 la♭2 fa2 " +
            "do2 re♯2 fa♯2 la2 do3 la2 fa♯2 re♯2 do2 mi2 sol2 si♭2 do3 si♭2 sol2 mi2 do2", s.joinToString(" ") { it.name })
        assertEquals("Els set de Flesch", Arpeggios.detail(arps.shuffled()))
    }

    /** Una sola llista d'11, amb els 5 que comparteixen els dos sistemes una sola vegada, i la lletra de cadascun. */
    @Test fun unaSolaLlista() {
        val all = Arpeggios.ALL
        assertEquals((1..11).toList(), all.map { it.number })
        assertEquals("G + F, G, G, G + F, G, G + F, G + F, G, G + F, F, F", all.joinToString { it.systems })
        assertEquals((1..9).toList(), Arpeggios.GALAMIAN.map { it.number }); assertEquals(listOf(1, 9, 4, 6, 7, 10, 11), arps.map { it.number })
        // Cap exercici repetit: ni les notes ni les desviacions no coincideixen entre dos de la llista
        assertEquals(11, all.map { a -> a.tones.map { it.semis } }.toSet().size)
        assertEquals(11, all.map { it.kind }.toSet().size)
    }

    /** Els 7 de Flesch, triats en qualsevol ordre, sonen en l'ordre de Flesch; la resta de combinacions, en el de la llista. */
    @Test fun ordre() {
        assertEquals(arps, Arpeggios.ordered(arps.shuffled()))
        assertEquals((1..9).toList(), Arpeggios.ordered(Arpeggios.GALAMIAN.shuffled()).map { it.number })
        assertEquals((1..11).toList(), Arpeggios.ordered(Arpeggios.ALL.shuffled()).map { it.number })
        assertEquals(listOf(1, 4, 9, 10), Arpeggios.ordered(listOf(arps[1], arps[5], arps[0], arps[2])).map { it.number })
    }
}
