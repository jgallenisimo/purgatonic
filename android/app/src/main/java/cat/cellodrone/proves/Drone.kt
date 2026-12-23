package cat.cellodrone.proves

import android.content.Context
import android.media.AudioManager
import android.os.Handler
import android.os.Looper

/**
 * El drone de tota l'app: què sona, com sona i si sona. Les pantalles Tocar, Sessions i Ajustos
 * en comparteixen un de sol, de manera que l'acord no s'atura en canviar de pantalla.
 * Els ajustos (afinació, amplitud, La, volum) es guarden i es recuperen en obrir l'app.
 */
object Drone {
    private lateinit var app: Context
    lateinit var engine: AudioEngine
        private set
    val prefs get() = app.getSharedPreferences("ajustos", Context.MODE_PRIVATE)
    private val main = Handler(Looper.getMainLooper())

    var chord = Chord(0, Chords.byCode("M"))
        private set
    /** Per defecte (Jordi, 23-12-2026): afinació NATURAL i La 442. El que ja s'hagi triat es respecta. */
    const val DEFAULT_NATURAL = true
    const val DEFAULT_A4 = 442.0

    var natural = DEFAULT_NATURAL
        private set
    var width = Width.WIDE
        private set
    var a4 = DEFAULT_A4
        private set
    /** Posició del lliscador de volum, de 0 a 1 (en decibels: vegeu Loudness). */
    var volume = 0.8
        private set
    var playing = false
        private set
    /** El drone calla sense deixar d'estar «en marxa». */
    private var muted = false

    private val listeners = mutableSetOf<() -> Unit>()

    fun init(c: Context) {
        if (::app.isInitialized) return
        app = c.applicationContext
        engine = AudioEngine(app.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
        val p = prefs
        natural = p.getBoolean("natural", DEFAULT_NATURAL)
        width = Width.entries.firstOrNull { it.code == p.getString("amplitud", null) } ?: Width.WIDE
        a4 = p.getFloat("la", DEFAULT_A4.toFloat()).toDouble()
        // «volum_pos» = posició del lliscador (en dB, Loudness). El «volum» antic era lineal: es converteix
        // perquè la primera vegada soni igual que abans.
        volume = if (p.contains("volum_pos")) p.getFloat("volum_pos", 0.8f).toDouble()
            else Loudness.migrate(p.getFloat("volum", 0.6f).toDouble()).also { p.edit().putFloat("volum_pos", it.toFloat()).apply() }
        val type = Chords.TYPES.firstOrNull { it.code == p.getString("tipus", null) } ?: Chords.byCode("M")
        chord = Chord(p.getInt("nota", 0).coerceIn(0, 11), type)
        // Les ordres de veu ja no hi són (Jordi, 23-12-2026): s'esborra el model de veu baixat (~70 MB).
        val model = java.io.File(app.filesDir, "model-ca")
        if (model.exists()) Thread { model.deleteRecursively() }.start()
    }

    fun listen(l: () -> Unit) { listeners += l }
    fun unlisten(l: () -> Unit) { listeners -= l }
    private fun changed() = main.post { listeners.toList().forEach { it() } }

    fun partials() = DroneDesign.chordPartials(chord, natural, a4, width)

    private fun restart() {
        if (!playing) return
        engine.stop()
        engine.start(null, partials(), if (muted) 0.0 else Loudness.gain(volume))
    }

    /** Fa sonar aquest acord (si no sonava, comença). */
    fun play(c: Chord) {
        chord = c
        prefs.edit().putInt("nota", c.root).putString("tipus", c.type.code).apply()
        if (playing) restart() else start()
        changed()
    }

    /** Canvia l'acord triat sense fer-lo sonar si estava aturat. */
    fun select(c: Chord) {
        chord = c
        prefs.edit().putInt("nota", c.root).putString("tipus", c.type.code).apply()
        restart(); changed()
    }

    fun start() {
        if (playing) return
        playing = true
        engine.start(null, partials(), if (muted) 0.0 else Loudness.gain(volume))
        changed()
    }

    fun stop() {
        if (!playing) return
        playing = false
        engine.stop()
        changed()
    }

    fun toggle() = if (playing) stop() else start()

    fun setTuning(n: Boolean) {
        if (n == natural) return
        natural = n; prefs.edit().putBoolean("natural", n).apply(); restart(); changed()
    }

    fun setWidth(w: Width) {
        if (w == width) return
        width = w; prefs.edit().putString("amplitud", w.code).apply(); restart(); changed()
    }

    fun setA4(v: Double) {
        if (v == a4) return
        a4 = v; prefs.edit().putFloat("la", v.toFloat()).apply(); restart(); changed()
    }

    fun setVolume(v: Double) {
        volume = v.coerceIn(0.0, 1.0)
        prefs.edit().putFloat("volum_pos", volume.toFloat()).apply()
        if (!muted) engine.setDroneVolume(Loudness.gain(volume))
        changed()
    }

    fun mute(on: Boolean) {
        muted = on
        engine.setDroneVolume(if (on) 0.0 else Loudness.gain(volume))
    }

    /** Línia curta per sota de l'acord: «NATURAL · La 442 Hz · Ample». */
    fun summary() = "${if (natural) "NATURAL" else "TEMPERADA"} · La ${a4.toInt()} Hz · ${if (width == Width.WIDE) "Ample" else "Estret"}"
}

/** Nom de l'acord per a la pantalla, amb majúscula inicial: «Re menor», «Sol», «Do setena». */
fun Chord.title(): String {
    val name = if (type.code == "nota") NOTE_NAMES[root] else label
    return name.replaceFirstChar { it.uppercase() }
}

/**
 * Xifrat per a la targeta de Tocar (Jordi, 23-12-2026): nota + xifrat del PDF d'afinació («Sol M», «Re m7»,
 * «Si♭ 7(b5)»); la quinta buida és «5» i la nota sola va sense xifrat.
 */
fun Chord.symbol(): String {
    val note = NOTE_NAMES[root].replaceFirstChar { it.uppercase() }
    return when (type.code) {
        "nota" -> note
        "buit" -> "$note 5"
        else -> "$note ${type.code}"
    }
}
