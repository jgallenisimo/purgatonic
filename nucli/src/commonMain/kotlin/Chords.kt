package cat.cellodrone.proves

import kotlin.math.log2
import kotlin.math.roundToInt

/**
 * Catàleg d'acords: intervals, desviacions del mode NATURAL i noms per veu.
 * Font: «Afinacio acords.pdf», taula verificada per Jordi el 22-12-2026.
 * Ha de ser idèntic a fase0/cellodrone/chords.py (el test de paritat ho comprova).
 */
data class Interval(val semitones: Int, val cents: Double)

data class ChordType(val code: String, val spoken: String, val intervals: List<Interval>) {
    /** Nom per veu amb fonamental do, per a la taula de nomenclatura. */
    val example: String get() = "dron, ${"do $spoken".trim()}"
}

object Chords {
    /** La quinta del «buit» en NATURAL és la quinta justa 3:2, com a la versió 0.2. */
    val JUST_FIFTH_CENTS = 1200 * log2(1.5) - 700

    private fun t(code: String, spoken: String, vararg iv: Pair<Int, Number>) =
        ChordType(code, spoken, iv.map { Interval(it.first, it.second.toDouble()) })

    val TYPES = listOf(
        t("nota", ""),
        t("buit", "buit", 7 to JUST_FIFTH_CENTS),
        t("M", "major", 4 to -14, 7 to 2),
        t("m", "menor", 3 to 16, 7 to 2),
        t("dis", "disminuït", 3 to 16, 6 to -17),
        t("aug", "augmentat", 4 to -14, 8 to -4),
        t("M6", "sisena", 4 to -14, 7 to 2, 9 to -16),
        t("m6", "menor sisena", 3 to 16, 7 to 2, 9 to 19),
        t("dis(b6)", "disminuït sisena", 3 to 16, 6 to -17, 8 to 14),
        t("7", "setena", 4 to -14, 7 to 2, 10 to -31),
        t("7M", "setena major", 4 to -14, 7 to 2, 11 to -12),
        t("m7", "menor setena", 3 to 16, 7 to 2, 10 to 18),
        t("7(#5)", "setena augmentat", 4 to -14, 8 to 2, 10 to -31),
        t("dis7", "disminuït setena", 3 to 16, 6 to -17, 9 to 19),
        t("m7(b5)", "menor setena quinta disminuïda", 3 to 16, 6 to -17, 10 to 18),
        t("7(b5)", "setena quinta disminuïda", 4 to -14, 6 to 3, 10 to -31),
        t("m7M", "menor setena major", 3 to 16, 7 to 2, 11 to 11),
        t("7M(#5)", "setena major augmentat", 4 to -14, 8 to -4, 11 to 26),
        t("semidis", "semi disminuït", 3 to 16, 6 to -17, 10 to 16),
        t("9/7", "novena", 4 to -14, 7 to 2, 10 to -31, 14 to 4),
        t("b9/7", "novena menor", 4 to -14, 7 to 2, 10 to -31, 13 to 5),
        t("9/7M", "novena major", 4 to -14, 7 to 2, 11 to -12, 14 to 4),
    )

    fun byCode(code: String) = TYPES.first { it.code == code }

    /** Nom d'una nota (sense octava) amb el seu interval sobre do, per a la taula. */
    private val NAMES_OVER_DO = mapOf(3 to "mi♭", 4 to "mi", 6 to "sol♭", 7 to "sol", 8 to "la♭",
        9 to "la", 10 to "si♭", 11 to "si", 13 to "re♭", 14 to "re")

    /** «sol +2 · mi −14»: notes sobre do, de la més aguda a la més greu, amb la desviació NATURAL. */
    fun deviationsOverDo(type: ChordType): String {
        if (type.intervals.isEmpty()) return "do (sense desviació)"
        return type.intervals.reversed().joinToString(" · ") { iv ->
            var name = NAMES_OVER_DO.getValue(iv.semitones)
            if (type.code.contains("#5") && iv.semitones == 8 || type.code == "aug" && iv.semitones == 8) name = "sol♯"
            val c = iv.cents.roundToInt()
            "$name ${if (c > 0) "+$c" else if (c < 0) "−${-c}" else "0"}"
        }
    }
}

/** Nom de l'acord per a la pantalla, amb majúscula inicial: «Re menor», «Sol», «Do setena». */
fun Chord.title(): String {
    val name = if (type.code == "nota") NOTE_NAMES[root] else label
    return name.replaceFirstChar { it.uppercase() }
}

/** Etiqueta d'un tipus d'acord a les llistes. */
fun chordTypeLabel(t: ChordType) = when (t.code) {
    "nota" -> "nota sola"
    "buit" -> "buit (sense tercera)"
    else -> "${t.spoken} · ${t.code}"
}
