package cat.cellodrone.proves

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import java.io.File

/**
 * Reconeixement d'ordres dins el mòbil (Vosk, model català petit). L'àudio no surt mai del mòbil.
 * El model (43 MB) no va dins l'APK: es baixa una sola vegada d'alphacephei.com quan l'usuari
 * activa les ordres de veu, es comprova (SHA-256) i es desa a la memòria de l'app.
 */
class VoiceInput(private val context: Context) {
    companion object {
        private const val RATE = 16000
        private const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-ca-0.4.zip"
        private const val MODEL_SHA256 = "99f90bfff5c2b187c705ddbc20aaa2600eddc359466f404404f1db6029fba5d4"
        const val MODEL_MB = 43
        private const val MODEL_VERSION = "vosk-model-small-ca-0.4/2"
    }

    @Volatile private var model: Model? = null
    val ready get() = model != null

    private val dir get() = File(context.filesDir, "model-ca")
    private val stamp get() = File(dir, ".versio")

    /** Cert si el model ja és al mòbil (no cal baixar res). */
    val downloaded get() = stamp.exists() && stamp.readText() == MODEL_VERSION

    /** Baixa el model si cal i el carrega. progress(0..100). Cridar fora del fil principal. */
    fun prepare(progress: (Int) -> Unit = {}) {
        if (model != null) return
        if (!downloaded) download(progress)
        model = Model(dir.path)
    }

    private fun download(progress: (Int) -> Unit) {
        val zip = File(context.cacheDir, "model-ca.zip")
        val conn = java.net.URL(MODEL_URL).openConnection() as java.net.HttpURLConnection
        conn.connectTimeout = 15000; conn.readTimeout = 30000
        val total = conn.contentLengthLong
        val sha = java.security.MessageDigest.getInstance("SHA-256")
        conn.inputStream.use { i -> zip.outputStream().use { o ->
            val buf = ByteArray(64 * 1024); var done = 0L; var last = -1
            while (true) {
                val n = i.read(buf); if (n < 0) break
                o.write(buf, 0, n); sha.update(buf, 0, n); done += n
                val pct = if (total > 0) (done * 100 / total).toInt() else 0
                if (pct != last) { last = pct; progress(pct) }
            }
        } }
        conn.disconnect()
        val hex = sha.digest().joinToString("") { "%02x".format(it) }
        if (hex != MODEL_SHA256) { zip.delete(); error("El fitxer baixat no és correcte. Torna-ho a provar.") }
        dir.deleteRecursively(); dir.mkdirs()
        java.util.zip.ZipInputStream(zip.inputStream().buffered()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                val rel = e.name.substringAfter('/')                     // treu «vosk-model-small-ca-0.4/»
                if (e.isDirectory || rel.isBlank() || rel.contains("align_lexicon")) continue  // l'alineació no cal
                val out = File(dir, rel)
                require(out.canonicalPath.startsWith(dir.canonicalPath + File.separator)) { "Camí no permès" }
                out.parentFile?.mkdirs()
                out.outputStream().use { z.copyTo(it) }
            }
        }
        zip.delete()
        stamp.writeText(MODEL_VERSION)
    }

    /**
     * Escolta fins que acaba la frase (o maxSeconds) i en torna el text. Cridar fora del fil principal.
     * cancel() atura l'escolta abans d'hora.
     */
    @Volatile private var cancelled = false
    fun cancel() { cancelled = true }

    @SuppressLint("MissingPermission")
    fun listenOnce(maxSeconds: Double = 4.0, levels: MutableList<Double>? = null): String {
        val m = model ?: error("Model no preparat")
        cancelled = false
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val rec = openMic()
        val recognizer = Recognizer(m, RATE.toFloat(), VoiceCommands.grammarJson())
        val buf = ShortArray(RATE / 10)
        var text = ""
        try {
            rec.startRecording()
            var read = 0
            var heardSomething = false
            while (!cancelled && read < maxSeconds * RATE) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                read += n
                levels?.addAll(SoundCheck.frameLevels(buf, n, RATE))
                if (recognizer.acceptWaveForm(buf, n)) {
                    text = JSONObject(recognizer.result).optString("text")
                    if (text.isNotBlank()) break
                } else if (JSONObject(recognizer.partialResult).optString("partial").replace("[unk]", "").isNotBlank()) {
                    heardSomething = true
                }
                // Si en 2,5 s no ha començat cap paraula, no cal esperar més.
                if (!heardSomething && read > 2.5 * RATE) break
            }
            if (text.isBlank()) text = JSONObject(recognizer.finalResult).optString("text")
        } finally {
            rec.stop(); rec.release(); recognizer.close()
        }
        return text
    }

    @SuppressLint("MissingPermission")
    private fun openMic(): AudioRecord {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        return AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(min, RATE / 2))
    }

    /** Grava uns segons i torna el nivell de cada tros de 50 ms (dBFS). Cridar fora del fil principal. */
    fun measure(seconds: Double): List<Double> {
        cancelled = false
        val rec = openMic()
        val buf = ShortArray(RATE / 10)
        val out = mutableListOf<Double>()
        try {
            rec.startRecording()
            var read = 0
            while (!cancelled && read < seconds * RATE) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                read += n
                out += SoundCheck.frameLevels(buf, n, RATE)
            }
        } finally { rec.stop(); rec.release() }
        return out
    }

    /**
     * Escolta contínua: crida onPhrase amb cada frase acabada fins que es cridi cancel().
     * onLevel rep el nivell de cada tros de 50 ms (per vigilar el drone). Cridar fora del fil principal.
     */
    fun listenContinuously(onPhrase: (String) -> Unit, onLevel: (Double) -> Unit = {}) {
        val m = model ?: error("Model no preparat")
        cancelled = false
        val rec = openMic()
        val recognizer = Recognizer(m, RATE.toFloat(), VoiceCommands.grammarJson())
        val buf = ShortArray(RATE / 10)
        try {
            rec.startRecording()
            while (!cancelled) {
                val n = rec.read(buf, 0, buf.size)
                if (n <= 0) continue
                SoundCheck.frameLevels(buf, n, RATE).forEach(onLevel)
                if (recognizer.acceptWaveForm(buf, n)) {
                    val text = JSONObject(recognizer.result).optString("text")
                    if (text.replace("[unk]", "").isNotBlank()) onPhrase(text)
                }
            }
        } finally {
            rec.stop(); rec.release(); recognizer.close()
        }
    }
}
