package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScalesTest {
    private fun root(pc: Int) = Tonality.ROOTS[pc]

    @Test fun seqüencies() {
        val sol = Scales.sequence(root(7), 2, Scales.TYPES[0], 1)
        assertEquals(listOf("sol2", "la2", "si2", "do3", "re3", "mi3", "fa♯3", "sol3", "fa♯3", "mi3", "re3", "do3", "si2", "la2", "sol2"), sol.map { it.name })
        assertEquals(43, sol[0].midi)
        val melo = Scales.sequence(root(9), 2, Scales.TYPES[3], 1).map { it.name }
        assertEquals(listOf("la2", "si2", "do3", "re3", "mi3", "fa♯3", "sol♯3", "la3", "sol3", "fa3", "mi3", "re3", "do3", "si2", "la2"), melo)
        assertEquals(29, Scales.sequence(root(0), 2, Scales.TYPES[0], 2).size)
        // si♯ de do♯ harmònica: és un do, però porta l'octava de la lletra si
        assertTrue(Scales.sequence(root(1), 2, Scales.TYPES[2], 1).any { it.name == "si♯2" })
    }

    /** Toca l'escala lectura a lectura (20 ms), amb una desviació per nota. */
    private fun play(t: Scales.Tracker, dev: (Int) -> Double, perNote: Int = 50) {
        t.steps.forEachIndexed { i, s -> repeat(perNote) { t.feed(s.midi + dev(i) / 100, 20) } }
    }

    /** Les franges de Jordi: 0-49, 50-69, 70-79, 80-89 i 90-100; i les marques, a partir del 50 %. */
    @Test fun estrelles() {
        fun r(p: Int) = Scales.Result("t", Scales.LEVELS[0], p, 0)
        assertEquals((0..100).map { p -> if (p <= 49) 1 else if (p <= 69) 2 else if (p <= 79) 3 else if (p <= 89) 4 else 5 }, (0..100).map { r(it).stars })
        assertEquals((50..100).toList(), (0..100).filter { r(it).counts })
    }

    @Test fun percentatgeIConsells() {
        val steps = Scales.sequence(root(7), 2, Scales.TYPES[0], 1)
        val easy = Scales.Tracker(steps, 10.0)
        play(easy, { 4.0 })
        assertTrue(easy.finished)
        assertEquals(100, easy.percentNow)
        val hard = Scales.Tracker(steps, 3.0)
        play(hard, { i -> if (steps[i].name == "fa♯3") 12.0 else 0.0 })
        val r = hard.result("t", Scales.LEVELS[2], 0, "k")
        assertEquals(87, r.percent)            // 2 de 15 notes fora (fa♯3 pujant i baixant), menys les 3 lectures de canvi
        assertEquals(4, r.stars)
        assertTrue(r.tips.toString(), r.tips.any { it.startsWith("Vigila el fa♯3: tendeix a quedar-se alt (+12") })
        // pujant afinat i baixant baix
        val down = Scales.Tracker(steps, 5.0)
        play(down, { i -> if (steps[i].up) 0.0 else -6.0 })
        assertTrue(down.result("t", Scales.LEVELS[1], 0, "k").tips.toString(), down.result("t", Scales.LEVELS[1], 0, "k").tips.any { it.startsWith("Baixant vas 6 cents més baix") })
    }

    @Test fun colorsSegonsLaDesviacio() {
        val c = { d: Double -> PitchColors.color(d, 7.0) }
        assertEquals(PitchColors.GREEN, c(7.0)); assertEquals(PitchColors.GREEN, c(-7.0))
        assertEquals(PitchColors.ORANGE, c(30.0)); assertEquals(PitchColors.NAVY, c(-30.0))
        assertEquals(PitchColors.RED, c(30.5)); assertEquals(PitchColors.RED, c(-30.5))
        assertEquals(PitchColors.YELLOW, PitchColors.color(7.0001, 7.0)); assertEquals(PitchColors.LIGHT_BLUE, PitchColors.color(-7.0001, 7.0))
    }

    @Test fun recordAbsolutPerEscalaOctavesIDificultat() {
        fun r(title: String, level: Int, p: Int, key: String = "k") = Scales.Result(title, Scales.LEVELS[level], p, 0, key = key)
        val list = listOf(r("Sol major · 1 octava", 1, 80, "a|N"), r("Re major · 2 octaves", 1, 95))
        assertTrue(Scales.isAbsolute(list, r("Sol major · 1 octava", 1, 81)))
        assertTrue(!Scales.isAbsolute(list, r("Sol major · 1 octava", 1, 80, "b")))    // igualar-lo no és rècord
        assertTrue(Scales.isAbsolute(list, r("Sol major · 2 octaves", 1, 40)))
        assertTrue(Scales.isAbsolute(list, r("Sol major · 1 octava", 2, 40)))
        assertTrue(Scales.isAbsolute(list, r("Sol menor natural · 1 octava", 1, 40)))
    }

    @Test fun colorQuePredominaACadaNota() {
        val steps = Scales.sequence(root(7), 2, Scales.TYPES[0], 1, natural = true)
        val t = Scales.Tracker(steps, 7.0)
        // 60 % del temps alta (+15) i la resta afinada: surt alta amb la desviació de la part alta, no la mitjana
        steps.forEachIndexed { i, s -> repeat(50) { k ->
            val d = when (i) { 1 -> if (k < 30) 15.0 else 0.0; 2 -> -20.0; 3 -> 33.0; 4 -> if (k < 30) 0.0 else -12.0; else -> 0.0 }
            t.feed(s.midi + (s.cents + d) / 100, 20) } }
        assertEquals(0.0, t.stepTone(0)!!, 1e-6)
        assertEquals(15.0, t.stepTone(1)!!, 1e-6)
        assertEquals(-20.0, t.stepTone(2)!!, 1e-6)
        assertEquals(PitchColors.Zone.RED, PitchColors.zone(t.stepTone(3)!!, 7.0))
        assertEquals(PitchColors.Zone.GREEN, PitchColors.zone(t.stepTone(4)!!, 7.0))
    }

    @Test fun afinacioNatural() {
        val sol = Scales.sequence(root(7), 2, Scales.TYPES[0], 1, natural = true)
        assertEquals(listOf(0.0, 3.9, -13.7, -2.0, 2.0, -15.6, -11.7, 0.0), sol.take(8).map { it.cents })
        val melo = Scales.sequence(root(9), 2, Scales.TYPES[3], 1, natural = true)
        assertEquals(-15.6, melo[5].cents, 0.0)          // fa♯ pujant
        assertEquals(13.7, melo[9].cents, 0.0)           // fa baixant (menor natural)
        assertEquals(17.6, melo[8].cents, 0.0)           // sol baixant, 9:5
        // tocar exactament les desviacions naturals és 100 % en verd fins i tot a ±1
        val t = Scales.Tracker(sol, 1.0)
        play(t, { i -> sol[i].cents })
        assertEquals(100, t.percentNow)
        // i en temperada, la tercera natural (−13,7) queda fora
        assertTrue(Scales.sequence(root(7), 2, Scales.TYPES[0], 1).all { it.cents == 0.0 })
    }

    @Test fun allargarNotesNoFaTrampa() {
        val steps = Scales.sequence(root(7), 2, Scales.TYPES[0], 1)
        val t = Scales.Tracker(steps, 5.0)
        // Tota l'escala desafinada (+8) i les 2 darreres notes, llarguíssimes i afinades.
        steps.forEachIndexed { i, s ->
            val long = i >= steps.size - 2
            repeat(if (long) 400 else 15) { t.feed(s.midi + (if (long) 0.0 else 8.0) / 100, 20) }
        }
        t.flush()
        val r = t.result("t", Scales.LEVELS[1], 0, "k")
        assertTrue("${r.percent}", r.percent <= 15)       // abans (per temps) hauria donat més del 80 %
        assertTrue("${r.regularity}", r.regularity < 90)
        assertTrue(r.tips.toString(), r.tips.any { it.startsWith("Han durat molt més") })
    }

    @Test fun notesQueNoSonNoCompten() {
        val steps = Scales.sequence(root(0), 2, Scales.TYPES[0], 1)
        val t = Scales.Tracker(steps, 5.0)
        repeat(20) { t.feed(50.0, 20) }          // re3 abans de començar: res
        assertEquals(false, t.started)
        repeat(20) { t.feed(steps[0].midi.toDouble(), 20) }
        repeat(20) { t.feed(steps[0].midi + 7.0, 20) }   // una nota fora: no compta ni fa avançar
        assertEquals(0, t.index)
        assertEquals(360L, t.ms[0])                       // les 2 darreres lectures esperen (Tracker.HOLD)
    }
}

