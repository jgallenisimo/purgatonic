package cat.cellodrone.proves

/** Una ordre de veu ja entesa. */
sealed class VoiceCommand {
    data class Play(val chord: Chord) : VoiceCommand()
    object Stop : VoiceCommand()
    object Louder : VoiceCommand()
    object Softer : VoiceCommand()
    data class Tuning(val natural: Boolean) : VoiceCommand()
    /** A les sessions: passar a l'acord següent o tornar a l'anterior. */
    object Next : VoiceCommand()
    object Previous : VoiceCommand()
}

/**
 * Gramàtica tancada de les ordres i interpretació del text reconegut.
 * Ha de coincidir amb fase0/voice_bench.py (ROOTS, KINDS, COMMANDS).
 * Amb el botó «Parla», la paraula «dron» és opcional.
 */
object VoiceCommands {
    const val WAKE = "dron"
    /** «mi», «mi nota sola» i «nota sola mi» fan sonar el mateix: la nota sola. */
    const val SINGLE = "nota sola"

    /** Noms de nota tal com es diuen → classe de nota (0 = do). */
    val ROOTS = linkedMapOf(
        "do" to 0, "do sostingut" to 1, "re bemoll" to 1, "re" to 2, "re sostingut" to 3, "mi bemoll" to 3,
        "mi" to 4, "fa" to 5, "fa sostingut" to 6, "sol bemoll" to 6, "sol" to 7, "sol sostingut" to 8,
        "la bemoll" to 8, "la" to 9, "la sostingut" to 10, "si bemoll" to 10, "si" to 11,
    )
    private val COMMANDS = mapOf(
        "para" to VoiceCommand.Stop, "més fort" to VoiceCommand.Louder, "més fluix" to VoiceCommand.Softer,
        "mode natural" to VoiceCommand.Tuning(true), "mode temperat" to VoiceCommand.Tuning(false),
        "afinació natural" to VoiceCommand.Tuning(true), "afinació temperada" to VoiceCommand.Tuning(false),
        "següent" to VoiceCommand.Next, "anterior" to VoiceCommand.Previous,
    )

    /** Totes les frases possibles, amb i sense «dron», més [unk] per a la resta. */
    fun grammar(): List<String> {
        val bare = ROOTS.keys.flatMap { r -> Chords.TYPES.map { "$r ${it.spoken}".trim() } + "$r $SINGLE" + "$SINGLE $r" } + COMMANDS.keys
        return bare + bare.map { "$WAKE $it" } + "[unk]"
    }

    /** Gramàtica en el format JSON que demana Vosk. */
    fun grammarJson(): String = org.json.JSONArray(grammar()).toString()

    /** requireWake: en escolta contínua la frase ha de començar per «dron». */
    fun parse(text: String, requireWake: Boolean = false): VoiceCommand? {
        var t = text.lowercase().replace(Regex("[^\\p{L} ]"), " ").split(" ").filter { it.isNotBlank() && it != "[unk]" }.joinToString(" ")
        if (t.startsWith("$WAKE ")) t = t.removePrefix("$WAKE ") else if (requireWake) return null
        COMMANDS[t]?.let { return it }
        if (t.startsWith("$SINGLE ") || t.endsWith(" $SINGLE")) {
            val root = ROOTS[t.removePrefix("$SINGLE ").removeSuffix(" $SINGLE")] ?: return null
            return VoiceCommand.Play(Chord(root, Chords.byCode("nota")))
        }
        for (root in ROOTS.keys.sortedByDescending { it.length }) {
            if (t == root) return VoiceCommand.Play(Chord(ROOTS.getValue(root), Chords.byCode("nota")))
            if (t.startsWith("$root ")) {
                val type = Chords.TYPES.firstOrNull { it.spoken == t.removePrefix("$root ") } ?: continue
                return VoiceCommand.Play(Chord(ROOTS.getValue(root), type))
            }
        }
        return null
    }
}
