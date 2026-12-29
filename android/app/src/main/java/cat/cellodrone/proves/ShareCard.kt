package cat.cellodrone.proves

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader

/**
 * Targeta en imatge per compartir una marca del repte de l'afinador (Jordi, 29-12-2026): negra i daurada, amb el
 * remolí, el temps en gran, la nota, la posició, el dia i l'hora. Una imatge no es pot canviar escrivint, com un text.
 */
object ShareCard {
    const val W = 1080
    const val H = 1350
    private const val GOLD_LIGHT = 0xFFFFE6A0.toInt()
    private const val GOLD = 0xFFE0A526.toInt()
    private const val GOLD_DARK = 0xFFA87410.toInt()

    fun render(c: Context, r: Record, place: String?): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawColor(0xFF0B0B0B.toInt())
        // Resplendor daurada suau darrere del temps
        cv.drawCircle(W / 2f, 700f, 620f, Paint().apply {
            shader = RadialGradient(W / 2f, 700f, 620f, 0x33E0A526, 0x00000000, Shader.TileMode.CLAMP)
        })
        // Marc daurat
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6f
            shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), intArrayOf(GOLD_LIGHT, GOLD_DARK, GOLD_LIGHT), null, Shader.TileMode.CLAMP)
        }
        cv.drawRoundRect(RectF(40f, 40f, W - 40f, H - 40f), 48f, 48f, frame)

        fun text(size: Float, weight: Int, color: Int, spacing: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size; typeface = Celmat.font(c, weight); textAlign = Paint.Align.CENTER; this.color = color; letterSpacing = spacing
        }
        val cx = W / 2f

        // Remolí sobre un disc clar (el dibuix és negre i taronja)
        cv.drawCircle(cx, 220f, 105f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF4F2F0.toInt() })
        // Sempre els colors del tema clar: en mode fosc el remolí és clar i no es veuria sobre el disc clar.
        val light = c.createConfigurationContext(android.content.res.Configuration(c.resources.configuration).apply {
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or android.content.res.Configuration.UI_MODE_NIGHT_NO
        })
        light.getDrawable(R.drawable.ic_launcher_foreground)?.let { d ->
            d.setBounds((cx - 160).toInt(), 60, (cx + 160).toInt(), 380); d.draw(cv)
        }
        cv.drawText("PURGATÒNIC", cx, 400f, text(40f, 600, GOLD, 0.3f))
        cv.drawText("Repte de l'afinador", cx, 452f, text(34f, 400, 0xFFB5B0A8.toInt()))

        // Posició
        val title = when {
            place == null -> "Marca"
            place == "el meu rècord" -> "🏆  Rècord"
            else -> place.replaceFirstChar { it.uppercase() }.replace("del meu", "del")
        }
        cv.drawText(title, cx, 570f, text(58f, 600, GOLD_LIGHT))

        // Temps
        val time = text(250f, 600, GOLD).apply {
            shader = LinearGradient(0f, 590f, 0f, 790f, intArrayOf(GOLD_LIGHT, GOLD, GOLD_DARK), null, Shader.TileMode.CLAMP)
        }
        val num = r.seconds.removeSuffix(" s")
        val unit = text(90f, 400, GOLD).apply { textAlign = Paint.Align.LEFT }
        time.textAlign = Paint.Align.LEFT
        val start = cx - (time.measureText(num) + 24f + unit.measureText("s")) / 2
        cv.drawText(num, start, 800f, time)
        cv.drawText("s", start + time.measureText(num) + 24f, 800f, unit)

        cv.drawText("seguits en verd", cx, 890f, text(40f, 400, 0xFFE8E4DE.toInt()))

        // Nota
        val ref = if (r.target == "0") "afinat" else "objectiu ${r.target} cents"
        cv.drawText(r.note, cx, 1000f, text(96f, 600, 0xFFFFFFFF.toInt()))
        cv.drawText("$ref  ·  entre −0,5 i +0,5 cents", cx, 1055f, text(34f, 400, 0xFFB5B0A8.toInt()))

        // Peu: data i text a l'esquerra, QR per baixar l'app a la dreta
        cv.drawLine(90f, 1105f, W - 90f, 1105f, Paint().apply { color = GOLD_DARK; strokeWidth = 2f })
        fun left(size: Float, weight: Int, color: Int) = text(size, weight, color).apply { textAlign = Paint.Align.LEFT }
        cv.drawText(r.date, 90f, 1180f, left(38f, 400, 0xFFE8E4DE.toInt()))
        cv.drawText("No tens aquest repte? Actualitza Purgatònic.", 90f, 1228f, left(28f, 400, 0xFF8C8780.toInt()))
        cv.drawText("Escaneja el codi per baixar-la", 90f, 1268f, left(28f, 600, GOLD))
        drawQr(cv, DOWNLOAD, RectF(W - 90f - 165f, 1125f, W - 90f, 1290f))
        return bmp
    }

    const val DOWNLOAD = "https://jgallenisimo.github.io/purgatonic/instala/"

    /** QR sobre fons clar (amb marge), perquè es llegeixi bé encara que la targeta sigui fosca. */
    private fun drawQr(cv: Canvas, text: String, box: RectF) {
        val m = com.google.zxing.qrcode.QRCodeWriter().encode(text, com.google.zxing.BarcodeFormat.QR_CODE, 0, 0,
            mapOf(com.google.zxing.EncodeHintType.MARGIN to 0, com.google.zxing.EncodeHintType.ERROR_CORRECTION to com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.M))
        cv.drawRoundRect(box, 14f, 14f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF4F2F0.toInt() })
        val pad = 12f
        val cell = (box.width() - 2 * pad) / m.width
        val ink = Paint().apply { color = 0xFF111111.toInt() }
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y))
            cv.drawRect(box.left + pad + x * cell, box.top + pad + y * cell, box.left + pad + (x + 1) * cell + 0.5f, box.top + pad + (y + 1) * cell + 0.5f, ink)
    }

    fun png(c: Context, r: Record, place: String?): ByteArray =
        java.io.ByteArrayOutputStream().also { render(c, r, place).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