class PraiseTest {
    @org.junit.Test fun franges() {
        val r = kotlin.random.Random(1)
        check(Praise.pick(97, null, r) in Praise.EXTRAORDINARI && Praise.pick(95, null, r) in Praise.EXTRAORDINARI)
        check(Praise.pick(94, null, r) in Praise.MOLT_BE && Praise.pick(80, null, r) in Praise.MOLT_BE)
        check(Praise.pick(79, null, r) in Praise.EN_PROCES && Praise.pick(50, null, r) in Praise.EN_PROCES)
        check(Praise.pick(49, null, r) in Praise.CONSOLIDAR && Praise.pick(0, null, r) in Praise.CONSOLIDAR)
        var last: String? = null
        repeat(500) { val m = Praise.pick(30, last, r); check(m != last); last = m }
        check(Praise.CONSOLIDAR.all { "lent" in it || "velocitat" in it || "calma" in it || "poc a poc" in it || "pas a pas" in it || "temps" in it || "córrer" in it })
    }
}

class ScaleRankingTest {
    @org.junit.Test fun noEsPerdenLesMillors() {
        val best = Scales.Result("A", Scales.LEVELS[0], 99, 1, key = "x")
        val list = listOf(best) + List(150) { Scales.Result("B", Scales.LEVELS[0], 40, 2L + it, key = "y") }
        val kept = Scales.kept(list)
        check(best in kept && kept.size <= 106) { "${kept.size}" }
        check(ScaleRankingView.top(kept, Scales.LEVELS[0]).first() === best)
    }
}
