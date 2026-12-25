@file:OptIn(ExperimentalJsExport::class)
@file:JsExport

package cat.cellodrone.proves

/** Catàleg i noms per a la pantalla web. Els tipus d'acord s'identifiquen pel codi («M», «m7»…). */
object Cataleg {
    val notes: Array<String> = NOTE_NAMES.toTypedArray()
    val tipus: Array<String> = Chords.TYPES.map { it.code }.toTypedArray()
    fun nom(tipus: String): String = Chords.byCode(tipus).spoken
    fun etiqueta(tipus: String): String = chordTypeLabel(Chords.byCode(tipus))
    fun titol(nota: Int, tipus: String): String = Chord(nota, Chords.byCode(tipus)).title()
    /** El nom sencer: «Sol major», «Re setena». */
    fun nomSencer(nota: Int, tipus: String): String = Chord(nota, Chords.byCode(tipus)).label.replaceFirstChar { it.uppercase() }
    val sons: Array<String> = Timbre.entries.map { it.code }.toTypedArray()
    fun nomSo(so: String): String = Timbre.byCode(so).label
    val compassos: Array<String> = Meter.entries.map { it.label }.toTypedArray()
    fun temps(compas: String): Int = Meter.entries.first { it.label == compas }.beats
}

/** El lliscador de volum, en decibels: posició de 0 a 1 → guany. */
object Volum {
    fun guany(posicio: Double): Double = Loudness.gain(posicio)
    fun posicio(guany: Double): Double = Loudness.position(guany)
    /** Volum lineal desat per la web 0.5 o anterior → posició que sona igual. */
    fun migra(lineal: Double): Double = Loudness.migrate(lineal)
}

/** El drone per al fil d'àudio del navegador (AudioWorklet). */
class DroneWeb(sampleRate: Int) {
    private val player = DronePlayer(sampleRate)

    val callat: Boolean get() = player.silent

    fun so(nota: Int, tipus: String, natural: Boolean, la: Double, timbre: String) {
        player.setSound(DroneDesign.sound(Chord(nota, Chords.byCode(tipus)), natural, la, Timbre.byCode(timbre)))
    }

    fun volum(v: Double) = player.setVolume(v)
    fun toca() = player.start()
    fun atura() = player.stop()
    /** Calcula el bloc següent, que queda a esquerra i dreta. */
    fun bloc(mostres: Int) = player.render(mostres)
    val esquerra: DoubleArray get() = player.left
    val dreta: DoubleArray get() = player.right
}

/** Una seqüència programada, o només el metrònom si no s'hi afegeix cap pas, per al fil d'àudio. */
class SequenciaWeb(
    private val sampleRate: Int, private val natural: Boolean, private val la: Double, timbre: String,
    private val compas: String, private val entrada: Int, private val bucle: Boolean, private val clic: Boolean,
) {
    private val timbre = Timbre.byCode(timbre)
    private val steps = ArrayList<Step>()
    private val player by lazy {
        SequencePlayer(
            sampleRate, Timeline(steps, Meter.entries.first { it.label == compas }, entrada, bucle),
            steps.map { s -> s.type?.let { DroneDesign.sound(Chord(s.root, it), natural, la, this.timbre) } }, clic,
        )
    }

    /** Afegeix un pas, abans de començar. tipus = null és silenci. */
    fun afegeix(nota: Int, tipus: String?, temps: Int) { steps += Step(nota, tipus?.let { Chords.byCode(it) }, temps) }

    fun tempo(v: Double) { player.tempo = v }
    fun volums(acords: Double, clic: Double) { player.chordVolume = acords; player.clickVolume = clic }
    fun atura() = player.stop()
    /** Calcula el bloc següent, que queda a esquerra i dreta. */
    fun bloc(mostres: Int) = player.render(mostres)
    val esquerra: DoubleArray get() = player.left
    val dreta: DoubleArray get() = player.right

    val acabat: Boolean get() = player.finished
    /** Temps des del principi, comptant l'entrada; -1 abans de començar. */
    val batec: Int get() = player.beat
    val pas: Int get() = player.step
    val aEntrada: Boolean get() = player.timeline.inCountIn(player.beat)
    /** Compàs (des d'1) i temps dins del compàs (des d'1). */
    val numCompas: Int get() = player.timeline.barAndBeat(player.beat).first
    val numTemps: Int get() = player.timeline.barAndBeat(player.beat).second + 1
}
