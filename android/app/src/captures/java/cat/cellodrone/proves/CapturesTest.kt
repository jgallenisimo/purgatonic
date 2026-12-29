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
        Drone.select(Chord(2, Chords.byCode("m"))); Drone.setTuning(true); Drone.setA4(442.0); Drone.setTimbre(Timbre.WARM)
        shoot(main, "tocar$suffix")
        shoot(Robolectric.buildActivity(SessionsActivity::class.java).setup().get(), "sessions$suffix")
        val s = Robolectric.buildActivity(SessionActivity::class.java,
            Intent(main, SessionActivity::class.java).putExtra("sessio", 0)).setup().get()
        shoot(s, "sessio$suffix")
        Drone.setTuning(false); org.robolectric.shadows.ShadowLooper.idleMainLooper(); shoot(s, "sessio-temperada$suffix"); Drone.setTuning(true)
        shoot(Robolectric.buildActivity(SettingsActivity::class.java).setup().get(), "ajustos$suffix")
        shoot(Robolectric.buildActivity(ProgramatActivity::class.java).setup().get(), "programat-llista$suffix")
        shoot(Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get(), "programat$suffix", 5200)
    }

    /** Les seqüències d'exemple, tal com les troba algú que instal·la l'app per primera vegada. */
    @Test fun exemples() {
        val main = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        Examples.install(main, true, 442.0)
        shoot(Robolectric.buildActivity(SessionsActivity::class.java).setup().get(), "exemples-manual")
        val store = AccompanimentStore(File(main.filesDir, "acompanyaments.json"))
        Examples.ALL.indices.forEach { i ->
            val list = store.load(); list.add(0, list.removeAt(list.indexOfFirst { it.name == Examples.ALL[i].name })); store.save(list)
            shoot(Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get(), "exemples-programat-$i", 5200)
        }
        shoot(Robolectric.buildActivity(ProgramatActivity::class.java).setup().get(), "exemples-llista")
    }

    /** L'avís de versió nova a Lliure (com si a GitHub n'hi hagués una de més nova). */
    @Test fun versioNova() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        app.getSharedPreferences("ajustos", 0).edit().putString("versio_nova", "9.9")
            .putLong("versio_nova_mirada", System.currentTimeMillis()).commit()
        shoot(Robolectric.buildActivity(MainActivity::class.java).setup().get(), "versio-nova")
    }

    /** L'afinador amb una lectura de sol +1,6 i l'objectiu «sol +2» de Do M. */
    @Test fun afinador() = afinadorAmb("afinador")

    @Test fun afinadorGran() { org.robolectric.RuntimeEnvironment.setFontScale(1.3f); afinadorAmb("afinador-gran") }

    private fun afinadorAmb(name: String) {
        val t = Robolectric.buildActivity(TunerActivity::class.java).setup().get()
        fun find(v: View, txt: String): android.widget.Button? = when (v) {
            is android.widget.Button -> v.takeIf { it.text == txt }
            is android.view.ViewGroup -> (0 until v.childCount).firstNotNullOfOrNull { find(v.getChildAt(it), txt) }
            else -> null
        }
        find(t.window.decorView, "sol\n+2")!!.performClick()
        val onHz = TunerActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        val hz = 442.0 * Math.pow(2.0, (-2 * 100 + 1.6) / 1200)        // sol4 a +1,6 cents amb La 442
        repeat(5) { onHz.invoke(t, hz) }
        shoot(t, name)
    }

    /** Repte activat, amb 4,2 s seguits de do4 i un rècord desat. */
    @Test fun afinadorRepte() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = app.getSharedPreferences("ajustos", 0)
        Records.save(prefs, listOf(Record(12_300, "do3", "0", 0)))
        prefs.edit().putBoolean("afinador_repte", true).commit()
        val t = Robolectric.buildActivity(TunerActivity::class.java).setup().get()
        val onHz = TunerActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        val hz = 442.0 * Math.pow(2.0, (-9 * 100 + 0.2) / 1200)        // do4 a +0,2 cents
        repeat(5) { onHz.invoke(t, hz) }
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(4200))
        onHz.invoke(t, hz)
        shoot(t, "afinador-repte")
        // Acaba la marca (4,2 s > 12,3 s? no: entra 2a del rànquing) → globus normal; després un rècord → globus daurat.
        val streak = TunerActivity::class.java.getDeclaredMethod("streak", Boolean::class.javaPrimitiveType, String::class.java).apply { isAccessible = true }
        streak.invoke(t, false, null)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS)
        shoot(t, "afinador-globus")
        repeat(3) { onHz.invoke(t, hz) }
        org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(15_600))
        onHz.invoke(t, hz)
        streak.invoke(t, false, null)
        org.robolectric.shadows.ShadowLooper.idleMainLooper(300, java.util.concurrent.TimeUnit.MILLISECONDS)
        shoot(t, "afinador-globus-record")
        // Rànquing amb unes quantes marques
        var list = Records.load(prefs)
        listOf(9_800L to "sol3", 7_400L to "re3", 6_100L to "sol3", 5_200L to "la3", 3_300L to "re3", 2_100L to "sol3", 1_800L to "la3")
            .forEachIndexed { i, (ms, n) -> list = Records.insert(list, Record(ms, n, if (i == 3) "+2" else "0", 1_767_000_000_000L + i * 3_600_000L)).list }
        val v = RankingView.build(t, list) { _, _ -> }
        val d = t.resources.displayMetrics.density
        val w = (340 * d).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val inner = (v as android.view.ViewGroup).getChildAt(0)
        inner.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        inner.layout(0, 0, w, inner.measuredHeight)
        val bmp = Bitmap.createBitmap(w, inner.measuredHeight, Bitmap.Config.ARGB_8888)
        Canvas(bmp).apply { drawColor(t.getColor(R.color.celmat_window)); inner.draw(this) }
        File(out, "afinador-ranquing.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        File(out, "targeta-record.png").writeBytes(ShareCard.png(t, Records.top(list)[0], "el meu rècord"))
        File(out, "targeta-2a.png").writeBytes(ShareCard.png(t, Record(5_200, "la3", "+2", 1_767_000_000_000L), "2n del meu rànquing"))
        // El QR de la imatge final s'ha de poder llegir i ha de dur a la pàgina de baixada.
        val card = ShareCard.render(t, Records.top(list)[0], "el meu rècord")
        val px = IntArray(card.width * card.height).also { card.getPixels(it, 0, card.width, 0, 0, card.width, card.height) }
        val read = com.google.zxing.qrcode.QRCodeReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(
            com.google.zxing.RGBLuminanceSource(card.width, card.height, px))))
        check(read.text == ShareCard.DOWNLOAD) { read.text }
        // També en mode fosc el remolí ha de ser fosc
        val night = t.createConfigurationContext(android.content.res.Configuration(t.resources.configuration).apply {
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or android.content.res.Configuration.UI_MODE_NIGHT_YES })
        check(night.getColor(R.color.icona_tinta) == 0xFFF4F2F0.toInt())   // el cas del mòbil de Jordi
        File(out, "targeta-fosc.png").writeBytes(ShareCard.png(night, Records.top(list)[0], "el meu rècord"))
    }

    @Test fun clar() = all("-clar")

    @Config(qualifiers = "+night")
    @Test fun fosc() = all("-fosc")

    /** Programat com al mòbil de Jordi (uns 357 dp d'ample, lletra gran), parat i tocant. */
    private fun programmed(suffix: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.2f)
        val main = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        AccompanimentStore(File(main.filesDir, "acompanyaments.json")).save(listOf(Accompaniment(name = "Bach · Preludi de la Suite 1", tempo = 66,
            natural = true, a4 = 442.0, steps = mutableListOf(Step(7, Chords.byCode("M"), 4), Step(2, Chords.byCode("m7(b5)"), 12), Step(0, null, 1), Step(3, Chords.byCode("buit"), 4)))))
        val a = Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get()
        fun buttons(v: View): List<android.widget.Button> = when (v) {
            is android.widget.Button -> listOf(v)
            is android.view.ViewGroup -> (0 until v.childCount).flatMap { buttons(v.getChildAt(it)) }
            else -> emptyList()
        }
        fun shot(name: String) {
            val w = (357 * a.resources.displayMetrics.density).toInt(); val h = (770 * a.resources.displayMetrics.density).toInt()
            val root: View = a.window.decorView
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); root.layout(0, 0, w, h)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); root.draw(Canvas(bmp))
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        shot("jordi-programat$suffix")
        buttons(a.window.decorView).first { it.text == "✓ Clic" }.performClick()
        check(buttons(a.window.decorView).any { it.text == "Clic" })
        buttons(a.window.decorView).first { it.text.startsWith("Entrada") }.performClick()
        val menu = org.robolectric.shadows.ShadowPopupMenu.getLatestPopupMenu()
        org.robolectric.Shadows.shadowOf(menu).onMenuItemClickListener.onMenuItemClick(menu.menu.getItem(0))
        check(buttons(a.window.decorView).any { it.text == "Entrada: 0 ▾" })
        buttons(a.window.decorView).first { it.text == "Tocar" }.performClick()
        for (i in 0 until 40) { Thread.sleep(10); org.robolectric.shadows.ShadowLooper.idleMainLooper(30, java.util.concurrent.TimeUnit.MILLISECONDS) }
        shot("previ"); org.robolectric.shadows.ShadowLooper.idleMainLooper(30, java.util.concurrent.TimeUnit.MILLISECONDS)
        shot("jordi-programat-tocant$suffix")
        buttons(a.window.decorView).first { it.text == "Aturar" }.performClick()
        a.finish()
    }
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi", shadows = [CapturingTrack::class]) fun programat() = programmed("-clar")
    @Test @Config(qualifiers = "w357dp-h770dp-night-xxhdpi", shadows = [CapturingTrack::class]) fun programatFosc() = programmed("-fosc")

    /** Lletra del sistema més gran (130 %), per veure si algun text es parteix. */
    @Test fun lletraGran() { org.robolectric.RuntimeEnvironment.setFontScale(1.3f); all("-gran") }
}
