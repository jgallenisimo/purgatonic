package cat.cellodrone.proves

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import java.io.File

/**
 * Tot el recorregut dels rànquings, tocant les pantalles de debò contra el servidor de debò, en local:
 * node local.mjs (a la carpeta del servidor), i després aquesta prova. Sense el servidor local, no fa res.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class RankingsTest {
    /** Drone es queda amb l'app de la primera prova: cada prova hi posa la seva, o els ajustos anirien a un altre lloc. */
    @org.junit.Before fun sameApp() { Drone.init(app); Drone::class.java.getDeclaredField("app").apply { isAccessible = true }.set(Drone, app) }

    private val out = File(System.getProperty("user.dir"), "build/captures").apply { mkdirs() }
    private val app get() = org.robolectric.RuntimeEnvironment.getApplication()
    private val prefs get() = app.getSharedPreferences("ajustos", 0)

    private fun shoot(a: Activity, name: String, h: Int = 2673) {
        ShadowLooper.idleMainLooper()
        val root: View = a.window.decorView
        repeat(2) {
            root.measure(View.MeasureSpec.makeMeasureSpec(1233, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            root.layout(0, 0, 1233, h); ShadowLooper.idleMainLooper() }
        val bmp = Bitmap.createBitmap(1233, h, Bitmap.Config.ARGB_8888); root.draw(Canvas(bmp))
        File(out, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
    private fun views(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()
    private fun words(a: Activity) = views(a.window.decorView).filterIsInstance<TextView>().filter { it.isShown || true }.map { "${it.text}" }
    private fun tap(a: Activity, t: String, n: Int = 0) {
        val v = views(a.window.decorView).filterIsInstance<TextView>().filter { "${it.text}" == t }.getOrNull(n) ?: error("no hi ha «$t»: ${words(a)}")
        generateSequence(v as View) { it.parent as? View }.first { it.hasOnClickListeners() }.performClick(); ShadowLooper.idleMainLooper() }
    private fun menu(a: Activity, t: String) { val m = android.widget.PopupMenu(a, View(a)).menu; a.onCreateOptionsMenu(m)
        val i = (0 until m.size()).map(m::getItem).firstOrNull { "${it.title}" == t } ?: error("al menú no hi ha «$t»"); a.onOptionsItemSelected(i); ShadowLooper.idleMainLooper() }
    private fun has(a: Activity, t: String) = check(words(a).any { t in it }) { "falta «$t»: ${words(a)}" }
    private fun hasNot(a: Activity, t: String) = check(words(a).none { t in it }) { "sobra «$t»: ${words(a)}" }
    private fun dialog() = org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog() as AlertDialog
    private fun message() = org.robolectric.Shadows.shadowOf(dialog()).message.toString()
    private fun yes() { dialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick(); ShadowLooper.idleMainLooper() }
    private fun fields(a: Activity) = views(a.window.decorView).filterIsInstance<EditText>()
    /** Canvia de mòbil: cadascú té la seva clau i el que ha desat. */
    private val phones = mutableMapOf<String, Map<String, String>>(); private var who = ""
    private fun phone(name: String) {
        val ks = listOf("ranquings_clau", "ranquings_inici", "ranquings_cua")
        phones[who] = ks.mapNotNull { k -> prefs.getString(k, null)?.let { k to it } }.toMap(); who = name
        prefs.edit().apply { ks.forEach { remove(it) }; phones[name].orEmpty().forEach { (k, v) -> putString(k, v) } }.commit()
    }
    private fun open(extra: (Intent) -> Unit = {}) = Robolectric.buildActivity(RankingsActivity::class.java, Intent(app, RankingsActivity::class.java).also(extra)).setup().get().also { ShadowLooper.idleMainLooper() }
    private fun code(a: Activity) = words(a).first { Regex("[0-9A-Z]{3}-[0-9A-Z]{3}").matches(it) }

    @Test fun recorregut() {
        val up = runCatching { java.net.Socket("127.0.0.1", 8787).close() }.isSuccess
        org.junit.Assume.assumeTrue("sense servidor local", up)
        Rankings.base = "http://127.0.0.1:8787/v1/"; Rankings.direct = true
        Drone.init(app); prefs.edit().clear().commit()
        Robolectric.buildActivity(ChallengesActivity::class.java).setup().get().let { shoot(it, "rq-00-reptes") }
        Scales.save(prefs, listOf(Scales.Result("Re major · 2 octaves", Scales.LEVELS[1], 91, 1798800000000, key = "M|2|2|2|Avançat"), Scales.Result("Do major · 2 octaves", Scales.LEVELS[3], 72, 1798800000000, key = "M|0|2|2|Llegenda")))

        // Qui no fa servir els rànquings no té clau ni es connecta
        phone("marta"); open().let { shoot(it, "rq-01-meves"); hasNot(it, "Crea un rànquing") }; check(!Rankings.active(app))

        // Jordi: codi del primer cop, i un codi per a l'Anna
        phone("jordi")
        val s = Robolectric.buildActivity(SettingsActivity::class.java).setup().get(); shoot(s, "rq-02-ajustos", 3600)
        s.activate("ABCD-EFGH-2345"); check(Regex("(.{4}-){3}.{4}\n").containsMatchIn(message())) { message() }; yes()
        has(s, "Codis de professorat"); shoot(s, "rq-03-ajustos-mestre", 3600)
        var j = open { it.putExtra("codis", true) }; tap(j, "Crea un codi")
        views(dialog().window!!.decorView).filterIsInstance<EditText>().single().setText("Anna, viola"); yes()
        has(j, "Codi sense activar"); tap(j, "Anna, viola"); val prof = words(j).first { it.startsWith("PROF-") }

        // Anna: activa el rol, crea un rànquing amb una escala i tres arpegis
        phone("anna")
        Robolectric.buildActivity(SettingsActivity::class.java).setup().get().let { it.activate("PROF-AAA-AAA"); check("no existeix" in message()); it.activate(prof); has(it, "activat"); hasNot(it, "Codis de professorat") }
        val a = open(); tap(a, "Crea un rànquing"); check(fields(a).all { it.hint.isNullOrEmpty() }); fields(a)[0].setText("Corda de dijous"); tap(a, "dj")
        tap(a, "+ Afegeix proves"); tap(a, "Si♭"); tap(a, "Do"); tap(a, "2"); tap(a, "1"); tap(a, "2"); tap(a, "Avançat\n±7"); tap(a, "Principiant\n±15"); has(a, "Afegeix 1 prova"); shoot(a, "rq-04-escala"); tap(a, "Afegeix 1 prova")
        check("${fields(a)[0].text}" == "Corda de dijous")
        tap(a, "+ Afegeix proves"); tap(a, "Arpegis"); tap(a, "Flesch"); tap(a, "Si♭"); tap(a, "Do"); has(a, "Afegeix 7 proves"); shoot(a, "rq-05-arpegis", 4200); tap(a, "Afegeix 7 proves")
        tap(a, "Crea el rànquing"); check("permís" in message()); tap(a, "Si hi ha menors de 14 anys, tinc el permís dels pares o tutors.".also { t -> views(a.window.decorView).filterIsInstance<android.widget.CheckBox>().single { "${it.text}" == t }.isChecked = true }.let { "dj" })
        shoot(a, "rq-06-crear", 4200); tap(a, "Crea el rànquing"); has(a, "Encara no hi ha entrat ningú"); val code = code(a); shoot(a, "rq-07-gestionar-buit", 5400)

        // Marta hi entra i puja el que acaba de tocar
        phone("marta"); val m = open(); tap(m, "Entra a un rànquing"); check(fields(m).all { it.hint.isNullOrEmpty() }); shoot(m, "rq-32-entrar-buit"); fields(m)[0].setText(code.lowercase()); fields(m)[1].setText("M3RDA"); tap(m, "Entra"); check("no es pot fer servir" in message())
        fields(m)[1].setText("Pizzicato"); shoot(m, "rq-08-entrar"); tap(m, "Entra"); has(m, "s'ha d'aprovar"); has(m, "Sense marques aquesta setmana"); shoot(m, "rq-09-buit")
        prefs.edit().putBoolean("escales_natural", false).putInt("escales_fonamental", 10).putInt("escales_nivell", 1).commit()
        val play = Robolectric.buildActivity(ScaleActivity::class.java).setup().get()
        val onHz = ChallengeActivity::class.java.getDeclaredMethod("onHz", java.lang.Double::class.java).apply { isAccessible = true }
        fun scale(wrong: Int) {
            ChallengeActivity::class.java.getDeclaredMethod("start").apply { isAccessible = true }.invoke(play)
            Scales.sequence(Tonality.ROOTS[10], 2, Scales.TYPES[0], 1).forEachIndexed { i, st -> repeat(30) {
                org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)); onHz.invoke(play, Drone.a4 * Math.pow(2.0, (st.midi - 69 + (if (i % 10 < wrong) 0.2 else 0.0)) / 12)) } }
            repeat(50) { org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(20)); onHz.invoke(play, null) }; ShadowLooper.idleMainLooper()
        }
        scale(7); has(play, "Puja-la si vols"); shoot(play, "rq-10-pujar", 4200); tap(play, "Puja"); has(play, "Pujada ✓")       // per sota del 50 %: també hi entra
        // Sense connexió queda a la cua, i s'envia sola després
        scale(2); val base = Rankings.base; Rankings.base = "http://127.0.0.1:9/v1/"; tap(play, "Puja"); has(play, "A la cua"); Rankings.base = base
        val m2 = open { it.putExtra("ranquing", Rankings.mine(app)[0].id) }; val best = words(m2).filter { Regex("\\d+ %").matches(it) }; check(best.size == 1 && best[0].dropLast(2).toInt() > 50) { words(m2) }
        tap(m2, "Pizzicato"); check(words(m2).count { it.startsWith("Toca una marca") } == 1); check(words(m2).count { Regex("\\d+ %").matches(it) } == 2) { words(m2) }; shoot(m2, "rq-11-persona")

        // Més gent, directament al servidor, per veure un rànquing ple
        listOf("Arc Veloç" to listOf(76, 44), "Clau de Fa" to listOf(72, 88), "Gran Bassista" to listOf(38, 61)).forEach { (alias, marks) ->
            phone(alias); var id = 0
            Rankings.call(app, "entra", JSONObject().put("code", code).put("alias", alias), { error(it) }) { id = it.getInt("id") }
            Rankings.call(app, "puja", JSONObject().put("ranking", id).put("marks", JSONArray(marks.mapIndexed { i, p -> JSONObject().put("uid", "%016x".format(alias.hashCode().toLong() * 10 + i and 0xFFFFFFFFFFF)).put("key", if (i == 0) "E|10|M|1|A" else "A|10|1|2|P").put("percent", p).put("regularity", 80).put("at", System.currentTimeMillis()) })), { error(it) }) {}
        }

        // Anna aprova, i Marta ho veu
        phone("anna"); val g = open { it.putExtra("ranquing", Rankings.mine(app)[0].id) }; shoot(g, "rq-12-ranquing-professorat", 4200); tap(g, "Gestiona el rànquing"); shoot(g, "rq-13-gestionar", 6000)
        repeat(3) { tap(g, "Aprova") }; tap(g, "Rebutja"); hasNot(g, "Aprova")
        @Suppress("DEPRECATION") run {
        tap(g, "Què s'hi pot pujar"); shoot(g, "rq-30-proves"); tap(g, "Treu"); check("S'esborraran totes" in message()) { message() }; g.onBackPressed()
        tap(g, "Participants"); has(g, "Arc Veloç"); shoot(g, "rq-31-participants"); g.onBackPressed() }
        menu(g, "Canvia el codi"); yes(); check(code(g) != code); menu(g, "No acceptis ningú més"); has(g, "Ara no accepta ningú més")
        phone("marta"); val m3 = open { it.putExtra("ranquing", Rankings.mine(app)[0].id) }; hasNot(m3, "s'ha d'aprovar"); has(m3, "Arc Veloç"); has(m3, "Músic 4"); hasNot(m3, "Gran Bassista"); hasNot(m3, "Gestiona"); shoot(m3, "rq-14-ranquing", 3000)
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f); shoot(open { it.putExtra("ranquing", Rankings.mine(app)[0].id) }, "rq-15-gran", 3000); org.robolectric.RuntimeEnvironment.setFontScale(1f)

        // Jordi mira el rànquing de l'Anna, sense cap botó per canviar-lo
        phone("jordi"); j = open { it.putExtra("codis", true) }; shoot(j, "rq-16-codis"); tap(j, "Anna, viola"); has(j, "5 participants".replace("5", "4")); shoot(j, "rq-17-professor"); tap(j, "Corda de dijous"); has(j, "Pizzicato"); listOf("Gestiona", "Surt", "Canvia").forEach { hasNot(j, it) }; shoot(j, "rq-18-jordi-mira")
        @Suppress("DEPRECATION") run { j.onBackPressed(); has(j, "Els seus rànquings".uppercase()); tap(j, "Anul·la el codi"); yes(); has(j, "Fes-li un codi nou"); hasNot(j, "PROF-") }

        org.robolectric.RuntimeEnvironment.setQualifiers("+night"); phone("marta"); shoot(open { it.putExtra("ranquing", Rankings.mine(app)[0].id) }, "rq-20-fosc", 3000); org.robolectric.RuntimeEnvironment.setQualifiers("+notnight"); phone("jordi")
        // Marta surt: les seves marques desapareixen
        phone("marta"); val m4 = open { it.putExtra("ranquing", Rankings.mine(app)[0].id) }; menu(m4, "Surt del rànquing"); yes(); check(Rankings.mine(app).isEmpty())
    }


    /** Com al mòbil, amb fils: la pantalla no s'espera i la resposta hi arriba després. */
    @Test fun ambFils() {
        org.junit.Assume.assumeTrue(runCatching { java.net.Socket("127.0.0.1", 8787).close() }.isSuccess)
        Rankings.base = "http://127.0.0.1:8787/v1/"; Rankings.direct = false; Drone.init(app)
        try {
            val a = open(); tap(a, "Entra a un rànquing"); fields(a)[0].setText("AAA-AAA"); fields(a)[1].setText("Assai"); tap(a, "Entra")
            val end = System.currentTimeMillis() + 15000
            while (org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog() == null && System.currentTimeMillis() < end) { Thread.sleep(50); ShadowLooper.idleMainLooper() }
            check("no existeix" in message()) { message() }
        } finally { Rankings.direct = true }
    }
}
