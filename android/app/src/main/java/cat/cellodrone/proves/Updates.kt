package cat.cellodrone.proves

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL

/**
 * Avís de versió nova. L'app no s'actualitza sola: mira a GitHub quina és l'última versió publicada i, si és
 * més nova que la instal·lada, la pantalla Lliure ho diu i ofereix baixar-la. És l'única connexió a internet de
 * l'app: no envia res, només demana l'adreça de l'última versió (la que Jordi publica com a «vX.Y»).
 */
object Updates {
    private const val LATEST = "https://github.com/jgallenisimo/purgatonic/releases/latest"
    const val APK = "https://github.com/jgallenisimo/purgatonic/releases/latest/download/Purgatonic.apk"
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
}
