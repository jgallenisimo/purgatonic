package cat.cellodrone.proves

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File

/**
 * Serveix, només per llegir, els fitxers que l'app vol compartir (sense AndroidX/FileProvider).
 * Els fitxers viuen a cache/compartir; l'app que els rep té permís temporal de lectura.
 */
class ShareProvider : ContentProvider() {
    companion object {
        private const val AUTHORITY = "cat.cellodrone.proves.compartir"
        const val APK_TYPE = "application/vnd.android.package-archive"
        private const val UPDATE = "actualitzacio.apk"
        /** La versió nova que s'ha baixat (Updates), perquè la llegeixi l'instal·lador d'Android. */
        fun update(): Uri = Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(UPDATE).build()

        fun publish(ctx: Context, name: String, content: String): Uri {
            val dir = File(ctx.cacheDir, "compartir").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, name).writeText(content)
            return Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(name).build()
        }

        /** Igual, per a fitxers binaris (la targeta en imatge del repte de l'afinador). */
        fun publishBytes(ctx: Context, name: String, bytes: ByteArray): Uri {
            val dir = File(ctx.cacheDir, "compartir").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            File(dir, name).writeBytes(bytes)
            return Uri.Builder().scheme("content").authority(AUTHORITY).appendPath(name).build()
        }
    }

    private fun fileFor(uri: Uri): File {
        if (uri.lastPathSegment == UPDATE) return Updates.file(context!!)
        val dir = File(context!!.cacheDir, "compartir")
        val f = File(dir, uri.lastPathSegment ?: "")
        require(f.canonicalFile.parentFile == dir.canonicalFile) { "Camí no permès" }
        return f
    }

    override fun onCreate() = true

    override fun getType(uri: Uri) = if (uri.lastPathSegment?.endsWith(".png") == true) "image/png" else if (uri.lastPathSegment == UPDATE) APK_TYPE else "application/json"

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        require(mode == "r") { "Només lectura" }
        return ParcelFileDescriptor.open(fileFor(uri), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, args: Array<out String>?, sort: String?): Cursor {
        val f = fileFor(uri)
        val cols = projection ?: arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE)
        return MatrixCursor(cols, 1).apply {
            addRow(cols.map { if (it == OpenableColumns.SIZE) f.length() else if (it == OpenableColumns.DISPLAY_NAME) f.name else null })
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, args: Array<out String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, args: Array<out String>?) = 0
}
