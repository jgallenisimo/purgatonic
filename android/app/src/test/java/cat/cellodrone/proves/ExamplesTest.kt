package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamplesTest {
    @Test fun compassosSencers() {
        Examples.ALL.forEach { e ->
            val total = e.steps.sumOf { it.beats }
            assertEquals(e.name, 0, total % e.meter.beats)
            assertTrue(e.name, e.steps.size <= Limits.CHORDS && e.name.length <= Limits.NAME)
        }
        assertEquals(listOf(4, 8), Examples.ALL.map { e -> e.steps.sumOf { it.beats } / e.meter.beats })
    }

    @Test fun primeraVegada() {
        val mine = Session("La meva", mutableListOf(Chord(2, Chords.byCode("m"))))
        val s = mutableListOf(mine); val a = mutableListOf<Accompaniment>()
        Examples.upgrade(0, s, a, true, 442.0)
        assertEquals(listOf("La meva", "Bach · Preludi de la Suite 1", "Saint-Saëns · El cigne"), s.map { it.name })
        assertEquals(listOf("Bach · Preludi de la Suite 1", "Saint-Saëns · El cigne"), a.map { it.name })
    }

    @Test fun desDeLa37() {
        val (s, a) = Examples.asIn37()
        val mine = Accompaniment(name = "Haydn · Concert per a violoncel núm. 1 en Do (c. 1-4)", tempo = 100,
            steps = mutableListOf(Step(0, Chords.byCode("M"), 4)))
        a.add(mine)                                  // un Haydn canviat per l'usuari no s'esborra
        Examples.upgrade(1, s, a, true, 442.0)
        assertEquals(listOf("Bach · Preludi de la Suite 1", "Saint-Saëns · El cigne"), s.map { it.name })
        assertEquals(listOf("Bach · Preludi de la Suite 1", "Saint-Saëns · El cigne", mine.name), a.map { it.name })
        // El cigne queda amb els 7 primers acords
        assertEquals(7, s[1].chords.size)
        assertEquals(Examples.ALL[1].steps, a[1].steps)
    }
}
