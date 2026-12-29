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

    /** Text per compartir (WhatsApp, correu…). */
    fun shareText(): String = "He mantingut el $note afinat ($target cents) durant $seconds seguits amb l'afinador de " +
        "Purgatònic! ($date)\nhttps://jgallenisimo.github.io/purgatonic/instala/"

    companion object {
        fun fromJson(j: JSONObject) = Record(j.optLong("ms"), j.optString("nota"), j.optString("objectiu"), j.optLong("quan"))
    }
}

object Records {
    const val KEEP = 10
    /** Menys d'aquest temps no compta: és passar per la zona verda, no mantenir-s'hi. */
    const val MIN_MS = 1000L
    /** Marge per estar en verd: la lectura (en passos de 0,5) a mig cent o menys de l'objectiu. */
    const val GREEN_CENTS = 0.5
    private const val PREF = "afinador_records"

    fun load(prefs: android.content.SharedPreferences): List<Record> = runCatching {
        val a = JSONArray(prefs.getString(PREF, "[]"))
        List(a.length()) { Record.fromJson(a.getJSONObject(it)) }
    }.getOrDefault(emptyList())

    fun save(prefs: android.content.SharedPreferences, list: List<Record>) =
        prefs.edit().putString(PREF, JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()).apply()

    /** El rànquing amb r afegit (els KEEP millors, de més llarg a més curt) i la posició de r (0 = rècord), o -1 si no hi entra. */
    fun insert(list: List<Record>, r: Record): Pair<List<Record>, Int> {
        if (r.millis < MIN_MS) return list to -1
        val all = (list + r).sortedWith(compareByDescending<Record> { it.millis }.thenBy { it.at }).take(KEEP)
        return all to all.indexOf(r)
    }
}
