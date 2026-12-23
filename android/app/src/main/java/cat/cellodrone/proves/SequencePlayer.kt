package cat.cellodrone.proves

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/**
 * Toca un acompanyament (o només el clic, com a metrònom) amb precisió de mostra.
 * El tempo es pot canviar mentre sona: s'aplica al temps següent sense salts.
 * Cada canvi d'acord fa una fosa encadenada de 50 ms (sense clics); l'afinació no depèn del tempo.
 */
class SequencePlayer(private val sampleRate: Int = AudioEngine.SAMPLE_RATE) {
    @Volatile var tempo = 80.0
    @Volatile var chordVolume = 0.6
        set(v) { field = v; current?.targetGain = v }
    @Volatile var clickVolume = 0.6

    /** Estat per a la pantalla. */
    @Volatile var beat = -1L; private set
    @Volatile var step = -1; private set
    @Volatile var finished = false; private set

    @Volatile private var running = false
    private var thread: Thread? = null
    private var current: DroneVoice? = null

    private val clickAccent = clickWave(1760.0, 1.0)
    private val clickSecondary = clickWave(1320.0, 0.75)
    private val clickNormal = clickWave(1100.0, 0.6)

    /** partials[i] = parcials del pas i (null = silenci). */
    fun start(timeline: Timeline, partials: List<List<Partial>?>, clickOn: Boolean) {
        check(!running)
        running = true
        finished = false
        beat = -1
        step = -1
        thread = Thread({ run(timeline, partials, clickOn) }, "acompanyament").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        thread?.join(2000)
        thread = null
    }

    private fun run(tl: Timeline, partials: List<List<Partial>?>, clickOn: Boolean) {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
        val track = mediaTrack()
        val block = sampleRate / 100
        val mix = DoubleArray(block)
        val limiter = Limiter(sampleRate)
        val out = ShortArray(block)
        val fading = ArrayList<DroneVoice>()
        var pos = 0.0                     // posició en temps (pot ser fraccionària)
        var lastBeat = -1L
        var click: DoubleArray? = null
        var clickIdx = 0
        var endFrames = -1                // compte enrere en acabar (deixa sonar la fosa)
        current = null
        track.play()
        try {
            while (running) {
                java.util.Arrays.fill(mix, 0.0)
                var seg = 0                   // els acords es mesclen per trossos: cada canvi cau a la mostra exacta
                fun flush(upTo: Int) {
                    if (upTo <= seg) return
                    current?.mix(mix, upTo - seg, seg)
                    for (v in fading) v.mix(mix, upTo - seg, seg)
                    seg = upTo
                }
                for (i in 0 until block) {
                    val b = floor(pos).toLong()
                    if (b != lastBeat) {
                        lastBeat = b
                        flush(i)
                        if (tl.finished(b)) {
                            if (endFrames < 0) { current?.let { it.targetGain = 0.0; fading += it }; current = null; endFrames = sampleRate / 5 }
                        } else {
                            val s = tl.stepAt(b)
                            // Cada pas nou torna a atacar l'acord, encara que sigui el mateix (bucle d'un sol acord).
                            if (s != step || (s >= 0 && tl.isStepStart(b))) switchTo(s, partials, fading)
                            step = s
                            if (clickOn || tl.inCountIn(b)) {
                                click = when (tl.accent(b)) { 2 -> clickAccent; 1 -> clickSecondary; else -> clickNormal }
                                clickIdx = 0
                            }
                            beat = b
                        }
                    }
                    click?.let { c ->
                        mix[i] += c[clickIdx] * clickVolume
                        if (++clickIdx >= c.size) click = null
                    }
                    pos += tempo / 60.0 / sampleRate
                }
                flush(block)
                fading.removeAll { it.silent }
                limiter.process(mix, 0, block)
                for (i in 0 until block) out[i] = (mix[i].coerceIn(-1.0, 1.0) * 32767).toInt().toShort()
                track.write(out, 0, block)
                if (endFrames >= 0) {
                    endFrames -= block
                    if (endFrames <= 0) { finished = true; step = -1; break }
                }
            }
        } finally {
            track.stop()
            track.release()
            current = null
        }
    }

    private fun switchTo(s: Int, partials: List<List<Partial>?>, fading: MutableList<DroneVoice>) {
        current?.let { it.targetGain = 0.0; fading += it }
        val p = if (s >= 0) partials[s] else null
        current = p?.let { DroneVoice(it, sampleRate, seed = s.toLong() + 1).also { v -> v.targetGain = chordVolume } }
    }

    /** Clic curt: atac d'1 ms i caiguda exponencial (~8 ms), 40 ms en total. */
    private fun clickWave(freq: Double, level: Double): DoubleArray {
        val n = sampleRate / 25
        return DoubleArray(n) { i ->
            val t = i.toDouble() / sampleRate
            val env = minOf(1.0, t / 0.001) * exp(-t / 0.008)
            0.5 * level * env * sin(2 * PI * freq * t)
        }
    }
}
