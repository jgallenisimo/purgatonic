package cat.cellodrone.proves

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper

/**
 * Escolta el micròfon per a l'afinador i hi busca la nota (PitchDetector). No grava ni desa res: les mostres
 * es fan servir en directe i es descarten. Només funciona mentre la pantalla de l'afinador és oberta.
 * onReading rep, al fil principal, la freqüència (o null si no hi ha cap nota clara) unes 45 vegades per segon.
 */
class TunerMic(private val context: Context, private val onReading: (Double?) -> Unit) {
    @Volatile private var running = false
    private var thread: Thread? = null
    private val main = Handler(Looper.getMainLooper())

    @SuppressLint("MissingPermission")    // l'activitat demana el permís abans de cridar start()
    fun start() {
        if (running) return
        running = true
        thread = Thread {
            val sr = 48000
            // Sense processar (sense supressió de soroll ni control de guany), si el mòbil ho permet.
            val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val source = if (am.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true")
                MediaRecorder.AudioSource.UNPROCESSED else MediaRecorder.AudioSource.VOICE_RECOGNITION
            val det = PitchDetector(sr)
            val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT)
            val rec = runCatching {
                AudioRecord(source, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_FLOAT, maxOf(minBuf, det.frameSize * 4 * 2))
            }.getOrNull()
            if (rec == null || rec.state != AudioRecord.STATE_INITIALIZED) { running = false; rec?.release(); return@Thread }
            val frame = FloatArray(det.frameSize)
            val hop = FloatArray(1024)
            rec.startRecording()
            try {
                while (running) {
                    var got = 0
                    while (got < hop.size && running) {
                        val n = rec.read(hop, got, hop.size - got, AudioRecord.READ_BLOCKING)
                        if (n <= 0) break
                        got += n
                    }
                    if (got < hop.size) continue
                    System.arraycopy(frame, hop.size, frame, 0, frame.size - hop.size)
                    System.arraycopy(hop, 0, frame, frame.size - hop.size, hop.size)
                    val hz = det.detect(frame)
                    main.post { if (running) onReading(hz) }
                }
            } finally {
                rec.stop(); rec.release()
            }
        }.apply { name = "afinador"; start() }
    }

    fun stop() {
        running = false
        thread?.join(500)
        thread = null
    }
}
