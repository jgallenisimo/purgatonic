package cat.cellodrone.proves

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Fa captures de les pantalles (clar i fosc) a build/captures/, per revisar-les sense mòbil. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class CapturesTest {
    private val out = File(System.getProperty("user.dir"), "build/captures").apply { mkdirs() }

    private fun shoot(a: Activity, name: String, h: Int = 2673) {
        val root: View = a.window.decorView
        root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
        root.layout(0, 0, 1233, h)
        val bmp = Bitmap.createBitmap(1233, h, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun sessions(a: Activity) {
        sessionStore(a).save(listOf(Session("Minuet en sol major", mutableListOf(
            Chord(7, Chords.byCode("M")), Chord(2, Chords.byCode("7")), Chord(4, Chords.byCode("m")),
            Chord(0, Chords.byCode("M")), Chord(9, Chords.byCode("m")), Chord(7, Chords.byCode("buit")))),
            Session("Escales en re", mutableListOf(Chord(2, Chords.byCode("nota")), Chord(2, Chords.byCode("buit")))))
        )
    }

    private fun all(suffix: String) {
        val main = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        sessions(main)
        Drone.select(Chord(2, Chords.byCode("m"))); Drone.setTuning(true); Drone.setA4(442.0)
        shoot(main, "tocar$suffix")
        shoot(Robolectric.buildActivity(SessionsActivity::class.java).setup().get(), "sessions$suffix")
        val s = Robolectric.buildActivity(SessionActivity::class.java,
            Intent(main, SessionActivity::class.java).putExtra("sessio", 0)).setup().get()
        shoot(s, "sessio$suffix")
        shoot(Robolectric.buildActivity(SettingsActivity::class.java).setup().get(), "ajustos$suffix")
        shoot(Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get(), "programat$suffix", 5200)
    }

    /** Les seqüències d'exemple, tal com les troba algú que instal·la l'app per primera vegada. */
    @Test fun exemples() {
        val main = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Examples.install(main, true, 442.0, Width.WIDE)
        shoot(Robolectric.buildActivity(SessionsActivity::class.java).setup().get(), "exemples-manual")
        val store = AccompanimentStore(File(main.filesDir, "acompanyaments.json"))
        Examples.ALL.indices.forEach { i ->
            val list = store.load(); list.add(0, list.removeAt(list.indexOfFirst { it.name == Examples.ALL[i].name })); store.save(list)
            shoot(Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get(), "exemples-programat-$i", 5200)
        }
        // El diàleg «Obre una seqüència»
        val acc = Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get()
        fun find(v: View): android.widget.Button? = when (v) {
            is android.widget.Button -> v.takeIf { it.text.startsWith("Obre") }
            is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it)) }
            else -> null
        }
        find(acc.window.decorView)!!.performClick()
        val d = org.robolectric.shadows.ShadowDialog.getLatestDialog()
        val v = d.window!!.decorView
        v.measure(View.MeasureSpec.makeMeasureSpec(1100, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        v.layout(0, 0, 1100, v.measuredHeight)
        val bmp = Bitmap.createBitmap(1100, v.measuredHeight, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
        File(out, "exemples-obre.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun clar() = all("-clar")

    @Config(qualifiers = "+night")
    @Test fun fosc() = all("-fosc")

    /** Lletra del sistema més gran (130 %), per veure si algun text es parteix. */
    @Test fun lletraGran() { org.robolectric.RuntimeEnvironment.setFontScale(1.3f); all("-gran") }
}
