package cat.cellodrone.proves

import android.content.Context
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.Executors

/**
 * Rànquings privats amb codi (Jordi, 2-1-2027). Els crea qui té el rol de professorat i només hi entra qui en té el codi.
 * Cap marca no surt del mòbil si no es toca «Puja». El mòbil no es connecta al servidor fins que s'entra en un rànquing o
 * s'activa el rol: aleshores s'identifica amb una clau a l'atzar, que no diu res de qui el fa servir.
 */
object Rankings {
    internal var base = "https://purgatonic-ranquings.purgatonic.workers.dev/v1/"
    /** Només a les proves: ho fa tot al moment, sense fils. */
    internal var direct = false

    class Failure(val code: String) : Exception(code)

    /** Una prova, tal com l'escriu el servidor: E|to|tipus|octaves|dificultat, o A|to|número de l'arpegi|octaves|dificultat. */
    class Trial(val scale: Boolean, val root: Tonality.Root, val kind: String, val octaves: Int, val level: Scales.Level) {
        val key get() = "${if (scale) "E" else "A"}|${root.pc}|$kind|$octaves|${level.name.first()}"
        private val arp get() = Arpeggios.ALL.first { "${it.number}" == kind }
        val name: String get() = if (scale) "Escala de ${root.name.replaceFirstChar { it.uppercase() }} ${Scales.TYPES.first { it.code == kind }.name}"
            else arp.label(root).let { l -> "Arpegi de " + if (l.first().isDigit()) "${root.name.replaceFirstChar { it.uppercase() }} $l" else l.replaceFirstChar { it.uppercase() } }
        /** Sense dir si és escala o arpegi: ja ho diu el títol del grup. */
        val short: String get() = name.substringAfter(" de ").replaceFirstChar { it.uppercase() }
        /** El que tenen en comú les proves que van juntes: «Arpegis · 2 octaves · Principiant». */
        val group: String get() = "${if (scale) "Escales" else "Arpegis"} · $detail"
        val detail: String get() = "$octaves ${if (octaves == 1) "octava" else "octaves"} · ${level.name}"
    }

    fun parse(key: String): Trial? = runCatching {
        val p = key.split("|")
        Trial(p[0] == "E", Tonality.ROOTS[p[1].toInt()], p[2], p[3].toInt(), Scales.LEVELS.first { it.name.startsWith(p[4]) }).also { it.name }
    }.getOrNull()

    /** La prova on encaixa una marca, o null (una sèrie d'arpegis només hi entra arpegi per arpegi). */
    fun trialOf(r: Scales.Result): Trial? = runCatching {
        val p = r.key.split("|")
        if (p[0] == "arp") Arpeggios.arpOf(r.key)?.let { Trial(false, Tonality.ROOTS[p[2].toInt()], "${it.number}", p[4].toInt(), r.level) }
        else Trial(true, Tonality.ROOTS[p[1].toInt()], Scales.TYPES.first { it.code == p[0] }.code, p[3].toInt(), r.level)
    }.getOrNull()

    class Mine(val id: Int, val name: String, val joined: Boolean, val own: Boolean, val alias: String?, val approved: Boolean, val keys: Set<String>)

    // ---------------------------------------------------------------- el que es desa al mòbil

    private const val TOKEN = "ranquings_clau"
    private const val CACHE = "ranquings_inici"
    private const val QUEUE = "ranquings_cua"
    private fun prefs(c: Context) = c.applicationContext.getSharedPreferences("ajustos", Context.MODE_PRIVATE)

