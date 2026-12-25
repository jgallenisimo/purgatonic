package cat.cellodrone.proves

/**
 * El drone que sona, per blocs, en estèreo i sense dependre de cap plataforma. Un canvi d'acord, d'afinació,
 * de La o de tipus de so fa una fosa encadenada; en engegar i en aturar, el so entra i s'apaga a poc a poc.
 * El limitador va al final, sobre la suma, i retarda la sortida 5 ms.
 */
class DronePlayer(private val sampleRate: Int) {
    private var sound: Sound? = null
    private var current: DroneVoice? = null
    private val fading = ArrayList<DroneVoice>()
    private var volume = 0.0
    private val limiter = Limiter(sampleRate)
    /** Mostres que encara han de sortir del limitador quan ja no sona cap veu. */
    private var tail = 0

    /** El bloc que ha omplert render(), entre -1 i 1. Es reutilitza. */
    var left = DoubleArray(0); private set
    var right = DoubleArray(0); private set

    var playing = false
        private set

    /** Cert quan ja no queda res per sonar, ni tan sols una fosa. */
    val silent: Boolean get() = current == null && fading.isEmpty() && tail <= 0

    fun setSound(s: Sound) {
        sound = s
        if (playing) attack()
    }

    /** v = guany (vegeu Loudness.gain), no la posició del lliscador. */
    fun setVolume(v: Double) {
        volume = v.coerceIn(0.0, 1.0)
        current?.targetGain = volume
        for (f in fading) f.targetGain = volume
    }

    fun start() {
        if (playing) return
        playing = true
        attack()
    }

    fun stop() {
        if (!playing) return
        playing = false
        release(DroneVoice.RELEASE_S)
    }

    private fun attack() {
        val next = sound ?: return
        val old = current ?: fading.lastOrNull()
        release(DroneVoice.CHANGE_S)
        current = DroneVoice(next, sampleRate, volume, if (old != null) DroneVoice.CHANGE_S else DroneVoice.ATTACK_S, previous = old)
    }

    private fun release(seconds: Double) {
        current?.let { it.release(seconds); fading += it }
        current = null
    }

    /** Omple els primers `frames` valors de left i right. */
    fun render(frames: Int) {
        if (left.size < frames) { left = DoubleArray(frames); right = DoubleArray(frames) }
        left.fill(0.0, 0, frames); right.fill(0.0, 0, frames)
        current?.mix(left, right, frames)
        for (v in fading) v.mix(left, right, frames)
        if (current != null || fading.isNotEmpty()) tail = sampleRate / 100 else tail -= frames
        fading.removeAll { it.silent }
        limiter.process(left, right, frames)
    }
}
