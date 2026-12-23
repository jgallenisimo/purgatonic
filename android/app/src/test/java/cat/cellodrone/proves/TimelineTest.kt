package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineTest {
    private val m = Chords.byCode("m")
    private val steps = listOf(Step(2, m, 4), Step(7, m, 2), Step(9, null, 2))   // 8 temps

    @Test fun countInThenSteps() {
        val tl = Timeline(steps, Meter.M4_4, countInBars = 1, loop = false)
        assertEquals(4, tl.countInBeats)
        for (b in 0L..3L) { assertEquals(-1, tl.stepAt(b)); assertTrue(tl.inCountIn(b)) }
        assertEquals(listOf(0, 0, 0, 0, 1, 1, 2, 2), (4L..11L).map { tl.stepAt(it) })
        assertFalse(tl.finished(11)); assertTrue(tl.finished(12))
        assertEquals(-1L to 0, tl.barAndBeat(0)); assertEquals(-1L to 3, tl.barAndBeat(3))
        assertEquals(1L to 0, tl.barAndBeat(4)); assertEquals(2L to 1, tl.barAndBeat(9))
    }

    @Test fun loopsWithoutCountIn() {
        val tl = Timeline(steps, Meter.M4_4, countInBars = 1, loop = true)
        assertEquals(0, tl.stepAt(12)); assertEquals(1, tl.stepAt(16)); assertFalse(tl.finished(1000))
        assertEquals(1L to 0, tl.barAndBeat(12))
        assertTrue(tl.isStepStart(12)); assertTrue(tl.isStepStart(8)); assertFalse(tl.isStepStart(5))
    }

    @Test fun singleChordLoopReattacks() {
        val tl = Timeline(listOf(Step(0, m, 3)), Meter.M3_4, countInBars = 0, loop = true)
        assertTrue(tl.isStepStart(0)); assertTrue(tl.isStepStart(3)); assertFalse(tl.isStepStart(4))
    }

    @Test fun accents() {
        val tl = Timeline(emptyList(), Meter.M6_8, countInBars = 2, loop = true)
        assertTrue(tl.metronomeOnly); assertEquals(0, tl.countInBeats)
        assertEquals(listOf(2, 0, 0, 1, 0, 0, 2), (0L..6L).map { tl.accent(it) })
        assertEquals(2L to 0, tl.barAndBeat(6))
    }

    @Test fun jsonRoundTrip() {
        val a = Accompaniment(name = "prova", meter = Meter.M3_4, tempo = 66, natural = true, a4 = 442.0,
            width = Width.NARROW, steps = steps.toMutableList())
        assertEquals(a, Accompaniment.fromJson(org.json.JSONObject(a.toJson().toString())))
    }

    @Test fun shareFile() {
        val a = Accompaniment(name = "Bach: preludi/1", steps = steps.toMutableList())
        assertEquals(a, AccompanimentFile.decode(AccompanimentFile.encode(a)))
        assertEquals(null, AccompanimentFile.decode("{\"hola\": 1}"))
        assertEquals(null, AccompanimentFile.decode("no és json"))
        assertEquals("Bach_preludi1.json", AccompanimentFile.fileName(a))
        assertEquals("Prova (3)", AccompanimentFile.uniqueName("Prova", listOf("Prova", "Prova (2)")))
        assertEquals("Nou", AccompanimentFile.uniqueName("Nou", listOf("Prova")))
    }
}
