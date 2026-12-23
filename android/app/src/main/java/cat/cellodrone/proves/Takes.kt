package cat.cellodrone.proves

/** Tipus de presa de la fase 0 i les indicacions que es mostren pas a pas. */
enum class TakeType(val label: String, val code: String, val withDrone: Boolean) {
    VOICE("Ordres de veu amb el drone sonant", "veu", true),
    VOICE_SILENT("Ordres de veu sense drone", "veu-sense-drone", false),
    DRONE_ONLY("Escoltar el drone (30 s)", "drone-sol", true),
}

object Prompts {
    /** Noms de nota tal com es diuen (els mateixos que la gramàtica del reconeixedor). */
    val SPOKEN_ROOTS = listOf("do", "do sostingut", "re bemoll", "re", "mi bemoll", "mi", "fa",
        "fa sostingut", "sol", "la bemoll", "la", "si bemoll", "si")
    val COMMANDS = listOf("para", "més fort", "més fluix", "mode natural", "mode temperat")
    private val KINDS = listOf("major", "menor", "buit", "")

    fun forTake(type: TakeType): List<String> = when (type) {
        TakeType.VOICE, TakeType.VOICE_SILENT -> voice()
        TakeType.DRONE_ONLY -> listOf("Escolta el drone 30 s, sense parlar", "Fi")
    }

    private fun voice(): List<String> {
        val phrases = mutableListOf<String>()
        // Dues passades per les 13 notes, alternant major, menor, buit i nota sola.
        for (pass in 0 until 2) {
            SPOKEN_ROOTS.forEachIndexed { i, root ->
                val kind = KINDS[(i + pass) % KINDS.size]
                phrases += "Digues: «dron, ${"$root $kind".trim()}»"
            }
        }
        // Una vegada cada tipus del PDF (setenes, novenes…), amb fonamentals diferents.
        Chords.TYPES.filter { it.spoken !in KINDS }.forEachIndexed { i, t ->
            phrases += "Digues: «dron, ${SPOKEN_ROOTS[(i * 5) % SPOKEN_ROOTS.size]} ${t.spoken}»"
        }
        COMMANDS.forEach { phrases += "Digues: «dron, $it»" }
        // Frases que NO han d'activar res (falses alarmes)
        listOf("ara toco la segona part", "re major sona bé avui", "on he deixat el llapis",
            "dona'm un moment").forEach { phrases += "Digues (no és una ordre): «$it»" }
        phrases.shuffle(java.util.Random(7))
        return listOf("Silenci 10 s") + phrases + "Fi"
    }
}
