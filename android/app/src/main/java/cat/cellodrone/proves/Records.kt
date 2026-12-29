package cat.cellodrone.proves

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Repte de l'afinador (Jordi, 28-12-2026): quanta estona aconsegueixes mantenir una nota en verd, seguit.
 * Es guarden els millors temps (rànquing) només en aquest mòbil, amb el dia i l'hora, la nota i l'objectiu.
 */
data class Record(val millis: Long, val note: String, val target: String, val at: Long) {
    fun toJson(): JSONObject = JSONObject().put("ms", millis).put("nota", note).put("objectiu", target).put("quan", at)

    val seconds: String get() = "%.1f".format(Locale.ROOT, millis / 1000.0).replace('.', ',') + " s"
    val date: String get() = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(Date(at))

    /** Text per compartir (WhatsApp, correu…): la marca, la posició, quan, i on baixar l'app. */
    fun shareText(place: String? = null): String {
        val ref = if (target == "0") "afinat" else "afinat a $target cents"
        return "🎻 He mantingut el $note $ref durant $seconds seguits amb l'afinador de Purgatònic" +
            (place?.let { " ($it)" } ?: "") + ".\n$date\n\nBaixa l'app gratis: https://jgallenisimo.github.io/purgatonic/instala/"
    }

    companion object {
        fun fromJson(j: JSONObject) = Record(j.optLong("ms"), j.optString("nota"), j.optString("objectiu"), j.optLong("quan"))
    }
}

object Records {
    /** Posicions que es guarden: les 5 millors en absolut i les 3 millors de cada nota (Jordi, 29-12-2026). */
    const val TOP = 5
    const val PER_NOTE = 3
    /** Menys d'aquest temps no compta: és passar per la zona verda, no mantenir-s'hi. */
    const val MIN_MS = 1000L
    /** Marge per estar en verd: la lectura (en passos de 0,5) entre −0,5 i +0,5 cents de la referència. */
    const val GREEN_CENTS = 0.5
    private const val PREF = "afinador_records"

    fun load(prefs: android.content.SharedPreferences): List<Record> = runCatching {
        val a = JSONArray(prefs.getString(PREF, "[]"))
        List(a.length()) { Record.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun save(prefs: android.content.SharedPreferences, list: List<Record>) =
        prefs.edit().putString(PREF, JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()

    private val order = compareByDescending<Record> { it.millis }.thenBy { it.at }

    /** Les 5 millors marques de totes les notes. */
    fun top(list: List<Record>) = list.sortedWith(order).take(TOP)

    /** Les 3 millors de cada nota, per ordre de nota (de greu a aguda). */
    fun byNote(list: List<Record>): List<Pair<String, List<Record>>> =
        list.groupBy { it.note }.map { (n, l) -> n to l.sortedWith(order).take(PER_NOTE) }.sortedBy { noteOrder(it.first) }

    /** «sol4» → número per ordenar de greu a aguda. */
    fun noteOrder(note: String): Int {
        val oct = note.takeLastWhile { it.isDigit() }.toIntOrNull() ?: 0
        val name = note.dropLast(note.takeLastWhile { it.isDigit() }.length)
        return oct * 12 + NOTE_NAMES.indexOf(name).coerceAtLeast(0)
    }

    /** Resultat d'afegir una marca: la llista nova, la posició absoluta i la de la seva nota (0 = primera; -1 = no hi entra). */
    class Result(val list: List<Record>, val absolute: Int, val inNote: Int)

    fun insert(list: List<Record>, r: Record): Result {
        if (r.millis < MIN_MS) return Result(list, -1, -1)
        val all = list + r
        val keepTop = top(all).toSet()
        val keepNote = byNote(all).flatMap { it.second }.toSet()
        val kept = all.filter { it in keepTop || it in keepNote }.sortedWith(order)
        return Result(kept, top(kept).indexOf(r), kept.filter { it.note == r.note }.indexOf(r).takeIf { it < PER_NOTE } ?: -1)
    }
}
