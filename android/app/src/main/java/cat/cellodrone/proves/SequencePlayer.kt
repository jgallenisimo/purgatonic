package cat.cellodrone.proves

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/**
 * Toca un acompanyament (o només el clic, com a metrònom) amb precisió de mostra.
 * El tempo es pot canviar mentre sona: s'aplica al temps següent sense salts.
 * Cada canvi d'acord fa una fosa encadenada (sense clics), més curta si l'acord dura poc; l'afinació no depèn del tempo.
 */
class SequencePlayer(private val sampleRate: Int = AudioEngine.SAMPLE_RATE) {
    private companion object { const val END_S = 0.6 }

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

    /** sounds[i] = so del pas i (null = silenci). */
    fun start(timeline: Timeline, sounds: List<Sound?>, clickOn: Boolean) {
        check(!running)
        running = true
        finished = false
        beat = -1
        step = -1
        thread = Thread({ run(timeline, sounds, clickOn) }, "acompanyament").apply {
            priority = Thread.MAX_PRIORITY
            start()
        }
    }

    fun stop() {
        running = false
        thread?.join(2000)
        thread = null
    }

    private fun run(tl: Timeline, sounds: List<Sound?>, clickOn: Boolean) {
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_URGENT_AUDIO)
        val track = mediaTrack()
        val block = sampleRate / 100
        val left = DoubleArray(block); val right = DoubleArray(block)
        val limiter = Limiter(sampleRate)
        val out = ShortArray(block * 2)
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
                java.util.Arrays.fill(left, 0.0); java.util.Arrays.fill(right, 0.0)
                var seg = 0                   // els acords es mesclen per trossos: cada canvi cau a la mostra exacta
                fun flush(upTo: Int) {
                    if (upTo <= seg) return
                    current?.mix(left, right, upTo - seg, seg)
                    for (v in fading) v.mix(left, right, upTo - seg, seg)
                    seg = upTo
                }
                for (i in 0 until block) {
                    val b = floor(pos).toLong()
                    if (b != lastBeat) {
                        lastBeat = b
                        flush(i)
                        if (tl.finished(b)) {
                            if (endFrames < 0) { current?.let { it.release(END_S); fading += it }; current = null; endFrames = (sampleRate * (END_S + 0.25)).toInt() }
                        } else {
                            val s = tl.stepAt(b)
                            // Cada pas nou torna a atacar l'acord, encara que sigui el mateix (bucle d'un sol acord).
                            if (s != step || (s >= 0 && tl.isStepStart(b))) switchTo(s, sounds, fade(tl.stepBeats(s)), fading)
                            step = s
                            if (clickOn || tl.inCountIn(b)) {
                                click = when (tl.accent(b)) { 2 -> clickAccent; 1 -> clickSecondary; else -> clickNormal }
                                clickIdx = 0
                            }
                            beat = b
                        }
                    }
                    click?.let { c ->
                        val x = c[clickIdx] * clickVolume
                        left[i] += x; right[i] += x
                        if (++clickIdx >= c.size) click = null
                    }
                    pos += tempo / 60.0 / sampleRate
                }
                flush(block)
                fading.removeAll { it.silent }
                limiter.process(left, right, block)
                interleave(left, right, out, block)
                track.write(out, 0, out.size)
                if (endFrames >= 0) {
                    endFrames -= block
                    if (endFrames <= 0) { finished = true; step = -1; break }
                }
            }
        } finally {
            if (!finished) { track.setVolume(0f); Thread.sleep(60) }     // aturat a mig sonar: s'abaixa de pressa, sense clic
            track.stop()
            track.release()
            current = null
        }
    }

    /** Segons de la fosa: el 15 % del que dura l'acord, entre 0,05 i 0,3 s, perquè els acords curts caiguin a temps. */
    private fun fade(beats: Int) = (0.15 * beats * 60.0 / tempo).coerceIn(0.05, DroneVoice.CHANGE_S)

    private fun switchTo(s: Int, sounds: List<Sound?>, seconds: Double, fading: MutableList<DroneVoice>) {
        current?.let { it.release(seconds); fading += it }
        current = (if (s >= 0) sounds[s] else null)?.let { DroneVoice(it, sampleRate, chordVolume, seconds, seed = s.toLong() + 1) }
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
