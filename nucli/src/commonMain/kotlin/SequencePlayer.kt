package cat.cellodrone.proves

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin

/**
 * Toca una seqüència programada (o només el clic, com a metrònom) amb precisió de mostra, per blocs
 * i sense dependre de cap plataforma. El tempo es pot canviar mentre sona, sense salts.
 * Cada canvi d'acord fa una fosa encadenada, més curta si l'acord dura poc; l'afinació no depèn del tempo.
 *
 * sounds[i] = so del pas i (null = silenci).
 */
class SequencePlayer(
    private val sampleRate: Int,
    val timeline: Timeline,
    private val sounds: List<Sound?>,
    private val clickOn: Boolean,
) {
    private companion object {
        const val END_S = 0.6
        /** En aturar-la a mig sonar s'apaga de pressa. */
        const val STOP_S = 0.1
    }

    var tempo = 80.0
    /** Guanys (vegeu Loudness.gain), no posicions del lliscador. */
    var chordVolume = 0.0
        set(v) { field = v; current?.targetGain = v }
    var clickVolume = 0.0

    /** Temps i pas que sonen ara; -1 si encara no ha començat (o, el pas, si no en sona cap). */
    var beat = -1; private set
    var step = -1; private set
    /** Cert quan ha arribat al final (o s'ha aturat) i ja no queda res per sonar. */
    val finished: Boolean get() = ending && tail <= 0

    private var pos = 0.0                         // posició en temps (pot ser fraccionària)
    private var ending = false
    private var tail = 0
    private var current: DroneVoice? = null
    private val fading = ArrayList<DroneVoice>()
    private var click: DoubleArray? = null
    private var clickIdx = 0
    private val limiter = Limiter(sampleRate)

    /** El bloc que ha omplert render(), entre -1 i 1. Es reutilitza. */
    var left = DoubleArray(0); private set
    var right = DoubleArray(0); private set

    private val clickAccent = clickWave(1760.0, 1.0)
    private val clickSecondary = clickWave(1320.0, 0.75)
    private val clickNormal = clickWave(1100.0, 0.6)

    fun stop() = end(STOP_S)

    private fun end(seconds: Double) {
        if (ending) return
        release(seconds)
        step = -1
        ending = true
        tail = ((seconds + 0.15) * sampleRate).toInt()
    }

    /** Omple els primers `frames` valors de left i right. */
    fun render(frames: Int) {
        if (left.size < frames) { left = DoubleArray(frames); right = DoubleArray(frames) }
        left.fill(0.0, 0, frames); right.fill(0.0, 0, frames)
        var seg = 0                               // els acords es mesclen per trossos: cada canvi cau a la mostra exacta
        fun flush(upTo: Int) {
            if (upTo <= seg) return
            current?.mix(left, right, upTo - seg, seg)
            for (v in fading) v.mix(left, right, upTo - seg, seg)
            seg = upTo
        }
        for (i in 0 until frames) {
            if (!ending) {
                val b = floor(pos).toInt()
                if (b != beat) {
                    flush(i)
                    if (timeline.finished(b)) end(END_S) else startBeat(b)
                }
                pos += tempo / 60.0 / sampleRate
            }
            click?.let { c ->
                val x = c[clickIdx] * clickVolume
                left[i] += x; right[i] += x
                if (++clickIdx >= c.size) click = null
            }
        }
        flush(frames)
        if (ending) tail -= frames
        fading.removeAll { it.silent }
        limiter.process(left, right, frames)
    }

    private fun startBeat(b: Int) {
        val s = timeline.stepAt(b)
        // Cada pas nou torna a atacar l'acord, encara que sigui el mateix (bucle d'un sol acord).
        if (s != step || (s >= 0 && timeline.isStepStart(b))) {
            // El 15 % del que dura l'acord, entre 0,05 i 0,3 s, perquè els acords curts caiguin a temps.
            val fade = (0.15 * timeline.stepBeats(s) * 60.0 / tempo).coerceIn(0.05, DroneVoice.CHANGE_S)
            release(fade)
            current = (if (s >= 0) sounds[s] else null)?.let { DroneVoice(it, sampleRate, chordVolume, fade, seed = s.toLong() + 1) }
        }
        step = s
        if (clickOn || timeline.inCountIn(b)) {
            click = when (timeline.accent(b)) { 2 -> clickAccent; 1 -> clickSecondary; else -> clickNormal }
            clickIdx = 0
        }
        beat = b
    }

    private fun release(seconds: Double) {
        current?.let { it.release(seconds); fading += it }
        current = null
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
