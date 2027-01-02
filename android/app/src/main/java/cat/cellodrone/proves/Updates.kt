package cat.cellodrone.proves

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Avís de versió nova. L'app mira a GitHub quina és l'última versió publicada (la que Jordi publica com a «vX.Y»), sense
 * enviar-hi res, i si és més nova que la instal·lada, la pàgina inicial ho diu. Només si es toca el botó, es baixa aquí
 * mateix i s'obre la instal·lació d'Android, que sempre demana confirmació (Jordi, 2-1-2027).
 */
object Updates {
    private const val LATEST = "https://github.com/jgallenisimo/purgatonic/releases/latest"
    const val APK = "https://github.com/jgallenisimo/purgatonic/releases/latest/download/Purgatonic.apk"
    internal var source = APK                 // les proves en posen un de local
    private const val PREF_FOUND = "versio_nova"
    private const val PREF_ASKED = "versio_nova_mirada"
    private const val EVERY_MS = 6 * 3600 * 1000L

    /** «4.10» > «4.9»: es compara número a número. */
    fun isNewer(there: String, here: String): Boolean {
        val a = there.split('.').map { it.toIntOrNull() ?: 0 }
        val b = here.split('.').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    /** De «…/releases/tag/v4.4» treu «4.4». */
    fun versionFromLocation(location: String?): String? =
        location?.let { Regex("/tag/v?(\\d+(?:\\.\\d+)*)$").find(it.trimEnd('/'))?.groupValues?.get(1) }

    private fun prefs(c: Context) = c.getSharedPreferences("ajustos", Context.MODE_PRIVATE)
    private fun installed(c: Context) = AboutMenu.version(c)

    /** La versió nova ja trobada (encara que ara no hi hagi connexió), o null si la instal·lada és l'última. */
    fun known(c: Context): String? = prefs(c).getString(PREF_FOUND, null)?.takeIf { isNewer(it, installed(c)) }

    /** Mira a GitHub com a molt cada 6 hores, de fons. onNew es crida al fil principal si n'hi ha una de nova. */
    fun check(c: Context, onNew: (String) -> Unit) {
        val p = prefs(c)
        val now = System.currentTimeMillis()
        if (now - p.getLong(PREF_ASKED, 0) < EVERY_MS) return
        p.edit().putLong(PREF_ASKED, now).apply()
        val app = c.applicationContext
        Thread {
            val there = runCatching {
                val conn = URL(LATEST).openConnection() as HttpURLConnection
                conn.instanceFollowRedirects = false
                conn.connectTimeout = 10_000; conn.readTimeout = 10_000
                conn.setRequestProperty("User-Agent", "Purgatonic")
                try { conn.responseCode; versionFromLocation(conn.getHeaderField("Location")) } finally { conn.disconnect() }
            }.getOrNull()
            if (there == null) { p.edit().putLong(PREF_ASKED, 0).apply(); return@Thread }   // sense connexió: es torna a provar
            p.edit().putString(PREF_FOUND, there).apply()
            if (isNewer(there, installed(app))) Handler(Looper.getMainLooper()).post { onNew(there) }
        }.start()
    }

    // ---------------------------------------------------------------- baixar-la i instal·lar-la

    /** Percentatge baixat, o null si ara no es baixa res. */
    var progress: Int? = null; private set
    /** La pantalla que ho ensenya; done: true si ja es pot instal·lar, false si ha fallat, null mentre es baixa. Al fil principal. */
    var watcher: ((done: Boolean?) -> Unit)? = null

    fun file(c: Context) = File(File(c.cacheDir, "actualitzacio"), "Purgatonic.apk")
    fun clear(c: Context) { if (progress == null) file(c).parentFile?.deleteRecursively() }

    /** La versió de l'arxiu, només si és aquesta mateixa app, sencera i més nova que la instal·lada. La signatura la comprova Android. */
    private fun versionOf(c: Context, f: File): String? {
        if (!f.exists()) return null
        val there = c.packageManager.getPackageArchiveInfo(f.path, 0) ?: return null
        val here = c.packageManager.getPackageInfo(c.packageName, 0)
        return there.versionName?.takeIf { there.packageName == c.packageName && there.longVersionCode > here.longVersionCode }
    }
    /** Ja s'ha baixat abans (per exemple, si a la instal·lació s'ha dit que no). */
    fun ready(c: Context, version: String) = versionOf(c, file(c))?.let { !isNewer(version, it) } == true

    private const val MAX_BYTES = 100_000_000L

    fun download(c: Context) {
        if (progress != null) return
        progress = 0
        val app = c.applicationContext; val ui = Handler(Looper.getMainLooper())
        Thread {
            val to = file(app); val part = File(to.parentFile, "baixant.apk")
            val ok = runCatching {
                to.parentFile!!.mkdirs(); to.delete()
                val conn = URL(source).openConnection() as HttpURLConnection
                try {
                    conn.connectTimeout = 15_000; conn.readTimeout = 20_000
                    conn.setRequestProperty("User-Agent", "Purgatonic")
                    if (conn.responseCode != 200) throw IOException("resposta ${conn.responseCode}")
                    val total = conn.contentLengthLong; var got = 0L
                    conn.inputStream.use { from -> part.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = from.read(buf); if (n < 0) break
                            out.write(buf, 0, n); got += n
                            if (got > MAX_BYTES) throw IOException("massa gran")
                            val now = if (total > 0) (got * 100 / total).toInt().coerceAtMost(100) else 0
                            if (now != progress) ui.post { if (progress != null) { progress = now; watcher?.invoke(null) } }
                        }
                    } }
                    if (total > 0 && got != total) throw IOException("incompleta")
                } finally { conn.disconnect() }
                versionOf(app, part) != null && part.renameTo(to)
            }.getOrDefault(false)
            if (!ok) part.delete()
            ui.post { progress = null; watcher?.invoke(ok) }
        }.start()
    }

    /** Obre la instal·lació d'Android. El primer cop, el mateix Android demana permís per instal·lar des de Purgatònic. */
    @Suppress("DEPRECATION")
    fun installer() = android.content.Intent(android.content.Intent.ACTION_VIEW)
        .setDataAndType(ShareProvider.update(), ShareProvider.APK_TYPE).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
}