    fun active(c: Context) = prefs(c).contains(TOKEN)
    private fun token(c: Context): String = prefs(c).getString(TOKEN, null) ?: hex(32).also { prefs(c).edit().putString(TOKEN, it).commit() }
    private fun hex(bytes: Int) = ByteArray(bytes).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }

    private fun cache(c: Context) = runCatching { JSONObject(prefs(c).getString(CACHE, "{}")!!) }.getOrDefault(JSONObject())
    fun teacher(c: Context) = cache(c).optBoolean("teacher")
    fun master(c: Context) = cache(c).optBoolean("master")
    fun mine(c: Context): List<Mine> = (cache(c).optJSONArray("rankings") ?: JSONArray()).objects().map { r ->
        val ks = r.getJSONArray("keys")
        Mine(r.getInt("id"), r.getString("name"), r.getBoolean("joined"), r.getBoolean("mine"),
            if (r.isNull("alias")) null else r.getString("alias"), r.getBoolean("approved"), List(ks.length()) { ks.getString(it) }.toSet())
    }

    fun JSONArray.objects(): List<JSONObject> = List(length()) { getJSONObject(it) }

    // ---------------------------------------------------------------- servidor

    private val worker by lazy { Executors.newSingleThreadExecutor() }
    private val ui by lazy { Handler(Looper.getMainLooper()) }

    private fun post(c: Context, path: String, body: JSONObject): JSONObject {
        val conn = URL(base + path).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"; conn.doOutput = true; conn.instanceFollowRedirects = false
            conn.connectTimeout = 10_000; conn.readTimeout = 15_000
            conn.setRequestProperty("Authorization", "Bearer ${token(c)}")
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("User-Agent", "Purgatonic")
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            val status = conn.responseCode
            val text = (if (status < 400) conn.inputStream else conn.errorStream)?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val json = runCatching { JSONObject(text) }.getOrNull() ?: throw IOException("resposta $status")
            if (status == 200) return json
            throw if (status >= 500) IOException("servidor $status") else Failure(json.optString("error", "servidor"))
        } finally { conn.disconnect() }
    }

    /** Ho demana de fons i torna la resposta (o l'error, ja en paraules) a la pantalla. */
    fun call(c: Context, path: String, body: JSONObject = JSONObject(), failed: (String) -> Unit, done: (JSONObject) -> Unit) {
        val app = c.applicationContext
        fun work(): () -> Unit = try { post(app, path, body).let { r -> { done(r) } } } catch (e: Exception) { { failed(say(e)) } }
        if (direct) work()() else worker.execute { val end = work(); ui.post(end) }
    }

    /** Torna a llegir quins rànquings hi ha i quin rol es té. Sense clau (mai no s'hi ha entrat) no es connecta. */
    fun refresh(c: Context, failed: (String) -> Unit = {}, done: () -> Unit = {}) {
        if (!active(c)) { done(); return }
        flush(c)
        call(c, "inici", failed = failed) { prefs(c).edit().putString(CACHE, it.toString()).apply(); done() }
    }

    private fun say(e: Exception) = if (e !is Failure) "Ara no es pot connectar. Torna-ho a provar quan tinguis internet." else when (e.code) {
        "codi" -> "Aquest codi no existeix. Mira que estigui ben escrit."
        "massa_intents" -> "S'han provat massa codis. Espera una hora i torna-hi."
        "tancat" -> "Aquest rànquing ja no accepta ningú més."
        "ple" -> "Aquest rànquing és ple."
        "ofensiu" -> "Aquest nom no es pot fer servir. Tria'n un altre."
        "alies" -> "L'àlies ha de tenir entre 2 i 20 lletres o xifres."
        "nom" -> "El nom ha de tenir entre 2 i 30 lletres o xifres."
        "repetit" -> "En aquest rànquing ja hi ha algú amb aquest àlies. Tria'n un altre."
        "massa_aparells" -> "Aquest codi ja es fa servir en 3 aparells. Demana'n un de nou a en Jordi."
        "massa_marques" -> "Avui ja hi has pujat moltes marques. Torna-hi demà."
        "massa_ranquings" -> "Ja tens 30 rànquings. Esborra'n algun per crear-ne un de nou."
        "proves" -> "Un rànquing pot tenir fins a 60 proves."
        "no_encaixa" -> "El professorat ha canviat les proves d'aquest rànquing, i aquesta marca ja no hi encaixa."
        "data" -> "Aquesta marca és massa antiga, o el rellotge del mòbil no va a l'hora."
        "ha_canviat" -> "L'àlies ha canviat mentrestant. Torna'l a mirar."
        "permis", "no_existeix" -> "Ja no tens accés a aquest rànquing."
        else -> "No s'ha pogut fer. Torna-ho a provar."
    }

    // ---------------------------------------------------------------- pujar marques

    /** Els rànquings on encaixa alguna d'aquestes marques, amb les que hi encaixen. */
    fun fitting(c: Context, list: List<Scales.Result>): List<Pair<Mine, List<Scales.Result>>> =
        mine(c).filter { it.joined }.map { m -> m to list.filter { r -> trialOf(r)?.key in m.keys } }.filter { it.second.isNotEmpty() }

    private fun queue(c: Context) = runCatching { JSONArray(prefs(c).getString(QUEUE, "[]")) }.getOrDefault(JSONArray())

    /** Puja les marques. Si no hi ha connexió, queden a la cua i s'envien la propera vegada (uid: mai dos cops). */
    fun upload(c: Context, ranking: Int, list: List<Scales.Result>, done: (String?) -> Unit) {
        val body = JSONObject().put("ranking", ranking).put("marks", JSONArray().apply {
            list.forEach { r -> put(JSONObject().put("uid", hex(8)).put("key", trialOf(r)!!.key).put("percent", r.percent)
                .put("regularity", r.regularity).put("just", r.key.endsWith("|N")).put("at", r.at)) }
        })
        val app = c.applicationContext
        fun work(): String? = try { post(app, "puja", body); null } catch (e: Failure) { say(e) } catch (e: Exception) {
            prefs(app).edit().putString(QUEUE, queue(app).put(body).toString()).commit(); WAITING }
        if (direct) done(work()) else worker.execute { val end = work(); ui.post { done(end) } }
    }
    const val WAITING = "Ara no hi ha connexió. S'enviarà sola quan n'hi hagi."

    private fun flush(c: Context) {
        val app = c.applicationContext
        fun work() {
            val left = JSONArray()
            queue(app).objects().forEach { b -> try { post(app, "puja", b) } catch (_: Failure) { /* ja no hi cap: es deixa córrer */ } catch (_: Exception) { left.put(b) } }
            prefs(app).edit().putString(QUEUE, left.toString()).commit()
        }
        if (queue(app).length() > 0) if (direct) work() else worker.execute { work() }
    }

    private val WORDS = listOf("Pizzicato", "Clau de Fa", "Arc veloç", "Corxera", "Gran Bassista", "Sordina", "Vibrato", "Harmònic", "Calderó", "Semifusa",
        "Clau de Do", "Contrapunt", "Diapasó", "Spiccato", "Pont i ànima", "Colofònia", "Síncope", "Tercera Major", "Quinta Justa", "Da Capo", "Allegro", "Cadència", "Staccato", "Ostinato")
    fun suggestion(not: String) = WORDS.filter { it != not }.random()
}
