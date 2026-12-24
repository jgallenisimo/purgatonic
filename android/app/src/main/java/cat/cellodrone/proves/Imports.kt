package cat.cellodrone.proves

import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import android.widget.Toast
import org.json.JSONArray
import java.io.File
import java.io.InputStream

/**
 * Límits dels fitxers de seqüències que arriben de fora. Un fitxer enorme es desava i bloquejava la pantalla
 * cada vegada que s'obria. La web fa servir les mateixes xifres (sequencies.js, LIMITS).
 */
object Limits {
    const val BYTES = 256 * 1024
    const val CHORDS = 200
    const val BEATS = 999
    const val NAME = 80

    /** El text del fitxer, o null si passa de la mida màxima (sense llegir-lo sencer). */
    fun read(input: InputStream): String? {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val n = input.read(buf)
            if (n < 0) return out.toString("UTF-8").removePrefix("\uFEFF")
            out.write(buf, 0, n)
            if (out.size() > BYTES) return null
        }
    }

    /** Nom d'un fitxer importat: una sola línia, sense caràcters invisibles i no gaire llarg. */
    fun cleanName(name: String): String =
        name.replace(Regex("[\\s\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]+"), " ").trim().take(NAME).trim()
}

/** El text d'un fitxer triat o rebut. Si no es pot llegir o és massa gran, ho diu i retorna null. */
fun readSequenceFile(a: Activity, uri: Uri): String? {
    val text = try {
        a.contentResolver.openInputStream(uri)!!.use { Limits.read(it) }
    } catch (e: Exception) {
        Toast.makeText(a, "No s'ha pogut llegir el fitxer", Toast.LENGTH_LONG).show(); return null
    }
    if (text == null) Toast.makeText(a, "Aquest fitxer és massa gran per ser una seqüència", Toast.LENGTH_LONG).show()
    return text
}

/** Abans de desar res que ve de fora, es pregunta. */
fun confirmImport(a: Activity, name: String, chords: Int, mode: Int, onYes: () -> Unit) {
    if (chords > Limits.CHORDS) {
        Toast.makeText(a, "Aquesta seqüència té massa acords ($chords). El màxim és ${Limits.CHORDS}.", Toast.LENGTH_LONG).show()
        return
    }
    AlertDialog.Builder(a).setTitle("Vols importar aquesta seqüència?")
        .setMessage("«$name»\n${if (chords == 1) "1 acord" else "$chords acords"} · mode ${Modes.NAMES[mode]}")
        .setPositiveButton("Importa") { _, _ -> onYes() }
        .setNegativeButton("Cancel·la", null)
        .show()
}

/**
 * Llistes desades en un fitxer JSON de l'app. Es guarda també la versió anterior (.bak): si el fitxer es fa
 * malbé, es recupera d'allà en lloc de començar de zero, i el malmès no s'esborra (.malmes).
 */
object SafeFile {
    private fun side(file: File, ext: String) = File(file.path + ext)

    fun <T> load(file: File, parse: (JSONArray) -> T): T? {
        for (f in listOf(file, side(file, ".bak"))) runCatching { return parse(JSONArray(f.readText())) }
        return null
    }

    fun save(file: File, all: JSONArray) {
        if (file.exists()) {
            val good = runCatching { JSONArray(file.readText()) }.isSuccess
            file.copyTo(side(file, if (good) ".bak" else ".malmes"), overwrite = true)
        }
        val tmp = side(file, ".tmp")
        tmp.outputStream().use { it.write(all.toString(1).toByteArray()); it.fd.sync() }
        tmp.renameTo(file)
    }
}
