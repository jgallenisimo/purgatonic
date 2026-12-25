package cat.cellodrone.proves

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/**
 * Reprodueix el drone a 48 kHz, estèreo, 16 bits. L'app només fa sonar: no hi ha cap codi que gravi.
 * Un canvi d'acord o de so fa una fosa encadenada, i en aturar el so s'apaga a poc a poc: el fil acaba sol
 * quan ja no queda res per sonar.
 */
class AudioEngine {
    companion object {
        const val SAMPLE_RATE = 48000
        /** Silenci que s'escriu al final, més llarg que la memòria intermèdia, perquè no es talli la cua. */
        const val TAIL_S = 0.5
    }

    private val lock = Any()
    private var thread: Thread? = null
    // Ordres per al fil d'àudio (protegides per lock)
    private var pending: Sound? = null
    private var releasing = false
    @Volatile private var volume = 0.0

    fun setDroneVolume(v: Double) { volume = v }

    /** Fa sonar aquest so; si ja en sona un, l'encadena. */
    fun start(sound: Sound, droneVolume: Double) = synchronized(lock) {
        volume = droneVolume
        pending = sound
        releasing = false
        if (thread == null) thread = Thread({ run() }, "drone").apply { start() }
    }

    fun stop() = synchronized(lock) {
        pending = null
        releasing = true
    }

    private fun run() {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
        val track = mediaTrack()
        val frames = SAMPLE_RATE / 100
        val left = DoubleArray(frames); val right = DoubleArray(frames)
        val out = ShortArray(frames * 2)
        val limiter = Limiter(SAMPLE_RATE)
        var current: DroneVoice? = null
        val fading = ArrayList<DroneVoice>()
        var tail = 0
        track.play()
        try {
            while (true) {
                synchronized(lock) {
                    val next = pending
                    pending = null
                    if (next != null) {
                        val old = current ?: fading.lastOrNull()
                        current?.let { it.release(DroneVoice.CHANGE_S); fading += it }
                        current = DroneVoice(next, SAMPLE_RATE, volume,
                            if (old != null) DroneVoice.CHANGE_S else DroneVoice.ATTACK_S, previous = old)
                    } else if (releasing) {
                        current?.let { it.release(DroneVoice.RELEASE_S); fading += it }
                        current = null
                    }
                    // Mirar si s'ha acabat i plegar ha de ser un sol pas: si no, un start() es podria perdre.
                    if (current == null && fading.isEmpty() && tail <= 0) { thread = null; return }
                }
                java.util.Arrays.fill(left, 0.0); java.util.Arrays.fill(right, 0.0)
                current?.let { it.targetGain = volume; it.mix(left, right, frames) }
                for (v in fading) { v.targetGain = volume; v.mix(left, right, frames) }
                fading.removeAll { it.silent }
                tail = if (current != null || fading.isNotEmpty()) (TAIL_S * SAMPLE_RATE).toInt() else tail - frames
                limiter.process(left, right, frames)
                interleave(left, right, out, frames)
                track.write(out, 0, out.size)
            }
        } finally {
            track.stop()
            track.release()
        }
    }
}

/** Sortida de música (USAGE_MEDIA: el Bluetooth es queda en A2DP), estèreo, ~200 ms de memòria intermèdia. */
fun mediaTrack(): AudioTrack {
    val sr = AudioEngine.SAMPLE_RATE
    val minOut = AudioTrack.getMinBufferSize(sr, AudioFormat.CHANNEL_OUT_STEREO, AudioFormat.ENCODING_PCM_16BIT)
    return AudioTrack.Builder()
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        .setAudioFormat(AudioFormat.Builder()
            .setSampleRate(sr)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).build())
        .setBufferSizeInBytes(maxOf(minOut, sr / 10 * 4) * 2)   // ~200 ms: estabilitat
        .setTransferMode(AudioTrack.MODE_STREAM)
        .build()
}
