package cat.cellodrone.proves

import kotlin.math.abs
import kotlin.math.log2
import kotlin.math.round
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TimbreTest {
    /** Cap tipus de so no afegeix cap nota: tot parcial és una nota de l'acord o una octava seva, i tots sonen igual de forts. */
    @Test
    fun onlyChordNotes() {
        for (type in Chords.TYPES) for (root in 0..11) for (natural in listOf(false, true)) {
            val chord = Chord(root, type)
            val notes = DroneDesign.chordNotes(chord, natural, 442.0).map { it.first }
            val level = Loudness.weighted(DroneDesign.sound(chord, natural, 442.0, Timbre.PURE).partials)
            for (t in Timbre.entries) {
                val s = DroneDesign.sound(chord, natural, 442.0, t)
                for (p in s.partials) assertTrue(notes.any { n -> val o = log2(p.freq / n); abs(o - round(o)) < 1e-9 }, "${chord.label} ${t.code} ${p.freq}")
                assertEquals(1.0, Loudness.weighted(s.partials) / level, 1e-9)
            }
        }
    }
}
