package cat.cellodrone.proves

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArpeggiosTest {
    private fun up(root: Int, n: Int) = Arpeggios.sequence(Tonality.ROOTS[root], 2, listOf(Arpeggios.ALL[n - 1]), 1, true).take(4)
    private fun names(root: Int) = (1..9).map { n -> up(root, n).joinToString(" ") { it.name } }

    /** La llista de Jordi, en Do. */
    @Test fun enDo() {
        assertEquals(listOf("do2 mi♭2 sol2 do3", "do2 mi♭2 la♭2 do3", "do2 mi2 la♭2 do3", "do2 mi2 la2 do3", "do2 mi2 si♭2 do3",
            "do2 fa2 la2 do3", "do2 fa2 la♭2 do3", "do2 fa2 sol2 do3", "do2 mi2 sol2 do3"), names(0))
        assertEquals(listOf("Do menor", "La♭ major · 1a inversió", "La♭ augmentat · 1a inversió", "La menor · 1a inversió", "Do 7a de dominant, sense 5a",
            "Fa major · 2a inversió", "Fa menor · 2a inversió", "Do suspès amb 4a (4-3)", "Do major"), Arpeggios.GALAMIAN.map { it.name(Tonality.ROOTS[0]) })
    }

    @Test fun altresTonalitats() {
        assertEquals(listOf("sol2 si♭2 re3 sol3", "sol2 si♭2 mi♭3 sol3", "sol2 si2 mi♭3 sol3", "sol2 si2 mi3 sol3", "sol2 si2 fa3 sol3",
            "sol2 do3 mi3 sol3", "sol2 do3 mi♭3 sol3", "sol2 do3 re3 sol3", "sol2 si2 re3 sol3"), names(7))
        assertEquals(listOf("la♭2 do♭3 mi♭3 la♭3", "la♭2 do♭3 fa♭3 la♭3", "la♭2 do3 fa♭3 la♭3", "la♭2 do3 fa3 la♭3", "la♭2 do3 sol♭3 la♭3",
            "la♭2 re♭3 fa3 la♭3", "la♭2 re♭3 fa♭3 la♭3", "la♭2 re♭3 mi♭3 la♭3", "la♭2 do3 mi♭3 la♭3"), names(8))
        assertEquals(listOf("fa♯2 la2 do♯3 fa♯3", "fa♯2 la2 re3 fa♯3", "fa♯2 la♯2 re3 fa♯3", "fa♯2 la♯2 re♯3 fa♯3", "fa♯2 la♯2 mi3 fa♯3",
            "fa♯2 si2 re♯3 fa♯3", "fa♯2 si2 re3 fa♯3", "fa♯2 si2 do♯3 fa♯3", "fa♯2 la♯2 do♯3 fa♯3"), names(6))
    }

    /** A les 12 tonalitats: mateixos intervals que en Do, tònica comuna a 0, lletres d'acord (terceres) i el nom que diu l'altura. */
    @Test fun totesLesTonalitats() {
        val semis = listOf(listOf(0, 3, 7), listOf(0, 3, 8), listOf(0, 4, 8), listOf(0, 4, 9), listOf(0, 4, 10), listOf(0, 5, 9), listOf(0, 5, 8), listOf(0, 5, 7), listOf(0, 4, 7))
        val letters = "do re mi fa sol la si".split(" "); val pcs = listOf(0, 2, 4, 5, 7, 9, 11)
        val degree = mapOf(0 to 0, 3 to 2, 4 to 2, 5 to 3, 7 to 4, 8 to 5, 9 to 5, 10 to 6)
        Tonality.ROOTS.forEach { r -> (1..9).forEach { n ->
            val steps = up(r.pc, n)
            assertEquals(semis[n - 1] + 12, steps.map { it.midi - 36 - r.pc })
            assertEquals(0.0, steps.first().cents, 0.0); assertEquals(0.0, steps.last().cents, 0.0)
            steps.forEach { st ->
                val m = Regex("(do|re|mi|fa|sol|la|si)([♯♭𝄪𝄫]*)(\\d)").matchEntire(st.name)!!
                val letter = letters.indexOf(m.groupValues[1])
                val acc = mapOf("" to 0, "♯" to 1, "𝄪" to 2, "♭" to -1, "𝄫" to -2).getValue(m.groupValues[2])
                assertEquals(st.name, st.midi, (m.groupValues[3].toInt() + 1) * 12 + pcs[letter] + acc)
                assertEquals("${r.name} $n ${st.name}", (r.letter + degree.getValue((st.midi - r.pc) % 12)) % 7, letter)
            }
            assertTrue(Arpeggios.ALL[n - 1].name(r), !Arpeggios.ALL[n - 1].name(r).contains("?"))
        } }
    }

    /** NATURAL: les desviacions del PDF, amb la nota comuna a 0. TEMPERADA: tot 0. */
    @Test fun desviacions() {
        fun c(n: Int) = up(0, n).take(3).map { it.cents }
        assertEquals(listOf(0.0, 16.0, 2.0), c(1)); assertEquals(listOf(0.0, 16.0, 14.0), c(2)); assertEquals(listOf(0.0, 10.0, 14.0), c(3))
        assertEquals(listOf(0.0, -14.0, -16.0), c(4)); assertEquals(listOf(0.0, -14.0, -31.0), c(5)); assertEquals(listOf(0.0, -2.0, -16.0), c(6))
        assertEquals(listOf(0.0, -2.0, 14.0), c(7)); assertEquals(listOf(0.0, -2.0, 2.0), c(8)); assertEquals(listOf(0.0, -14.0, 2.0), c(9))
        assertTrue(Arpeggios.sequence(Tonality.ROOTS[0], 2, Arpeggios.GALAMIAN, 2, false).all { it.cents == 0.0 })
    }

    /** La sèptima natural (−31): tocada encara 25 cents més baixa, ha de seguir sent la sèptima, amb el seu color. */
    @Test fun septimaDeDominant() {
        val steps = Arpeggios.sequence(Tonality.ROOTS[0], 2, listOf(Arpeggios.ALL[4]), 1, true)
        for (off in listOf(-45.0, -25.0, 0.0, 25.0, 45.0)) {
            val t = Scales.Tracker(steps, 7.0)
            steps.forEach { s -> repeat(30) { t.feed(s.midi + (s.cents + if (s.name == "si♭2") off else 0.0) / 100, 20) } }
            t.flush()
            assertTrue("$off", t.finished)
            assertEquals(off, t.stepTone(2)!!, 1e-6); assertEquals(off, t.stepTone(4)!!, 1e-6)
            assertEquals(0.0, t.stepTone(1)!!, 1e-6)
        }
        // A les escales no hi ha cap objectiu tan lluny: la detecció és la de sempre.
        assertTrue(Scales.TYPES.all { ty -> Scales.sequence(Tonality.ROOTS[0], 2, ty, 1, true).none { it.farTarget } })
    }

    @Test fun sequencia() {
        val r = Tonality.ROOTS[0]; val a = Arpeggios.GALAMIAN
        val s = Arpeggios.sequence(r, 2, listOf(a[8], a[0]), 1, true)       // triats al revés: surten en l'ordre de la llista
        assertEquals("do2 mi♭2 sol2 do3 sol2 mi♭2 do2 mi2 sol2 do3 sol2 mi2 do2", s.joinToString(" ") { it.name })
        assertEquals(listOf(6), s.indices.filter { s[it].link })
        assertEquals(9 * 12 + 1, Arpeggios.sequence(r, 2, a, 2, true).size)
        assertTrue(Arpeggios.sequence(r, 2, a, 4, true).zipWithNext().all { (x, y) -> x.midi != y.midi })
        assertEquals("Arpegis 1, 3 i 5", Arpeggios.detail(listOf(a[4], a[0], a[2])))
        assertEquals("Do · 3 arpegis · 1 octava", Arpeggios.title(r, a.take(3), 1)); assertEquals("La♭ major · 1a inversió · 2 octaves", Arpeggios.title(r, listOf(a[1]), 2))
    }

    private val r = Tonality.ROOTS[0]; private val lv = Scales.LEVELS[0]
    private fun res(chosen: List<Arpeggios.Arp>, p: Int, at: Long, octaves: Int = 1) =
        Scales.Result(Arpeggios.title(r, chosen, octaves), lv, p, at, key = Arpeggios.key(r, chosen, 2, octaves, lv, true), detail = Arpeggios.detail(chosen))

    /** Cada arpegi sol té les seves marques; les seqüències, per quantitat; i cap no es perd encara que n'hi hagi moltes. */
    @Test fun marques() {
        val a = Arpeggios.ALL
        val sets = a.map { listOf(it) } + (2..11).map { a.take(it) }
        assertEquals(21, sets.map { Arpeggios.category(it) }.toSet().size)
        val best = sets.mapIndexed { i, c -> res(c, 60 + i, i.toLong()) }
        assertTrue(Scales.isAbsolute(best, res(listOf(a[1]), 62, 99))); assertTrue(!Scales.isAbsolute(best, res(listOf(a[2]), 62, 99)))
        val kept = Scales.kept(best + List(400) { res(sets[it % 21], 10, 100L + it) })
        assertTrue(best.all { it in kept })
        val back = Scales.Result.fromJson(best[3].toJson())
        assertEquals("1:4", Arpeggios.categoryOf(back.key)); assertEquals(a[3], Arpeggios.arpOf(back.key)); assertEquals("La menor · 1a inversió" to "1 octava", Arpeggios.nameAndOctaves(back))
        assertEquals("3", Arpeggios.categoryOf(res(a.take(3), 1, 1).key)); assertEquals(null, Arpeggios.arpOf(res(a.take(3), 1, 1).key))
        assertEquals(null, Arpeggios.categoryOf("M|7|2|1|Avançat|N")); assertEquals(null, Arpeggios.nameAndOctaves(Scales.Result("Do major · 1 octava", lv, 1, 1, key = "M|0|2|1|x")))
        // El mateix arpegi en una altra tonalitat, o amb unes altres octaves, és una altra marca
        val titles = Tonality.ROOTS.flatMap { t -> a.flatMap { arp -> (1..4).map { Arpeggios.title(t, listOf(arp), it) } } }
        assertEquals(titles.size, titles.toSet().size)
    }

    /** Al selector, les notes a sota del nom amb la fórmula de Jordi, «Do menor / Do-mi♭-sol»: les mateixes que es toquen. */
    @Test fun notesDelSelector() {
        assertEquals(listOf("Do menor/Do-mi♭-sol", "La♭ major · 1a inversió/Do-mi♭-la♭", "La♭ augmentat · 1a inversió/Do-mi-la♭", "La menor · 1a inversió/Do-mi-la",
            "Do 7a de dominant, sense 5a/Do-mi-si♭", "Fa major · 2a inversió/Do-fa-la", "Fa menor · 2a inversió/Do-fa-la♭", "Do suspès amb 4a (4-3)/Do-fa-sol",
            "Do major/Do-mi-sol", "7a disminuïda/Do-re♯-fa♯-la", "Do 7a de dominant/Do-mi-sol-si♭"), Arpeggios.ALL.map { "${it.label(r)}/${it.notes(r)}" })
        Tonality.ROOTS.forEach { t -> Arpeggios.ALL.forEach { a ->
            val played = Arpeggios.sequence(t, 2, listOf(a), 1, true).take(a.tones.size).map { it.name.trimEnd { c -> c.isDigit() } }      // sense l'octava
            assertEquals(played.joinToString("-").lowercase(), a.notes(t).lowercase()); assertTrue("?" !in a.notes(t)) } }
    }

    /** Les marques de la prova 18 (claus copiades d'allà) passen al seu arpegi o a la seva quantitat, i no se'n perd cap. */
    @Test fun marquesDAbans() {
        fun old(t: String, p: Int, at: Long, k: String, d: String) = Scales.Result(t, lv, p, at, key = k, detail = d)
        val n = lv.name
        val g = listOf(old("Do · 1 arpegi · 2 octaves", 80, 1, "arp|1|0|2|2|$n|N", "La♭ major · 1a inversió"), old("Sol · 1 arpegi · 1 octava", 81, 4, "arp|1|7|2|1|$n", "Sol menor"),
            old("Do · 9 arpegis · 1 octava", 82, 2, "arp|9|0|2|1|$n|N", "Tots els arpegis"), old("Do · 3 arpegis · 1 octava", 83, 6, "arp|3|0|2|1|$n|N", "Arpegis 1, 3 i 5"))
        val f = listOf(old("Sol · 1 arpegi · 1 octava", 90, 3, "flesch|1|7|2|1|$n|N", "Sol menor"), old("Do · 1 arpegi · 1 octava", 91, 5, "flesch|1|0|2|1|$n|N", "7a disminuïda · do re♯ fa♯ la"),
            old("Do · 7 arpegis · 1 octava", 92, 7, "flesch|7|0|2|1|$n|N", "Els set arpegis"))
        val u = Arpeggios.unify(g, f)
        assertEquals(listOf("La♭ major · 1a inversió · 2 octaves/80/arp|1:2|0|2|2|$n|N/", "Do · 9 arpegis · 1 octava/82/arp|9|0|2|1|$n|N/Els nou de Galamian",
            "Sol menor · 1 octava/90/arp|1:1|7|2|1|$n|N/", "Sol menor · 1 octava/81/arp|1:1|7|2|1|$n/", "7a disminuïda · do re♯ fa♯ la · 1 octava/91/arp|1:10|0|2|1|$n|N/",
            "Do · 3 arpegis · 1 octava/83/arp|3|0|2|1|$n|N/Arpegis 1, 3 i 5", "Do · 7 arpegis · 1 octava/92/arp|7|0|2|1|$n|N/Els set de Flesch"),
            u.map { "${it.title}/${it.percent}/${it.key}/${it.detail}" })
        assertEquals(u.map { it.key + it.title }, Arpeggios.unify(u, emptyList()).map { it.key + it.title })      // fer-ho dos cops no canvia res
        Tonality.ROOTS.forEach { t -> Arpeggios.ALL.forEach { arp ->
            assertEquals("1:${arp.number}", Arpeggios.categoryOf(Arpeggios.unify(listOf(old("x · 1 arpegi · 1 octava", 1, 1, "arp|1|${t.pc}|2|1|$n", arp.name(t))), emptyList())[0].key)) } }
    }
}
