package cat.cellodrone.proves

/**
 * El drone que sona, per blocs i sense dependre de cap plataforma. Un canvi d'acord, d'afinació,
 * de La o d'amplitud fa una fosa encadenada de 50 ms; engegar i aturar també passen per la rampa.
 * El limitador va al final, sobre la suma, i retarda la sortida 5 ms.
 */
class DronePlayer(private val sampleRate: Int) {
    private var partials: List<Partial> = emptyList()
    private var current: DroneVoice? = null
    private val fading = ArrayList<DroneVoice>()
    private var volume = 0.0
    private var mixBuf = DoubleArray(0)
    private val limiter = Limiter(sampleRate)
    /** Mostres que encara han de sortir del limitador quan ja no sona cap veu. */
    private var tail = 0

    var playing = false
        private set

    /** Cert quan ja no queda res per sonar, ni tan sols una fosa. */
    val silent: Boolean get() = current == null && fading.isEmpty() && tail <= 0

    fun setSound(p: List<Partial>) {
        partials = p
        if (playing) { release(); attack() }
    }

    /** v = guany (vegeu Loudness.gain), no la posició del lliscador. */
    fun setVolume(v: Double) {
        volume = v.coerceIn(0.0, 1.0)
        current?.targetGain = volume
    }

    fun start() {
        if (playing) return
        playing = true
        attack()
    }

    fun stop() {
        if (!playing) return
        playing = false
        release()
    }

    private fun attack() {
        current = DroneVoice(partials, sampleRate).also { it.targetGain = volume }
    }

    private fun release() {
        current?.let { it.targetGain = 0.0; fading += it }
        current = null
    }

    /** Omple els primers `frames` valors del bloc que torna, entre -1 i 1. El bloc es reutilitza. */
    fun render(frames: Int): DoubleArray {
        if (mixBuf.size < frames) mixBuf = DoubleArray(frames)
        mixBuf.fill(0.0, 0, frames)
        current?.mix(mixBuf, frames)
        for (v in fading) v.mix(mixBuf, frames)
        if (current != null || fading.isNotEmpty()) tail = sampleRate / 100 else tail -= frames
        fading.removeAll { it.silent }
        limiter.process(mixBuf, 0, frames)
        for (i in 0 until frames) mixBuf[i] = mixBuf[i].coerceIn(-1.0, 1.0)
        return mixBuf
    }
}
