package cat.cellodrone.proves

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Una sessió: una llista curta d'acords per a una obra («Minuet en sol major»: Sol, Re setena…). */
data class Session(var name: String, val chords: MutableList<Chord> = mutableListOf()) {
    fun toJson(): JSONObject = JSONObject().put("nom", name).put("acords", JSONArray().apply {
        chords.forEach { put(JSONObject().put("nota", it.root).put("tipus", it.type.code)) }
    })

    companion object {
        fun fromJson(j: JSONObject) = Session(j.optString("nom"), j.optJSONArray("acords").let { arr ->
            (0 until (arr?.length() ?: 0)).mapNotNull { i ->
                val o = arr!!.getJSONObject(i)
                val type = Chords.TYPES.firstOrNull { it.code == o.optString("tipus") } ?: return@mapNotNull null
                Chord(o.optInt("nota").coerceIn(0, 11), type)
            }.toMutableList()
        })
    }
}

/** Les sessions es guarden en un sol fitxer dins la memòria de l'app (filesDir/sessions.json). */
class SessionStore(private val file: File) {
    fun load(): MutableList<Session> = runCatching {
        val arr = JSONArray(file.readText())
        MutableList(arr.length()) { Session.fromJson(arr.getJSONObject(it)) }
    }.getOrElse { mutableListOf() }

    fun save(list: List<Session>) {
        val tmp = File(file.path + ".tmp")
        tmp.writeText(JSONArray().apply { list.forEach { put(it.toJson()) } }.toString(1))
        tmp.renameTo(file)
    }
}

/** Fitxer per compartir una seqüència del mode Manual (JSON amb una marca de format). */
object SessionFile {
    // «voluntari» era el nom del mode a la 3.2: es manté perquè els fitxers ja compartits es continuïn obrint.
    private const val FORMAT = "purgatonic-voluntari"

    fun encode(s: Session): String = s.toJson().put("format", FORMAT).put("versio", 1).toString(1)

    /** null si el text no és una seqüència del mode Manual. */
    fun decode(text: String): Session? = runCatching {
        val j = JSONObject(text)
        if (j.optString("format") != FORMAT || !j.has("acords")) null else Session.fromJson(j)
    }.getOrNull()

    fun fileName(s: Session): String {
        val base = s.name.trim().replace(Regex("[^\\p{L}\\p{N} ._-]"), "").replace(' ', '_').take(60)
        return "${base.ifBlank { "sequencia" }}.json"
    }
}
