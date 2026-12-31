package cat.cellodrone.proves

import android.app.AlertDialog
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowToast
import java.io.File

/** Obrir un fitxer rebut: es pregunta abans de desar, i els fitxers exagerats es rebutgen. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ImportFlowTest {
    private val app get() = org.robolectric.RuntimeEnvironment.getApplication()
    private fun programmed() = AccompanimentStore(File(app.filesDir, "acompanyaments.json")).load()
    private fun manual() = SessionStore(File(app.filesDir, "sessions.json")).load()

    private fun open(text: String): ProgramatActivity {
        ShadowAlertDialog.reset(); ShadowToast.reset()
        val uri = Uri.parse("content://prova/${text.hashCode()}")
        shadowOf(app.contentResolver).registerInputStream(uri, text.byteInputStream())
        return Robolectric.buildActivity(ProgramatActivity::class.java,
            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/json")).setup().get()
    }
    /** Sense les seqüències d'exemple, que s'afegeixen la primera vegada. */
    @org.junit.Before fun empty() {
        Drone.init(app); Examples.install(app, true, 442.0)
        AccompanimentStore(File(app.filesDir, "acompanyaments.json")).save(emptyList()); SessionStore(File(app.filesDir, "sessions.json")).save(emptyList())
    }
    private fun dialog() = ShadowAlertDialog.getLatestAlertDialog()
    private fun press(which: Int) { (dialog() as AlertDialog).getButton(which).performClick(); ShadowLooper.idleMainLooper() }
    private fun steps(n: Int) = MutableList(n) { Step(0, Chords.byCode("M"), 1) }

    @Test fun programmedAsksFirst() {
        val text = AccompanimentFile.encode(Accompaniment(name = "Bach", steps = steps(3)))
        open(text)
        assertEquals("Vols importar aquesta seqüència?", shadowOf(dialog()).title.toString())
        assertEquals(0, programmed().size)
        press(DialogInterface.BUTTON_NEGATIVE); assertEquals(0, programmed().size)
        open(text); press(DialogInterface.BUTTON_POSITIVE)
        assertEquals(listOf("Bach"), programmed().map { it.name })
        open(text); press(DialogInterface.BUTTON_POSITIVE)
        assertEquals(listOf("Bach (2)", "Bach"), programmed().map { it.name })
    }

    @Test fun manualGoesToManual() {
        val a = open(SessionFile.encode(Session("Minuet", mutableListOf(Chord(7, Chords.byCode("M"))))))
        assertEquals(0, manual().size)
        press(DialogInterface.BUTTON_POSITIVE)
        assertEquals("Minuet", manual().single().name)
        assertTrue(a.isFinishing)
        assertEquals(SessionActivity::class.java.name, shadowOf(a).nextStartedActivity.component!!.className)
    }

    @Test fun exaggeratedFilesAreRejected() {
        open(AccompanimentFile.encode(Accompaniment(name = "x", steps = steps(201))))
        assertNull(dialog()); assertTrue(ShadowToast.getTextOfLatestToast().contains("massa acords"))
        open(AccompanimentFile.encode(Accompaniment(name = "x", steps = steps(20000))))
        assertNull(dialog()); assertTrue(ShadowToast.getTextOfLatestToast().contains("massa gran"))
        assertEquals(0, programmed().size)
    }

    /** Els fitxers que fa la web s'obren igual (PURGATONIC_WEB = carpeta amb web-manual.json i web-programat.json). */
    @Test fun filesFromTheWeb() {
        val dir = System.getenv("PURGATONIC_WEB") ?: return
        assertNotNull(SessionFile.decode(File(dir, "web-manual.json").readText()))
        assertNotNull(AccompanimentFile.decode(File(dir, "web-programat.json").readText()))
        File(dir, "app-programat.json").writeText(AccompanimentFile.encode(Accompaniment(name = "De l'app", steps = steps(3))))
        File(dir, "app-manual.json").writeText(SessionFile.encode(Session("De l'app", mutableListOf(Chord(7, Chords.byCode("buit"))))))
    }
}
