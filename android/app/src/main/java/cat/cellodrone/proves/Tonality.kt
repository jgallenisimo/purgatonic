package cat.cellodrone.proves

import kotlin.math.roundToInt

/**
 * Llista de l'afinador (Jordi, 28-12-2026): es tria una fonamental (Do per defecte) i surten els 20 tipus
 * d'acord del PDF sobre aquella fonamental, amb la desviació NATURAL de cada nota respecte de la fonamental
 * (la mateixa taula verificada que fa sonar l'app: Chords.TYPES). La fonamental sempre és 0.
 */
object Tonality {
    private val LETTERS = listOf("do", "re", "mi", "fa", "sol", "la", "si")
    private val LETTER_PC = listOf(0, 2, 4, 5, 7, 9, 11)

    /** Nom d'una nota a partir de la lletra (0 = do) i la classe de nota (0-11): «fa♯», «mi♭», «si𝄫»… */
    fun spell(letter: Int, pc: Int): String {
        val l = ((letter % 7) + 7) % 7
        var acc = ((pc - LETTER_PC[l]) % 12 + 12) % 12
        if (acc > 6) acc -= 12
        val sign = when (acc) { 0 -> ""; 1 -> "♯"; 2 -> "𝄪"; -1 -> "♭"; -2 -> "𝄫"; else -> "?" }
        return LETTERS[l] + sign
    }

    /** Les 12 fonamentals, amb els noms de la resta de l'app (NOTE_NAMES): do, do♯, re, mi♭… */
    class Root(val pc: Int, val letter: Int) {
        val name: String get() = spell(letter, pc)
    }
    val ROOTS = listOf(Root(0, 0), Root(1, 0), Root(2, 1), Root(3, 2), Root(4, 2), Root(5, 3), Root(6, 3),
        Root(7, 4), Root(8, 5), Root(9, 5), Root(10, 6), Root(11, 6))

    class Note(val name: String, val pc: Int, val cents: Double)
    class RootChord(val symbol: String, val spoken: String, val notes: List<Note>)

    /**
     * Quantes lletres hi ha de la fonamental a cada nota, com a la taula sobre do (Chords.deviationsOverDo):
     * tercera +2, quinta +4, sisena +5, setena +6, novena +1. El 8 és la♭ (sisena menor), excepte als acords
     * augmentats, on és sol♯ (quinta augmentada).
     */
    internal fun letterSteps(type: ChordType, semis: Int) = when (semis) {
        3, 4 -> 2
        5 -> 3
        6, 7 -> 4
        8 -> if (type.code == "aug" || type.code.contains("#5")) 4 else 5
        9 -> 5
        10, 11 -> 6
        13, 14 -> 1
        else -> 0
    }

    /** Els tipus del PDF (sense «nota sola» ni «quinta buida») sobre la fonamental triada. */
    fun chords(root: Root): List<RootChord> = Chords.TYPES.filter { it.code != "nota" && it.code != "buit" }.map { type ->
        RootChord("${root.name.replaceFirstChar { it.uppercase() }} ${type.code}", type.spoken, notes(root, type))
    }

    fun notes(root: Root, type: ChordType): List<Note> = listOf(Note(root.name, root.pc, 0.0)) + type.intervals.map { iv ->
        Note(spell(root.letter + letterSteps(type, iv.semitones), (root.pc + iv.semitones) % 12), (root.pc + iv.semitones) % 12, iv.cents)
    }

    /** Les notes de l'acord que sona, per a la targeta dels Drons: «do · mi · sol»; amb afinació justa, «do · mi −14 · sol +2». */
    fun line(chord: Chord, natural: Boolean): String {
        if (chord.type.intervals.isEmpty()) return chordTypeLabel(chord.type)
        return notes(ROOTS[chord.root], chord.type).joinToString(" · ") { n ->
            val c = n.cents.roundToInt()
            if (!natural || c == 0) n.name else "${n.name} ${if (c > 0) "+$c" else "−${-c}"}"
        }
    }
}
