package cat.cellodrone.proves

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack

/** Reprodueix el drone a 48 kHz, mono, 16 bits. L'app només fa sonar: no hi ha cap codi que gravi. */
class AudioEngine {
    companion object {
        const val SAMPLE_RATE = 48000
    }

    @Volatile private var running = false
    private var playThread: Thread? = null
    private var voice: DroneVoice? = null

    fun setDroneVolume(v: Double) {
        voice?.targetGain = v
    }

    fun start(partials: List<Partial>, droneVolume: Double) {
        check(!running)
        running = true
        val v = DroneVoice(partials, SAMPLE_RATE).also { it.targetGain = droneVolume }
        voice = v
        playThread = Thread({
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
            val track = mediaTrack()
            val block = ShortArray(SAMPLE_RATE / 100)
            track.play()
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

    fun stop() {
        running = false
        playThread?.join(2000)
        playThread = null
        voice = null
    }
}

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
