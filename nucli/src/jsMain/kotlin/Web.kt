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
}

/** El drone per al fil d'àudio del navegador (AudioWorklet). */
class DroneWeb(sampleRate: Int) {
    private val player = DronePlayer(sampleRate)

    val callat: Boolean get() = player.silent

    fun so(nota: Int, tipus: String, natural: Boolean, la: Double, amplitud: String) {
        val width = Width.entries.first { it.code == amplitud }
        player.setSound(DroneDesign.chordPartials(Chord(nota, Chords.byCode(tipus)), natural, la, width))
    }

    fun volum(v: Double) = player.setVolume(v)
    fun toca() = player.start()
    fun atura() = player.stop()
    fun bloc(mostres: Int): DoubleArray = player.render(mostres)
}
