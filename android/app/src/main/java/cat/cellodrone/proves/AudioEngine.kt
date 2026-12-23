package cat.cellodrone.proves

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Reprodueix el drone i grava el micròfon alhora, a 48 kHz mono 16 bits.
 *
 * El micròfon s'obre amb UNPROCESSED si el mòbil el suporta (sense supressió de
 * soroll ni guany automàtic) i, si no, amb VOICE_RECOGNITION. Mai amb
 * VOICE_COMMUNICATION, que posaria el Bluetooth en mode trucada.
 */
class AudioEngine(private val audioManager: AudioManager) {
    companion object {
        const val SAMPLE_RATE = 48000
    }

    val unprocessedSupported: Boolean =
        audioManager.getProperty(AudioManager.PROPERTY_SUPPORT_AUDIO_SOURCE_UNPROCESSED) == "true"

    @Volatile private var running = false
    private var playThread: Thread? = null
    private var recordThread: Thread? = null
    private var voice: DroneVoice? = null

    /** Mostra del fitxer en què el drone s'ha posat en marxa (aprox.), -1 si no n'hi ha. */
    @Volatile var droneStartFrame = -1L
        private set
    @Volatile var framesRecorded = 0L
        private set
    @Volatile var peakLevel = 0f      // 0..1, per al vúmetre
        private set
    var sourceName = ""
        private set

    fun outputDeviceName(): String {
        val outs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val bt = outs.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET
        }
        return if (bt != null) "bluetooth: ${bt.productName}" else "altaveu del mòbil"
    }

    fun setDroneVolume(v: Double) {
        voice?.targetGain = v
    }

    @SuppressLint("MissingPermission")
    /** wavFile null = només fer sonar el drone (provar el so), sense gravar. */
    fun start(wavFile: File?, partials: List<Partial>?, droneVolume: Double) {
        check(!running)
        running = true
        droneStartFrame = -1
        framesRecorded = 0
        val source = if (unprocessedSupported) MediaRecorder.AudioSource.UNPROCESSED
        else MediaRecorder.AudioSource.VOICE_RECOGNITION
        sourceName = if (unprocessedSupported) "UNPROCESSED" else "VOICE_RECOGNITION"
        if (wavFile != null) startRecording(wavFile, source)
        if (partials != null) startDrone(partials, droneVolume)
    }

    @SuppressLint("MissingPermission")
    private fun startRecording(wavFile: File, source: Int) {
        val minIn = AudioRecord.getMinBufferSize(SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val record = AudioRecord(source, SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT, maxOf(minIn, SAMPLE_RATE / 5) * 2)
        val writer = WavWriter(wavFile, SAMPLE_RATE)

        recordThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
            val buf = ShortArray(SAMPLE_RATE / 50)
            record.startRecording()
            try {
                while (running) {
                    val n = record.read(buf, 0, buf.size)
                    if (n <= 0) continue
                    writer.write(buf, n)
                    framesRecorded += n
                    var peak = 0
                    for (i in 0 until n) peak = maxOf(peak, kotlin.math.abs(buf[i].toInt()))
                    peakLevel = peak / 32768f
                }
            } finally {
                record.stop()
                record.release()
                writer.close()
            }
        }, "gravacio").apply { start() }
    }

    private fun startDrone(partials: List<Partial>, droneVolume: Double) {
        run {
            val v = DroneVoice(partials, SAMPLE_RATE).also { it.targetGain = droneVolume }
            voice = v
            playThread = Thread({
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
                val track = mediaTrack()
                val block = ShortArray(SAMPLE_RATE / 100)
                track.play()
                droneStartFrame = framesRecorded
                try {
                    while (running) {
                        v.render(block, block.size)
                        track.write(block, 0, block.size)
                    }
                } finally {
                    track.stop()
                    track.release()
                }
            }, "drone").apply { start() }
        }
    }

    fun stop() {
        running = false
        playThread?.join(2000)
        recordThread?.join(2000)
        playThread = null
        recordThread = null
        voice = null
    }
}

/** WAV PCM 16 bits mono. La capçalera s'escriu en tancar. */
/** Sortida de música (USAGE_MEDIA: el Bluetooth es queda en A2DP), mono, ~200 ms de memòria intermèdia. */
fun mediaTrack(): AudioTrack {
    val sr = AudioEngine.SAMPLE_RATE
    val minOut = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
    return AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(AudioFormat.Builder()
            .setSampleRate(sr)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
        .setBufferSizeInBytes(maxOf(minOut, sr / 10 * 2) * 2)   // ~200 ms: estabilitat
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
}

class WavWriter(private val file: File, private val sampleRate: Int) {
    private val raf = RandomAccessFile(file, "rw").apply { setLength(0); write(ByteArray(44)) }
    private var dataBytes = 0L
    private val bytes = ByteBuffer.allocate(SAMPLE_BUF * 2).order(ByteOrder.LITTLE_ENDIAN)

    fun write(buf: ShortArray, n: Int) {
        var off = 0
        while (off < n) {
            val m = minOf(n - off, SAMPLE_BUF)
            bytes.clear()
            for (i in 0 until m) bytes.putShort(buf[off + i])
            raf.write(bytes.array(), 0, m * 2)
            dataBytes += m * 2
            off += m
        }
    }

    fun close() {
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray()).putInt((36 + dataBytes).toInt()).put("WAVE".toByteArray())
        h.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(sampleRate)
            .putInt(sampleRate * 2).putShort(2).putShort(16)
        h.put("data".toByteArray()).putInt(dataBytes.toInt())
        raf.seek(0)
        raf.write(h.array())
        raf.close()
    }

    private companion object { const val SAMPLE_BUF = 4096 }
}
