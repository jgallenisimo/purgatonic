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
            Chord(0, Chords.byCode("M")), Chord(6, Chords.byCode("m7(b5)")), Chord(7, Chords.byCode("buit")))),
            Session("Escales en re", mutableListOf(Chord(2, Chords.byCode("nota")), Chord(2, Chords.byCode("buit")))))
        )
    }

    private fun all(suffix: String) {
        val main = Robolectric.buildActivity(FreeActivity::class.java).setup().get()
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
        val main = Robolectric.buildActivity(FreeActivity::class.java).setup().get()
        Examples.install(main, true, 442.0)
        shoot(Robolectric.buildActivity(SessionsActivity::class.java).setup().get(), "exemples-manual")
        val store = AccompanimentStore(File(main.filesDir, "acompanyaments.json"))
        Examples.ALL.indices.forEach { i ->
            val list = store.load(); list.add(0, list.removeAt(list.indexOfFirst { it.name == Examples.ALL[i].name })); store.save(list)
            shoot(Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get(), "exemples-programat-$i", 5200)
        }
        shoot(Robolectric.buildActivity(ProgramatActivity::class.java).setup().get(), "exemples-llista")
    }

    /** L'avís de versió nova a la pàgina inicial (com si a GitHub n'hi hagués una de més nova). */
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
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.prefs.edit().clear().commit(); Drone.setA4(442.0)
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
        val t = Robolectric.buildActivity(NoteChallengeActivity::class.java).setup().get()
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
        check(texts(t.window.decorView).any { it.contains("rècord 15,6 s") }) { texts(t.window.decorView).take(8) }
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

    @Test fun escales() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.0f)
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        app.getSharedPreferences("ajustos", 0).edit().putBoolean("escales_natural", true).putInt("escales_fonamental", 7).putInt("escales_nivell", 1).commit()
        val a = Robolectric.buildActivity(ScaleActivity::class.java).setup().get()
        shoot(a, "escales")
        val start = ChallengeActivity::class.java.getDeclaredMethod("start").apply { isAccessible = true }
        val onHz = ChallengeActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        start.invoke(a)
        val steps = Scales.sequence(Tonality.ROOTS[7], 2, Scales.TYPES[0], 1, natural = true)
        fun hz(midi: Int, cents: Double) = 442.0 * Math.pow(2.0, (midi - 69 + cents / 100) / 12)
        val wobble = listOf(1.0, -2.0, 3.5, 0.5, -1.0, 2.0, 7.5, 1.0, 9.0, -4.0, -3.0, -6.5, -2.0, -1.0, 0.0)
        steps.forEachIndexed { i, st ->
            repeat(60) { k ->
                org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20))
                onHz.invoke(a, hz(st.midi, st.cents + wobble[i] + (if (k % 7 == 0) 4.0 else 0.0)))
            }
            if (i == 7) shoot(a, "escales-tocant")
        }
        repeat(50) { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)); onHz.invoke(a, null) }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val balloon = ChallengeActivity::class.java.getDeclaredField("balloon").apply { isAccessible = true }.get(a) as android.widget.TextView
        check(balloon.visibility == View.VISIBLE && balloon.text.contains("Sol major · 1 octava · Avançat")) { "globus: ${balloon.text}" }
        shoot(a, "escales-globus"); org.robolectric.shadows.ShadowLooper.idleMainLooper(); shoot(a, "escales-globus")
        shoot(a, "escales-resultat", 4200)
        val r = Scales.load(app.getSharedPreferences("ajustos", 0)).last()
        check(r.title == "Sol major · 1 octava") { r.title }
        // Dues octaves, començant a l'octava 3, sense dir-ho: ho ha de trobar sol.
        start.invoke(a)
        Scales.sequence(Tonality.ROOTS[7], 3, Scales.TYPES[0], 2, natural = true).forEach { st ->
            repeat(30) { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)); onHz.invoke(a, hz(st.midi, st.cents)) }
        }
        repeat(50) { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)); onHz.invoke(a, null) }
        val r2 = Scales.load(app.getSharedPreferences("ajustos", 0)).last()
        check(r2.title == "Sol major · 2 octaves" && r2.key.contains("|3|2|") && r2.percent == 100) { "${r2.title} ${r2.key} ${r2.percent}" }
        run {
            val now = r.at
            val fake = listOf(
                Scales.Result("Sol major · 2 octaves", Scales.LEVELS[1], 91, now - 86400000L * 2, key = "a|N"),
                Scales.Result("Re menor harmònica · 1 octava", Scales.LEVELS[1], 84, now - 86400000L, key = "b|N"),
                Scales.Result("Do major · 3 octaves", Scales.LEVELS[1], 78, now - 3600000L, key = "c"),
                Scales.Result("Sol major · 1 octava", Scales.LEVELS[0], 97, now - 7200000L, key = "d|N"),
                Scales.Result("La major · 2 octaves", Scales.LEVELS[0], 88, now, key = "e|N"),
                Scales.Result("Re major · 2 octaves", Scales.LEVELS[2], 72, now, key = "f|N"))
            val v = ScaleRankingView.build(a, Scales.load(app.getSharedPreferences("ajustos", 0)) + fake) { _, _ -> }
            v.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            val inner = (v as android.view.ViewGroup).getChildAt(0)
            inner.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            inner.layout(0, 0, 1080, inner.measuredHeight)
            val bmp = Bitmap.createBitmap(1080, inner.measuredHeight, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply { drawColor(a.getColor(R.color.celmat_window)); inner.draw(this) }
            File(out, "escales-ranquing.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        Scales.LEVELS.forEachIndexed { i, lv ->
            File(out, "targeta-escala-${i + 1}.png").writeBytes(ShareCard.scalePng(a, Scales.Result("Sol major · 2 octaves", lv, listOf(64, 78, 86, 97)[i], r.at, key = r.key), i == 3))
        }
    }

    /** Colors (prova 13) i la zona de les notes, que no ha de tornar a començar el repte. */
    private fun scaleColors(suffix: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.0f)
        // Drone.prefs és compartit entre proves: s'hi posa tot el que aquesta necessita.
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication())
        Drone.prefs.edit().clear().putBoolean("escales_natural", true).putInt("escales_fonamental", 7).putInt("escales_nivell", 1).commit()
        val a = Robolectric.buildActivity(ScaleActivity::class.java).setup().get()
        fun <T> field(n: String): T { @Suppress("UNCHECKED_CAST") return ChallengeActivity::class.java.getDeclaredField(n).apply { isAccessible = true }.get(a) as T }
        val start = ChallengeActivity::class.java.getDeclaredMethod("start").apply { isAccessible = true }
        val onHz = ChallengeActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        start.invoke(a)
        val dev = listOf(0.0, 9.0, 15.0, 22.0, 29.0, 34.0, 3.0, 0.0, -9.0, -15.0, -22.0, -29.0, -34.0, 2.0, 0.0)
        val advance = { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)) }
        Scales.sequence(Tonality.ROOTS[7], 2, Scales.TYPES[0], 1, natural = true).forEachIndexed { i, st ->
            repeat(40) { advance(); onHz.invoke(a, 442.0 * Math.pow(2.0, (st.midi - 69 + (st.cents + dev[i]) / 100) / 12)) }
            if (i == 4 || i == 10) repeat(2) { shoot(a, "colors-tocant-$i$suffix") }
        }
        repeat(50) { advance(); onHz.invoke(a, null) }
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        shoot(a, "colors-final$suffix"); shoot(a, "colors-resultat$suffix", 4200)
        shoot(a, "colors-final$suffix")
        val zone = field<View>("notesZone"); val card = field<View>("dialCard"); val scroll = field<View>("stripScroll")
        scroll.scrollTo(0, 0)
        fun touch(y: Float, xs: List<Float>) {
            var t = android.os.SystemClock.uptimeMillis(); val down = t
            xs.forEachIndexed { k, x ->
                val act = if (k == 0) android.view.MotionEvent.ACTION_DOWN else if (k == xs.lastIndex) android.view.MotionEvent.ACTION_UP else android.view.MotionEvent.ACTION_MOVE
                card.dispatchTouchEvent(android.view.MotionEvent.obtain(down, t, act, x, y, 0)); t += 20
            }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }
        for (y in zone.top + 1 until zone.bottom step 6) touch(y.toFloat(), listOf(500f, 500f))
        check(field<Any?>("session") == null) { "la zona de les notes ha començat el repte" }
        touch(zone.top + 4f, listOf(900f, 700f, 500f, 300f, 300f))
        check(field<Any?>("session") == null && scroll.scrollX > 0) { "no llisca: ${scroll.scrollX}" }
        touch(200f, listOf(500f, 500f))
        check(field<Any?>("session") != null) { "el dial ja no comença el repte" }
    }
    /** Tots els valors dels selectors s'han de llegir sencers un cop triats (Jordi: amb si♭ no es veia la tonalitat). */
    private fun spinnersFit(cls: Class<out Activity>, scale: Float) {
        org.robolectric.RuntimeEnvironment.setFontScale(scale)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.prefs.edit().clear().commit()
        val a = Robolectric.buildActivity(cls).setup().get()
        val w = (357 * a.resources.displayMetrics.density).toInt(); val h = (707 * a.resources.displayMetrics.density).toInt()
        val root: View = a.window.decorView
        fun spinners(v: View): List<android.widget.Spinner> = when (v) {
            is android.widget.Spinner -> listOf(v)
            is android.view.ViewGroup -> (0 until v.childCount).flatMap { spinners(v.getChildAt(it)) }
            else -> emptyList()
        }
        val bad = mutableListOf<String>()
        spinners(root).forEach { s -> for (i in 0 until s.count) {
            s.setSelection(i)
            repeat(2) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); root.layout(0, 0, w, h)
            }
            if (s.width == 0) continue                              // «Més opcions», plegat
            val t = s.selectedView as android.widget.TextView
            val room = minOf(t.width, s.width - s.paddingLeft - s.paddingRight) - t.paddingLeft - t.paddingRight
            val need = t.paint.measureText(t.text.toString())
            if (need > room || t.lineCount > 1) bad += "${t.text}: $need > $room"
        } }
        if (cls == ScaleActivity::class.java) {
            spinners(root).first().setSelection(10); org.robolectric.shadows.ShadowLooper.idleMainLooper()
            shoot(a, "selector-sib-$scale")
        }
        check(bad.isEmpty()) { "${cls.simpleName} $scale: $bad" }
    }
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun selectorsEscales() = spinnersFit(ScaleActivity::class.java, 1.2f)
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun selectorsEscalesGran() = spinnersFit(ScaleActivity::class.java, 1.3f)
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun selectorsAfinador() = spinnersFit(TunerActivity::class.java, 1.3f)

    @Test fun colorsClar() = scaleColors("-clar")
    @Test @Config(qualifiers = "+night") fun colorsFosc() = scaleColors("-fosc")

    /** Repte d'arpegis: les dues modalitats, el bloqueig sense cap arpegi, els rècords per quantitat i que es recuperin. */
    private fun arpeggios(suffix: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication())
        val p = Drone.prefs
        p.edit().clear().putBoolean("arpegis_natural", true).putInt("arpegis_fonamental", 0).putInt("arpegis_nivell", 1).putInt("arpegis_un", 1).commit()
        fun open() = Robolectric.buildActivity(ArpeggioActivity::class.java).setup().get().also { a -> repeat(2) { shoot(a, "x"); org.robolectric.shadows.ShadowLooper.idleMainLooper() } }
        fun <T> field(a: Activity, n: String): T { @Suppress("UNCHECKED_CAST") return ChallengeActivity::class.java.getDeclaredField(n).apply { isAccessible = true }.get(a) as T }
        val start = ChallengeActivity::class.java.getDeclaredMethod("start").apply { isAccessible = true }
        val onHz = ChallengeActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        val tick = { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)) }
        fun views(v: View): List<android.widget.TextView> = when (v) {
            is android.widget.TextView -> listOf(v)
            is android.view.ViewGroup -> (0 until v.childCount).flatMap { views(v.getChildAt(it)) }
            else -> emptyList()
        }
        fun tap(a: Activity, text: String) = views(a.window.decorView).first { it.text.toString().trim().endsWith(text) }.let { if (it.isClickable) it else it.parent as View }.performClick()
        fun play(a: Activity, numbers: List<Int>, octaves: Int, off: Double, shot: String? = null) {
            start.invoke(a)
            val steps = Arpeggios.sequence(Tonality.ROOTS[0], 2, Arpeggios.ALL.filter { it.number in numbers }, octaves, true)
            steps.forEachIndexed { i, st ->
                val d = if (i % 3 == 1) off else 0.0
                repeat(25) { tick(); onHz.invoke(a, 442.0 * Math.pow(2.0, (st.midi - 69 + (st.cents + d) / 100) / 12)) }
                if (shot != null && i == steps.size / 2) repeat(2) { shoot(a, shot) }
            }
            repeat(50) { tick(); onHz.invoke(a, null) }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }
        fun saved() = Scales.load(p, "arpegis_resultats")
        val balloon = { a: Activity -> field<android.widget.TextView>(a, "balloon").text.toString() }

        var a = open(); shoot(a, "arpegis-un$suffix")
        play(a, listOf(2), 2, 12.0)
        check(saved().size == 1 && saved()[0].title == "La♭ major · 1a inversió · 2 octaves" && saved()[0].detail == "") { saved().map { it.title + it.detail } }
        check("Rècord absolut" in balloon(a) && "La♭ major · 1a inversió\n2 octaves · Avançat" in balloon(a)) { balloon(a) }
        shoot(a, "arpegis-un-final$suffix")
        // Seqüència: cap, i no es pot començar; després 2, 6 i 9 triats en desordre
        tap(a, "Seqüència"); repeat(2) { shoot(a, "arpegis-seq$suffix"); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        shoot(a, "arpegis-seq$suffix")
        tap(a, "Cap"); start.invoke(a); check(field<Any?>(a, "session") == null) { "ha començat sense cap arpegi" }
        shoot(a, "arpegis-cap$suffix")
        listOf("Do major, ", "La♭ major · 1a inversió, ", "Fa major · 2a inversió, ").forEach { byLabelStart(a.window.decorView, it).performClick() }
        play(a, listOf(2, 6, 9), 1, 0.0, "arpegis-tocant$suffix")
        check(saved().size == 5 && saved().last().title == "Do · 3 arpegis · 1 octava" && saved().last().percent == 100 && saved().last().detail == "Arpegis 2, 6 i 9" && saved().drop(1).take(3).map { it.title } == listOf("La♭ major · 1a inversió · 1 octava", "Fa major · 2a inversió · 1 octava", "Do major · 1 octava")) { saved().map { it.title + it.percent } }
        repeat(2) { shoot(a, "arpegis-final$suffix"); shoot(a, "arpegis-resultat$suffix", 5200) }
        // Una altra combinació de tres: mateixa categoria; un resultat pitjor no és rècord
        listOf("Do major, ", "Do menor, ").forEach { byLabelStart(a.window.decorView, it).performClick() }
        play(a, listOf(1, 2, 6), 1, 12.0)
        val three = saved().filter { Arpeggios.categoryOf(it.key) == "3" }
        check(three.size == 2 && !Scales.isAbsolute(three.take(1), three[1])) { three.map { it.percent } }
        // Tancar i tornar a obrir: es recorda la tria i la marca, i les escales no en saben res
        a.finish(); a = open()
        val live = field<android.widget.TextView>(a, "live").text.toString()
        check("millor 100 %" in live) { live }
        check(views(a.window.decorView).any { it.text.startsWith("3 de 11 triats") }) { "tria perduda" }
        check(Scales.load(p).isEmpty()) { "s'han barrejat amb les escales" }
        val v = (a as ArpeggioActivity).rankingView()
        val frame = android.widget.FrameLayout(a); frame.addView(v)
        a.setContentView(frame); repeat(3) { shoot(a, "arpegis-ranquing$suffix", 1700); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        File(out, "arpegis-targeta$suffix.png").writeBytes(ShareCard.scalePng(a, saved()[0], true))
        // La sèptima de dominant, tocada baixa: el dial l'ha de poder ensenyar
        p.edit().putBoolean("arpegis_sequencia", false).putInt("arpegis_un", 4).commit()
        a = open(); shoot(a, "arpegis-5$suffix"); start.invoke(a)
        Arpeggios.sequence(Tonality.ROOTS[0], 2, listOf(Arpeggios.ALL[4]), 1, true).take(3).forEach { st ->
            repeat(40) { tick(); onHz.invoke(a, 442.0 * Math.pow(2.0, (st.midi - 69 + (st.cents - if (st.name == "si♭2") 22 else 0) / 100) / 12)) } }
        repeat(12) { shoot(a, "arpegis-5-tocant$suffix"); Thread.sleep(60) }
        val t = Robolectric.buildActivity(TunerActivity::class.java).setup().get()
        repeat(2) { shoot(t, "afinador-reptes$suffix"); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
    }
    @Test fun arpegisClar() = arpeggios("-clar")
    private fun card(v: View): SoundCard = cardIn(v)!!
    private fun cardIn(v: View): SoundCard? = v as? SoundCard ?: (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { cardIn(g.getChildAt(it)) } }
    private fun scrolls(v: View): Boolean = v is android.widget.ScrollView && v.canScrollVertically(1) || (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).any { scrolls(g.getChildAt(it)) } } == true

    /**
     * La targeta engega i atura el so (Jordi, 31-12-2026), a Lliure i a Manual; a Lliure tot hi cap sense lliscar.
     * 707 dp: l'alçada útil del mòbil de Jordi (793, menys la barra d'estat i els tres botons de sota), mesurada en una captura seva.
     */
    private fun soundCards(suffix: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.stop(); Drone.prefs.edit().clear().commit(); Drone.setTuning(false); Drone.setTimbre(Timbre.PURE)
        Drone.select(Chord(2, Chords.byCode("m")))
        val idle = { org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        val a = Robolectric.buildActivity(FreeActivity::class.java).setup().get()
        fun t() = texts(a.window.decorView)
        size(a, "drons-lliure-aturat$suffix", 357, 707)
        check(!scrolls(a.window.decorView)) { "Lliure no hi cap" }
        check(t().none { it == "Toca" || it == "Atura" } && "Toca aquí per començar" in t() && "re · fa · la" in t()) { t() }
        val c = card(a.window.decorView)
        c.performClick(); idle(); check(Drone.playing && "Toca aquí per aturar" in t())
        Drone.setTuning(true); idle(); check("re · fa +16 · la +2" in t()) { t() }
        size(a, "drons-lliure-sonant$suffix", 357, 707)
        // Al voltant del volum, el dit no engega ni atura res
        val (x, y) = (c.width - 3f) to (c.height - c.paddingBottom - 3f)
        for (e in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) c.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 10, e, x, y, 0)); idle()
        check(Drone.playing) { "el volum atura el so" }
        for (e in listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP)) c.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 10, e, c.width / 2f, 40f, 0)); idle()
        check(!Drone.playing) { "la targeta no atura" }
        byText(a.window.decorView, "sol")!!.performClick(); idle(); check(Drone.playing && "Sol m" in t()); Drone.stop(); idle()

        sessions(a)
        val s = Robolectric.buildActivity(SessionActivity::class.java, Intent(a, SessionActivity::class.java).putExtra("sessio", 0)).setup().get()
        fun st() = texts(s.window.decorView)
        size(s, "drons-manual-aturat$suffix", 357, 707)
        // Cap rajola tallada
        fun buttons(v: View): List<android.widget.Button> = if (v is android.widget.Button) listOf(v) else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).flatMap { buttons(g.getChildAt(it)) } } ?: emptyList()
        buttons(s.window.decorView).filter { '\n' in it.text }.also { check(it.size == 6) }.forEach { check(it.top == 0); check(it.layout.height <= it.height - it.paddingTop - it.paddingBottom && it.layout.getLineEnd(minOf(it.layout.lineCount, 3) - 1) == it.text.length) { "tallat: ${it.text}" } }
        check("Sol M" in st() && "1 de 6 · Següent: Re 7" in st() && st().none { it == "Toca" || it == "Atura" }) { st() }
        card(s.window.decorView).performClick(); idle(); check(Drone.playing)
        byText(s.window.decorView, "Següent  ›")!!.performClick(); idle(); check(Drone.playing && "Re 7" in st())
        size(s, "drons-manual-sonant$suffix", 357, 707)
        card(s.window.decorView).performClick(); idle(); check(!Drone.playing && "Toca aquí per començar" in st())
    }
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun targetaDronsClar() = soundCards("-clar")
    @Test @Config(qualifiers = "w357dp-h770dp-night-xxhdpi") fun targetaDronsFosc() = soundCards("-fosc")

    /** Cada selector diu què s'hi tria quan s'obre (Jordi, 31-12-2026), i triar-hi funciona. */
    private fun selectorTitles(suffix: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.stop(); Drone.prefs.edit().clear().commit(); Drone.setTuning(false); Drone.setA4(442.0); Drone.setTimbre(Timbre.PURE)
        val main = Robolectric.buildActivity(FreeActivity::class.java).setup().get(); sessions(main)
        AccompanimentStore(File(main.filesDir, "acompanyaments.json")).save(listOf(Accompaniment(name = "Prova", steps = mutableListOf(Step(7, Chords.byCode("M"), 4)))))
        fun anchors(v: View): List<View> = if (v is OptionButton<*> || v is android.widget.Spinner) listOf(v) else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).flatMap { anchors(g.getChildAt(it)) } } ?: emptyList()
        fun look(a: Activity, name: String, shot: Int, vararg titles: String) {
            size(a, "x", 357, 707)
            val seen = anchors(a.window.decorView).mapIndexed { i, s ->
                s.performClick(); val o = OpenList.latest()
                check(o.options.isNotEmpty() && o.checked in o.options.indices) { "$name ${o.title}" }
                if (i == shot) {          // la pantalla amb la llista oberta a sobre
                    val d = a.resources.displayMetrics.density; val w = (357 * d).toInt(); val h = (707 * d).toInt()
                    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); val cv = Canvas(bmp); a.window.decorView.draw(cv)
                    val at = IntArray(2).also(s::getLocationInWindow); val box = o.window.contentView.rootView
                    val pw = (o.window.width).coerceAtLeast(1)
                    box.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h - at[1] - s.height, View.MeasureSpec.AT_MOST)); box.layout(0, 0, pw, box.measuredHeight)
                    cv.translate(minOf(at[0], w - pw).toFloat(), (at[1] + s.height).toFloat()); box.draw(cv)
                    File(out, "llista-$name$suffix.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }
                val last = o.options.lastIndex; o.pick(last)
                s.performClick(); check(OpenList.latest().checked == last) { "$name ${o.title}: no s'ha triat" }; OpenList.latest().window.dismiss()
                o.title
            }
            check(seen == titles.toList()) { "$name $seen" }
        }
        look(main, "lliure", 0, "Afinació", "Tipus de so", "La de referència")
        look(Robolectric.buildActivity(SessionActivity::class.java, Intent(main, SessionActivity::class.java).putExtra("sessio", 0)).setup().get(), "manual", 2, "Afinació", "Tipus de so", "La de referència")
        look(Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get(), "programat", 3, "Afinació", "Tipus de so", "La de referència", "Compàs", "Entrada")
        look(Robolectric.buildActivity(TunerActivity::class.java).setup().get(), "afinador", 0, "Fonamental")
        look(Robolectric.buildActivity(ScaleActivity::class.java).setup().get(), "escales", 1, "Primera nota", "Tipus d'escala", "Comença a", "Octaves")
        look(Robolectric.buildActivity(ArpeggioActivity::class.java).setup().get(), "arpegis", 0, "Primera nota", "Comença a", "Octaves")
        pickChord(main, Chord(2, Chords.byCode("m")), "Canvia l'acord 1") {}
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val inside = anchors(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog().window!!.decorView).map { it.performClick(); OpenList.latest().run { window.dismiss(); title } }
        check(inside == listOf("Nota", "Tipus d'acord")) { "$inside" }
    }
    @Test @Config(qualifiers = "w357dp-h707dp-xxhdpi") fun titolsSelectorsClar() = selectorTitles("-clar")
    @Test @Config(qualifiers = "w357dp-h707dp-night-xxhdpi") fun titolsSelectorsFosc() = selectorTitles("-fosc")

    /** Cap acord del catàleg surt tallat a la targeta, a cap de les 12 fonamentals. */
    @Test @Config(qualifiers = "w340dp-h770dp-xxhdpi") fun targetaDronsNoTalla() {
        for (scale in listOf(1f, 1.3f)) {
            org.robolectric.RuntimeEnvironment.setFontScale(scale)
            Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.setTuning(true)
            val a = Robolectric.buildActivity(FreeActivity::class.java).setup().get()
            val c = SoundCard(a) {}; Celmat.style(c); val d = a.resources.displayMetrics.density
            for (r in 0 until 12) for (type in Chords.TYPES) {
                val chord = Chord(r, type)
                c.show(chord.symbol(), Tonality.line(chord, true), "12 de 12 · Següent: ${chord.symbol()} · Pedal ✓", true)
                c.measure(View.MeasureSpec.makeMeasureSpec((308 * d).toInt(), View.MeasureSpec.EXACTLY), 0)
                for (i in 0 until c.childCount) (c.getChildAt(i) as Doors.OneLine).let { check(!it.isCut()) { "×$scale ${it.text}" } }
            }
        }
    }

    /** Un tipus d'acord amb el nom en dues línies: el seu botó, a la mateixa alçada que els del costat (error fins a la prova 17). */
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun lliureNomLlarg() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.prefs.edit().clear().putString("tipus_extra", "m7(b5)").commit()
        val a = Robolectric.buildActivity(FreeActivity::class.java).setup().get()
        size(a, "lliure-nom-llarg", 357, 707)
        fun buttons(v: View): List<android.widget.Button> = if (v is android.widget.Button) listOf(v) else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).flatMap { buttons(g.getChildAt(it)) } } ?: emptyList()
        val b = buttons(a.window.decorView).first { it.text == "m7(b5)" }
        check(!scrolls(a.window.decorView))
        Drone.prefs.edit().putString("tipus_extra", "7M(#5)").commit()
        size(Robolectric.buildActivity(FreeActivity::class.java).setup().get(), "lliure-nom-dues-linies", 357, 707)
        val row = b.parent as android.view.ViewGroup
        check((0 until row.childCount).all { row.getChildAt(it).top == b.top && row.getChildAt(it).bottom <= row.height }) { "${b.top}" }
    }

    /** Les targetes dels reptes caben senceres a la pantalla de Jordi, sense lliscar. */
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun reptesHiCaben() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
        val a = Robolectric.buildActivity(ChallengesActivity::class.java).setup().get(); size(a, "reptes", 357, 707)
        check(!scrolls(a.window.decorView)) { "no hi caben" }
        val home = Robolectric.buildActivity(MainActivity::class.java).setup().get(); size(home, "inici-707", 357, 707); check(!scrolls(home.window.decorView)) { "inici" }
        check(texts(a.window.decorView).filter { it.startsWith("Arpegis") } == listOf("Arpegis"))
    }

    /**
     * Cap frase ni cap nota tallada, a 12 tonalitats, amb amplades i mides de lletra diferents. També com en un mòbil que
     * arrodoneix l'amplada de cada lletra (rounded): és el que tallava «Aguanta-la en verd tant com puguis» al de Jordi.
     */
    private fun nothingCut(scale: Float) {
        org.robolectric.RuntimeEnvironment.setFontScale(scale)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication())
        fun lines(v: View): List<Doors.OneLine> = if (v is Doors.OneLine) listOf(v) else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).flatMap { lines(g.getChildAt(it)) } } ?: emptyList()
        fun look(a: Activity, name: String) {
            val root: View = a.window.decorView; val d = a.resources.displayMetrics.density
            for (rounded in listOf(false, true)) for (w in listOf(340, 357, 393)) {
                lines(root).forEach { if (rounded) { it.paint.isSubpixelText = false; it.paint.hinting = android.graphics.Paint.HINTING_ON }; it.requestLayout() }
                repeat(2) { root.measure(View.MeasureSpec.makeMeasureSpec((w * d).toInt(), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((770 * d).toInt(), View.MeasureSpec.EXACTLY)); root.layout(0, 0, (w * d).toInt(), (770 * d).toInt()) }
                val all = lines(root).filter { it.isShown || it.width > 0 }
                check(all.isNotEmpty())
                all.filter { it.isCut() }.let { bad -> check(bad.isEmpty()) { "$name $w dp ×$scale rounded=$rounded: ${bad.map { it.text }}" } }
            }
        }
        look(Robolectric.buildActivity(ChallengesActivity::class.java).setup().get(), "reptes")
        look(Robolectric.buildActivity(MainActivity::class.java).setup().get(), "inici")
        Tonality.ROOTS.forEach { r ->
            Drone.prefs.edit().clear().putInt("arpegis_fonamental", r.pc).putBoolean("arpegis_unificats", true).putBoolean("arpegis_sequencia", true).commit()
            val a = Robolectric.buildActivity(ArpeggioActivity::class.java).setup().get()
            look(a, "arpegis ${r.name}")
            val t = texts(a.window.decorView); Arpeggios.ALL.forEach { check(it.notes(r) in t && it.label(r) in t) { "${r.name} ${it.number}" } }
        }
    }
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun resTallatNormal() = nothingCut(1.15f)
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun resTallatGran() = nothingCut(1.3f)

    /** Tancar i tornar a obrir el repte: es recorda la tria, tant d'un arpegi com d'una seqüència, i des de disc (l'app tancada de cop). */
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun arpegisRecordaLaTria() {
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.prefs.edit().clear().commit()
        fun open() = Robolectric.buildActivity(ArpeggioActivity::class.java).setup().get().also { size(it, "x", 357, 770) }
        fun close(a: Activity) { a.finish(); org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        fun row(a: Activity, name: String) = byLabelStart(a.window.decorView, name)
        fun picked(a: Activity) = Arpeggios.ALL.filter { row(a, "${it.label(Tonality.ROOTS[0])}, ${it.notes(Tonality.ROOTS[0])}, ${it.systems},").contentDescription.endsWith(", triat") }.map { it.number }
        // El fitxer del mòbil. Drone guarda el context de la primera prova: si s'executen moltes proves seguides, la seva carpeta ja no hi és.
        val home = (Drone::class.java.getDeclaredField("app").apply { isAccessible = true }.get(null) as android.content.Context).dataDir
        fun disk() = File(home, "shared_prefs/ajustos.xml").takeIf { home.exists() }?.readText().also { println("disc: ${it?.length}") }
        var a = open(); row(a, "La menor").performClick()
        disk()?.let { check(Regex("arpegis_un\" value=\"3\"").containsMatchIn(it)) { it } }
        close(a); a = open(); check(picked(a) == listOf(4)) { "${picked(a)}" }
        byText(a.window.decorView, "Seqüència")!!.performClick(); byText(a.window.decorView, "Cap")!!.performClick()
        for (n in listOf(11, 1, 9)) Arpeggios.ALL[n - 1].let { row(a, "${it.label(Tonality.ROOTS[0])}, ${it.notes(Tonality.ROOTS[0])}, ${it.systems},").performClick() }
        disk()?.let { check(Regex("arpegis_triats\" value=\"${1 or 256 or 1024}\"").containsMatchIn(it)) { it } }
        close(a); a = open(); check(picked(a) == listOf(1, 9, 11) && "3 de 11 triats  ▴" in texts(a.window.decorView)) { "${picked(a)}" }
        // Canviar de modalitat i tornar no perd cap de les dues tries
        byText(a.window.decorView, "Un arpegi")!!.performClick(); check(picked(a) == listOf(4)); close(a)
        a = open(); check(picked(a) == listOf(4)); byText(a.window.decorView, "Seqüència")!!.performClick(); check(picked(a) == listOf(1, 9, 11)) { "${picked(a)}" }
    }

    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun estrellesClar() = outcomes("-clar", 1.15f)
    @Test @Config(qualifiers = "w357dp-h770dp-night-xxhdpi") fun estrellesFosc() = outcomes("-fosc", 1.15f)
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun estrellesGran() = outcomes("-gran", 1.3f)

    /** Estrelles, marques a partir del 50 % i enhorabona a partir del 95 %, a escales i arpegis. */
    private fun outcomes(suffix: String, scale: Float) {
        org.robolectric.RuntimeEnvironment.setFontScale(scale)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); val p = Drone.prefs; p.edit().clear().putBoolean("arpegis_natural", true).putBoolean("escales_natural", true).commit()
        val onHz = ChallengeActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        val start = ChallengeActivity::class.java.getDeclaredMethod("start").apply { isAccessible = true }
        fun <T> field(a: Activity, n: String): T { @Suppress("UNCHECKED_CAST") return ChallengeActivity::class.java.getDeclaredField(n).apply { isAccessible = true }.get(a) as T }
        fun play(a: Activity, steps: List<Scales.Step>, bad: (Int) -> Boolean) {
            start.invoke(a)
            steps.forEachIndexed { i, st -> repeat(25) { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20))
                onHz.invoke(a, 442.0 * Math.pow(2.0, (st.midi - 69 + (st.cents + if (bad(i)) 25.0 else 0.0) / 100) / 12)) } }
            repeat(50) { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)); onHz.invoke(a, null) }
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }
        fun gold(a: Activity) = field<android.widget.TextView>(a, "starsLine").let { v -> v.contentDescription.toString().take(1).toInt().takeIf { v.visibility == View.VISIBLE && v.text.count { c -> c == '★' } == 5 } }
        fun congrats(a: Activity) = field<View>(a, "congrats").visibility == View.VISIBLE
        fun balloon(a: Activity) = field<View>(a, "balloon").visibility == View.VISIBLE
        val scale1 = Scales.sequence(Tonality.ROOTS[0], 2, Scales.TYPES[0], 1, true)       // 15 notes
        var a: Activity = Robolectric.buildActivity(ScaleActivity::class.java).setup().get()
        fun saved() = Scales.load(p, "escales_resultats").map { it.percent }
        play(a, scale1) { it % 2 == 0 }      // 7 de 15: 47 %
        size(a, "estrelles-47$suffix", 357, 770)
        check(gold(a) == 1 && saved().isEmpty() && !balloon(a) && !congrats(a)) { "${gold(a)} ${saved()} ${balloon(a)}" }
        check(texts(a.window.decorView).any { it == "Per registrar la marca cal arribar al 50 %." })
        play(a, scale1) { it % 2 == 1 }      // 8 de 15: 53 %
        check(gold(a) == 2 && saved() == listOf(53) && balloon(a)) { "${gold(a)} ${saved()}" }
        play(a, scale1) { it in 3..5 }; size(a, "estrelles-80$suffix", 357, 770); check(gold(a) == 4 && saved().last() == 80 && !congrats(a)) { "${gold(a)} ${saved()}" }
        play(a, scale1) { false }; size(a, "estrelles-100$suffix", 357, 770)
        check(gold(a) == 5 && congrats(a) && saved().last() == 100) { "${gold(a)} ${saved()}" }
        org.robolectric.shadows.ShadowLooper.idleMainLooper(6, java.util.concurrent.TimeUnit.SECONDS); size(a, "estrelles-100-despres$suffix", 357, 770)
        File(out, "estrelles-targeta$suffix.png").writeBytes(ShareCard.scalePng(a, Scales.load(p, "escales_resultats")[1], true))
        start.invoke(a); check(!congrats(a) && field<View>(a, "starsLine").visibility == View.GONE && field<View>(a, "status").visibility == View.VISIBLE)
        // Arpegis: cada marca, segons el seu percentatge. Do menor bé i Do major tot malament: la seqüència i el dolent no es registren.
        val two = listOf(Arpeggios.ALL[0], Arpeggios.ALL[8])
        val low = Scales.Result("Do menor · 1 octava", Scales.LEVELS[0], 30, 1L, key = "arp|1:1|0|2|1|${Scales.LEVELS[0].name}|N")
        Scales.save(p, listOf(low), "arpegis_resultats"); p.edit().putBoolean("arpegis_unificats", true).putBoolean("arpegis_sequencia", true).putInt("arpegis_triats", 1 or 256).commit()
        a = Robolectric.buildActivity(ArpeggioActivity::class.java).setup().get()
        val seq = Arpeggios.sequence(Tonality.ROOTS[0], 2, two, 1, true)
        play(a, seq) { it in 4..12 }
        val marks = Scales.load(p, "arpegis_resultats")
        check(gold(a) == 1 && marks.map { it.title to it.percent } == listOf("Do menor · 1 octava" to 30, "Do menor · 1 octava" to 57)) { "${gold(a)} ${marks.map { it.title to it.percent }}" }
        val list = texts((a as ArpeggioActivity).rankingView()); check(list.none { it.startsWith("30 %") }) { "$list" }
    }

    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun unaLlistaClar() = oneList("-clar", 1.15f)
    @Test @Config(qualifiers = "w357dp-h770dp-night-xxhdpi") fun unaLlistaFosc() = oneList("-fosc", 1.15f)
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun unaLlistaGran() = oneList("-gran", 1.3f)

    /** Galamian i Flesch en una sola llista: marques d'abans, triar-ne un, els 11, i la marca de cada arpegi des d'una seqüència. */
    private fun oneList(suffix: String, scale: Float) {
        org.robolectric.RuntimeEnvironment.setFontScale(scale)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication())
        val p = Drone.prefs; val lv = Scales.LEVELS[1]; val arps = Arpeggios.ALL
        p.edit().clear().putBoolean("arpegis_natural", true).putInt("arpegis_fonamental", 0).putInt("arpegis_nivell", 1).putInt("arpegis_un", 3).putInt("flesch_un", 5).putBoolean("flesch_sequencia", true).commit()
        // Tal com ho desa la prova 18
        fun old(t: String, pc: Int, k: String, d: String) = Scales.Result(t, lv, pc, 5L, key = k, detail = d)
        Scales.save(p, listOf(old("Do · 1 arpegi · 1 octava", 60, "arp|1|0|2|1|${lv.name}|N", "Do menor"), old("Do · 1 arpegi · 1 octava", 99, "arp|1|0|2|1|${lv.name}|N", "Do major")), "arpegis_resultats")
        Scales.save(p, listOf(old("Do · 1 arpegi · 1 octava", 71, "flesch|1|0|2|1|${lv.name}|N", "7a disminuïda · do re♯ fa♯ la")), "flesch_resultats")
        val start = ChallengeActivity::class.java.getDeclaredMethod("start").apply { isAccessible = true }
        val onHz = ChallengeActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        val tick = { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)) }
        val idle = { org.robolectric.shadows.ShadowLooper.idleMainLooper() }
        fun open() = Robolectric.buildActivity(ArpeggioActivity::class.java).setup().get()
        fun play(a: Activity, chosen: List<Arpeggios.Arp>, shot: String?) {
            start.invoke(a)
            val steps = Arpeggios.sequence(Tonality.ROOTS[0], 2, chosen, 1, true)
            steps.forEachIndexed { i, st ->
                repeat(25) { tick(); onHz.invoke(a, 442.0 * Math.pow(2.0, (st.midi - 69 + (st.cents + if (i % 7 == 2) 11.0 else 0.0) / 100) / 12)) }
                if (shot != null && i == steps.size - 14) repeat(2) { size(a, shot, 357, 770) }
            }
            repeat(50) { tick(); onHz.invoke(a, null) }
            idle()
        }
        fun saved() = Scales.load(p, "arpegis_resultats")
        fun best(n: Int) = saved().filter { Arpeggios.categoryOf(it.key) == "1:$n" }.maxOfOrNull { it.percent }
        fun row(a: Activity, name: String) = byLabelStart(a.window.decorView, name)

        var a = open(); size(a, "llista-un$suffix", 357, 770)
        check(best(1) == 60 && best(9) == 99 && best(10) == 71 && saved().size == 3 && p.all.keys.none { it.startsWith("flesch") }) { "marques d'abans: ${saved().map { it.key }} ${p.all.keys}" }
        fun shown(a: Activity) = texts(a.window.decorView)
        check(shown(a).windowed(4).any { it == listOf("4.", "La menor · 1a inversió", "Do-mi-la", "G + F") } && "G + F" in shown(a) && shown(a).count { it.contains("Galamian") } == 1) { "${shown(a)}" }
        check(shown(a).none { it.contains("adaptació") || it == "Tots" })
        // Obrir la llista i triar-ne un altre: es plega i queda triat
        (byText(a.window.decorView, "Do-mi-la")!!.parent.parent as View).performClick(); size(a, "llista-un-oberta$suffix", 357, 1300)
        check(shown(a).count { it == "G" || it == "F" || it == "G + F" } == 12) { "${shown(a)}" }
        row(a, "7a disminuïda").performClick(); idle(); size(a, "llista-un-triat$suffix", 357, 770)
        check(shown(a).windowed(4).any { it == listOf("10.", "7a disminuïda", "Do-re♯-fa♯-la", "F") } && "G" !in shown(a) && shown(a).any { it.contains("millor 71 %") }) { "${shown(a)}" }
        play(a, listOf(arps[9]), null); size(a, "llista-un-final$suffix", 357, 770)
        check(saved().last().let { it.title == "7a disminuïda · do re♯ fa♯ la · 1 octava" && it.detail == "" && it.key == "arp|1:10|0|2|1|${lv.name}|N" }) { saved().last().key }
        File(out, "llista-un-targeta$suffix.png").writeBytes(ShareCard.scalePng(a, saved().last(), true))
        org.robolectric.shadows.ShadowLooper.idleMainLooper(6, java.util.concurrent.TimeUnit.SECONDS)
        // Tots 11: una marca de la seqüència i una de cada arpegi
        byText(a.window.decorView, "Seqüència")!!.performClick(); size(a, "llista-seq$suffix", 357, 1300)
        check("11 de 11 triats  ▴" in shown(a) && "Tots" in shown(a) && "Cap" in shown(a)) { "${shown(a)}" }
        val before = saved().size
        play(a, arps, "llista-tocant$suffix"); size(a, "llista-final$suffix", 357, 2000)
        check(saved().size == before + 12 && saved().last().let { it.title == "Do · 11 arpegis · 1 octava" && it.detail == "Tots els arpegis" }) { "${saved().map { it.title }}" }
        check((1..11).all { best(it) != null } && best(9) == 99 && best(1)!! > 60) { "${(1..11).map { best(it) }}" }
        check(shown(a).count { it.startsWith("🏆 ") && it.endsWith(" %") } >= 1 ) { "${shown(a)}" }
        File(out, "llista-targeta$suffix.png").writeBytes(ShareCard.scalePng(a, saved().last(), true))
        // Desmarcar-ne: queda recordat en tornar a obrir
        org.robolectric.shadows.ShadowLooper.idleMainLooper(6, java.util.concurrent.TimeUnit.SECONDS)
        row(a, "La♭ augmentat").performClick(); row(a, "La♭ major").performClick()
        a = open(); size(a, "llista-seq-9$suffix", 357, 770); check("9 de 11 triats  ▴" in shown(a)) { "${shown(a)}" }
        for ((name, sequence) in listOf("llista-ranquing-un" to false, "llista-ranquing-seq" to true)) {
            p.edit().putBoolean("arpegis_sequencia", sequence).putInt("arpegis_triats", 0x7FF).putInt("arpegis_un", 0).commit()
            a = open(); val v = (a as ArpeggioActivity).rankingView()
            val frame = android.widget.FrameLayout(a); frame.addView(v); a.setContentView(frame); repeat(2) { size(a, "$name$suffix", 357, 600) }
            val t = texts(frame)
            check(if (sequence) "86 %  ·  Do" in t && t.any { it.startsWith("1 octava · Justa") && it.endsWith("Tots els arpegis") } && t.none { it.contains("Do menor") } else t.count { it.contains("%  ·  Do menor") } == 2 && t.none { it.contains("Do major") }) { "$name $t" }
        }
    }
    private fun byText(v: View, text: String): View? = if (v is android.widget.TextView && v.text.toString() == text) v
        else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).filter { g.getChildAt(it).visibility == View.VISIBLE }.firstNotNullOfOrNull { byText(g.getChildAt(it), text) } }
    private fun byLabelStart(v: View, label: String): View = checkNotNull(find(v) { it.isClickable && it.contentDescription?.startsWith(label) == true }) { "no hi ha $label" }
    private fun find(v: View, ok: (View) -> Boolean): View? = if (ok(v)) v
        else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it), ok) } }
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun selectorsArpegis() = spinnersFit(ArpeggioActivity::class.java, 1.3f)

    // ------------------------------------------------------------ pàgina inicial, barra de baix i pàgina dels reptes

    private fun texts(v: View): List<String> = when (v) {
        is android.widget.TextView -> listOf(v.text.toString())
        is android.view.ViewGroup -> (0 until v.childCount).filter { v.getChildAt(it).visibility == View.VISIBLE }.flatMap { texts(v.getChildAt(it)) }
        else -> emptyList()
    }
    private fun byLabel(v: View, label: String): View? =
        if (v.isClickable && v.contentDescription?.toString()?.let { it == label || it.startsWith("$label. ") } == true) v
        else (v as? android.view.ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { byLabel(g.getChildAt(it), label) } }
    private fun size(a: Activity, name: String, w: Int, h: Int) {
        val d = a.resources.displayMetrics.density; val root: View = a.window.decorView
        val pw = (w * d).toInt(); val ph = (h * d).toInt()
        repeat(2) {
            root.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY)); root.layout(0, 0, pw, ph)
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
        }
        val bmp = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888); root.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private val sections = listOf(MainActivity::class.java, TunerActivity::class.java, FreeActivity::class.java, SessionsActivity::class.java,
        ProgramatActivity::class.java, ChallengesActivity::class.java, NoteChallengeActivity::class.java, ScaleActivity::class.java, ArpeggioActivity::class.java)

    /** Afinació (Jordi, 31-12-2026): es diu «Justa», mai «Natural» (tret de l'escala menor natural), i la temperada és a l'esquerra. */
    private fun tuning(a: Activity) {
        val v = a.window.decorView
        texts(v).filter { it.contains("natural", true) && !it.contains("menor natural", true) }.let { check(it.isEmpty()) { "${a.javaClass.simpleName} $it" } }
        fun x(t: String) = (byText(v, t) ?: byText(v, t.uppercase()))?.let { IntArray(2).also(it::getLocationInWindow)[0] }
        val left = x("Temperada"); val right = x("Justa")
        if (left != null && right != null) check(left < right) { "${a.javaClass.simpleName} $left $right" }
        if (a is ChallengeActivity) check(left != null && right != null)
        if (a is FreeActivity) check("Temperada ▾" in texts(v)) { "${texts(v)}" }        // un sol botó, com a Manual i Programat
    }

    /** «Sobre Purgatònic»: hi surten les tres parts de l'app, en el mateix ordre que a la pàgina inicial. */
    private fun about(suffix: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.15f)
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get(); size(a, "x", 357, 770)
        AboutMenu.show(a); org.robolectric.shadows.ShadowLooper.idleMainLooper()
        val d = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()
        val m = d.findViewById<android.widget.TextView>(android.R.id.message)
        val places = Section.entries.map { m.text.indexOf("\n${it.title}\n") } + m.text.indexOf("\nPrivacitat\n") + m.text.indexOf("\nContacte\n")
        check(places.all { it > 0 } && places == places.sorted()) { "$places" }
        val v = d.window!!.decorView; val w = (325 * 3); val h = (1100 * 3)
        repeat(2) { v.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.AT_MOST)); v.layout(0, 0, w, v.measuredHeight) }
        val bmp = Bitmap.createBitmap(w, v.height, Bitmap.Config.ARGB_8888); v.draw(Canvas(bmp))
        File(out, "sobre$suffix.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    @Test @Config(qualifiers = "w357dp-h1200dp-xxhdpi") fun sobreClar() = about("-clar")
    @Test @Config(qualifiers = "w357dp-h1200dp-night-xxhdpi") fun sobreFosc() = about("-fosc")

    /** Sense haver triat res, tot comença en temperada; el que s'ha triat es recorda. */
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun afinacioPerDefecte() {
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.prefs.edit().clear().commit()
        check(!Drone.DEFAULT_NATURAL)
        for (cls in listOf(ScaleActivity::class.java, ArpeggioActivity::class.java)) {
            fun open() = Robolectric.buildActivity(cls).setup().get().also { size(it, "x", 357, 770); tuning(it) }
            fun natural(a: Activity) = ChallengeActivity::class.java.getDeclaredField("natural").apply { isAccessible = true }.get(a) as Boolean
            var a = open(); check(!natural(a) && texts(a.window.decorView).any { it.startsWith("Afinació temperada") }) { "${texts(a.window.decorView)}" }
            byText(a.window.decorView, "Justa")!!.performClick(); check(natural(a) && texts(a.window.decorView).any { it.startsWith("Afinació justa") })
            a.finish(); a = open(); check(natural(a)); byText(a.window.decorView, "Temperada")!!.performClick(); check(!natural(a)); a.finish()
        }
    }

    /** Totes les pantalles principals, com al mòbil de Jordi (357 dp, lletra 1,15), i cap nom que Jordi no vol. */
    private fun home(suffix: String, scale: Float) {
        org.robolectric.RuntimeEnvironment.setFontScale(scale)
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.prefs.edit().clear().commit()
        sections.forEach { cls ->
            val a = Robolectric.buildActivity(cls).setup().get()
            size(a, "inici-${cls.simpleName}$suffix", 357, 770)
            val all = texts(a.window.decorView)
            check(all.none { it.contains("tocar-hi a sobre") }) { "$cls $all" }
            tuning(a)
        }
    }
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun iniciClar() = home("-clar", 1.15f)
    @Test @Config(qualifiers = "w357dp-h770dp-night-xxhdpi") fun iniciFosc() = home("-fosc", 1.15f)
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi") fun iniciGran() = home("-gran", 1.3f)

    /** Les targetes, la barra de baix i la fletxa porten on diuen. */
    @Test fun iniciNavegacio() {
        org.robolectric.RuntimeEnvironment.setFontScale(1.0f)
        val app = org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
        Drone.init(org.robolectric.RuntimeEnvironment.getApplication()); Drone.prefs.edit().clear().commit()
        fun next(): List<String> { val l = mutableListOf<String>(); while (true) l += app.nextStartedActivity?.component?.shortClassName?.substringAfterLast('.') ?: break; return l }
        fun <T : Activity> open(c: Class<T>) = Robolectric.buildActivity(c).setup().get().also { next() }
        fun tap(a: Activity, label: String) = checkNotNull(byLabel(a.window.decorView, label)) { "no hi ha $label a ${a.javaClass.simpleName}" }.performClick()
        fun up(a: Activity) = a.onOptionsItemSelected(org.robolectric.fakes.RoboMenuItem(android.R.id.home))

        val main = open(MainActivity::class.java)
        for ((label, screen) in listOf("Afinador" to "TunerActivity", "Drons" to "FreeActivity", "Reptes d'afinació" to "ChallengesActivity")) {
            tap(main, label); check(next() == listOf(screen)) { label }
        }
        val list = open(ChallengesActivity::class.java)
        for ((label, screen) in listOf("Una nota" to "NoteChallengeActivity", "Escales" to "ScaleActivity", "Arpegis" to "ArpeggioActivity")) {
            tap(list, label); check(next() == listOf(screen)) { label }
        }
        // La barra: de cada pantalla a les altres dues parts, amb la pàgina inicial a sota
        val labels = mapOf("Afinador" to "TunerActivity", "Drons" to "FreeActivity", "Reptes d'afinació" to "ChallengesActivity")
        val own = mapOf(TunerActivity::class.java to "Afinador", FreeActivity::class.java to "Drons", SessionsActivity::class.java to "Drons", ProgramatActivity::class.java to "Drons",
            ChallengesActivity::class.java to "Reptes d'afinació", NoteChallengeActivity::class.java to "Reptes d'afinació", ScaleActivity::class.java to "Reptes d'afinació", ArpeggioActivity::class.java to "Reptes d'afinació")
        val inner = setOf(NoteChallengeActivity::class.java, ScaleActivity::class.java, ArpeggioActivity::class.java)
        for ((cls, mine) in own) {
            for ((label, screen) in labels) {
                val a = open(cls); tap(a, label)
                if (label == mine) check(next().isEmpty() && a.isFinishing == (cls in inner)) { "$cls $label" }
                else check(next().toSet() == setOf("MainActivity", screen) && a.isFinishing) { "$cls $label" }
            }
            val a = open(cls); up(a)
            check(a.isFinishing && next() == if (cls in inner) emptyList() else listOf("MainActivity")) { "fletxa $cls" }
        }
        // L'afinador no té res de reptes; el repte d'una nota, sí.
        check(texts(open(TunerActivity::class.java).window.decorView).none { it.contains("Les meves marques") || it.startsWith("Repte:") || it.contains("rècord") })
        check(texts(open(NoteChallengeActivity::class.java).window.decorView).any { it.contains("Les meves marques") })
    }

    @Test fun clar() = all("-clar")

    @Config(qualifiers = "+night")
    @Test fun fosc() = all("-fosc")

    /** Programat com al mòbil de Jordi (uns 357 dp d'ample, lletra gran), parat i tocant. */
    private fun programmed(suffix: String) {
        org.robolectric.RuntimeEnvironment.setFontScale(1.2f)
        val main = Robolectric.buildActivity(FreeActivity::class.java).setup().get()
        AccompanimentStore(File(main.filesDir, "acompanyaments.json")).save(listOf(Accompaniment(name = "Bach · Preludi de la Suite 1", tempo = 66,
            natural = true, a4 = 442.0, steps = mutableListOf(Step(7, Chords.byCode("M"), 4), Step(2, Chords.byCode("m7(b5)"), 12), Step(0, null, 1), Step(3, Chords.byCode("buit"), 4)))))
        val a = Robolectric.buildActivity(AccompanimentActivity::class.java).setup().get()
        fun buttons(v: View): List<android.widget.Button> = when (v) {
            is android.widget.Button -> listOf(v)
            is android.view.ViewGroup -> (0 until v.childCount).flatMap { buttons(v.getChildAt(it)) }
            else -> emptyList()
        }
        fun shot(name: String) {
            val w = (357 * a.resources.displayMetrics.density).toInt(); val h = (707 * a.resources.displayMetrics.density).toInt()
            val root: View = a.window.decorView
            root.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); root.layout(0, 0, w, h)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888); root.draw(Canvas(bmp))
            File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        shot("jordi-programat$suffix")
        buttons(a.window.decorView).first { it.text == "✓ Clic" }.performClick()
        check(buttons(a.window.decorView).any { it.text == "Clic" })
        buttons(a.window.decorView).first { it.text.startsWith("Entrada") }.performClick()
        OpenList.latest().run { check(title == "Entrada" && options == listOf("Sense entrada", "1 compàs d'entrada", "2 compassos d'entrada")) { "$title $options" }; pick(0) }
        check(buttons(a.window.decorView).any { it.text == "Entrada: 0 ▾" })
        card(a.window.decorView).performClick()
        for (i in 0 until 40) { Thread.sleep(10); org.robolectric.shadows.ShadowLooper.idleMainLooper(30, java.util.concurrent.TimeUnit.MILLISECONDS) }
        shot("previ"); org.robolectric.shadows.ShadowLooper.idleMainLooper(30, java.util.concurrent.TimeUnit.MILLISECONDS)
        shot("jordi-programat-tocant$suffix")
        card(a.window.decorView).performClick(); check("Toca aquí per començar" in texts(a.window.decorView))
        buttons(a.window.decorView).first { it.text == "Només el metrònom" }.performClick()
        for (i in 0 until 10) { Thread.sleep(10); org.robolectric.shadows.ShadowLooper.idleMainLooper(30, java.util.concurrent.TimeUnit.MILLISECONDS) }
        shot("jordi-programat-metronom$suffix"); check("Toca aquí per aturar" in texts(a.window.decorView)); card(a.window.decorView).performClick()
        a.finish()
    }
    @Test @Config(qualifiers = "w357dp-h770dp-xxhdpi", shadows = [CapturingTrack::class]) fun programat() = programmed("-clar")
    @Test @Config(qualifiers = "w357dp-h770dp-night-xxhdpi", shadows = [CapturingTrack::class]) fun programatFosc() = programmed("-fosc")

    /** Lletra del sistema més gran (130 %), per veure si algun text es parteix. */
    @Test fun lletraGran() { org.robolectric.RuntimeEnvironment.setFontScale(1.3f); all("-gran") }
}
