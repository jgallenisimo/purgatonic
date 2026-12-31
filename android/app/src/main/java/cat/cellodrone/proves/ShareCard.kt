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

    /**
     * Estil de la targeta. El repte d'escales en té un per dificultat, pensat per a cada edat (Jordi, 30-12-2026):
     * Principiant 10-12 anys, Intermedi 12-14, Avançat 14-16, Virtuós 16 o més. El de l'afinador és el Virtuós.
     */
    class Theme(
        val bgTop: Int, val bgBottom: Int, val glow: Int, val frame: IntArray, val brand: Int, val subtitle: Int,
        val title: Int, val big: IntArray, val text: Int, val muted: Int, val accent: Int, val starOff: Int,
        val line: Int, val decor: String = "",
    )
    val VIRTUOS = Theme(0xFF0B0B0B.toInt(), 0xFF0B0B0B.toInt(), 0x33E0A526, intArrayOf(GOLD_LIGHT, GOLD_DARK, GOLD_LIGHT), GOLD,
        0xFFB5B0A8.toInt(), GOLD_LIGHT, intArrayOf(GOLD_LIGHT, GOLD, GOLD_DARK), 0xFFE8E4DE.toInt(), 0xFF8C8780.toInt(), GOLD,
        0xFF3A3530.toInt(), GOLD_DARK)
    private val PRINCIPIANT = Theme(0xFF38B6F0.toInt(), 0xFF7A4FD0.toInt(), 0x40FFFFFF, intArrayOf(-1, 0xFFFFF176.toInt(), -1), -1,
        0xFFEAF6FF.toInt(), -1, intArrayOf(0xFFFFF59D.toInt(), 0xFFFFD54F.toInt(), 0xFFFF9800.toInt()), -1, 0xFFE3E0FF.toInt(),
        0xFFFFE066.toInt(), 0x55FFFFFF, 0x99FFFFFF.toInt(), "confeti")
    private val INTERMEDI = Theme(0xFF6FE0A8.toInt(), 0xFF064A3C.toInt(), 0x40FFFFFF, intArrayOf(-1, 0xFFB9F6CA.toInt(), -1), -1,
        0xFFE3FCEC.toInt(), -1, intArrayOf(-1, 0xFFE8FFF0.toInt(), 0xFFB9F6CA.toInt()), -1, 0xFFCDEFD9.toInt(), 0xFFFFF59D.toInt(),
        0x55FFFFFF, 0x99FFFFFF.toInt(), "ones")
    private val AVANCAT = Theme(0xFF0A1030.toInt(), 0xFF1A2C60.toInt(), 0x3300E5FF, intArrayOf(0xFF00E5FF.toInt(), 0xFF6C5CFF.toInt(), 0xFF00E5FF.toInt()),
        0xFF00E5FF.toInt(), 0xFFA9B8E8.toInt(), 0xFFB8F6FF.toInt(), intArrayOf(0xFFB8F6FF.toInt(), 0xFF00E5FF.toInt(), 0xFF5A7BFF.toInt()),
        0xFFE6ECFF.toInt(), 0xFF8C9AC8.toInt(), 0xFF00E5FF.toInt(), 0xFF26355F.toInt(), 0xFF00B8D4.toInt(), "linies")
    /** Llegenda: negre i platí amb llum violeta. */
    private val LLEGENDA = Theme(0xFF07060F.toInt(), 0xFF1C0F33.toInt(), 0x449B6BFF, intArrayOf(0xFFF2F4F8.toInt(), 0xFF9B6BFF.toInt(), 0xFFF2F4F8.toInt()),
        0xFFE6E8EE.toInt(), 0xFFB9B3D6.toInt(), 0xFFF2F4F8.toInt(), intArrayOf(-1, 0xFFD9DCE6.toInt(), 0xFF9AA0B4.toInt()),
        0xFFE9E6F5.toInt(), 0xFF8E87AE.toInt(), 0xFFC9B6FF.toInt(), 0xFF2E2448.toInt(), 0xFF6A4FC0.toInt(), "estrelles")
    fun theme(level: Scales.Level) = when (Scales.LEVELS.indexOf(level)) { 0 -> PRINCIPIANT; 1 -> INTERMEDI; 2 -> AVANCAT; else -> VIRTUOS }   // Llegenda (16+): negre i or

    private fun text(c: Context, size: Float, weight: Int, color: Int, spacing: Float = 0f) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size; typeface = Celmat.font(c, weight); textAlign = Paint.Align.CENTER; this.color = color; letterSpacing = spacing
    }

    /** Fons, marc, remolí i nom de l'app, comuns a totes les targetes. */
    private fun base(c: Context, subtitle: String, th: Theme = VIRTUOS): Pair<Bitmap, Canvas> {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, W * 0.6f, H.toFloat(), th.bgTop, th.bgBottom, Shader.TileMode.CLAMP) })
        decor(cv, th)
        // Resplendor suau darrere del número
        cv.drawCircle(W / 2f, 700f, 620f, Paint().apply {
            shader = RadialGradient(W / 2f, 700f, 620f, th.glow, 0x00000000, Shader.TileMode.CLAMP)
        })
        // Marc
        val frame = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 6f
            shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), th.frame, null, Shader.TileMode.CLAMP)
        }
        cv.drawRoundRect(RectF(40f, 40f, W - 40f, H - 40f), 48f, 48f, frame)

        fun text(size: Float, weight: Int, color: Int, spacing: Float = 0f) = text(c, size, weight, color, spacing)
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
        cv.drawText("PURGATÒNIC", cx, 400f, text(40f, 600, th.brand, 0.3f))
        cv.drawText(subtitle, cx, 452f, text(34f, 400, th.subtitle))
        return bmp to cv
    }

    /** Detalls de fons de cada estil: confeti, ones o línies. */
    private fun decor(cv: Canvas, th: Theme) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val rnd = java.util.Random(11)
        when (th.decor) {
            "confeti" -> {
                val colors = intArrayOf(0xFFFFE066.toInt(), 0xFFFF7AB6.toInt(), 0xFF7CF29C.toInt(), -1, 0xFFFFA94D.toInt())
                repeat(70) {
                    val x = rnd.nextFloat() * W; val y = rnd.nextFloat() * H
                    if (y in 470f..1100f && x in 200f..880f) return@repeat          // el centre queda net
                    p.color = colors[it % colors.size]; p.alpha = 150
                    cv.save(); cv.rotate(rnd.nextFloat() * 180, x, y)
                    if (it % 3 == 0) cv.drawCircle(x, y, 9f, p) else cv.drawRoundRect(RectF(x - 14f, y - 5f, x + 14f, y + 5f), 4f, 4f, p)
                    cv.restore()
                }
            }
            "ones" -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = 4f; p.color = 0x30FFFFFF
                for (k in 0 until 9) {
                    val path = android.graphics.Path(); val y0 = 120f + k * 140f
                    path.moveTo(0f, y0)
                    var x = 0f; while (x < W) { path.quadTo(x + 90f, y0 - 50f, x + 180f, y0); path.quadTo(x + 270f, y0 + 50f, x + 360f, y0); x += 360f }
                    cv.drawPath(path, p)
                }
            }
            "estrelles" -> {
                p.style = Paint.Style.FILL
                repeat(120) {
                    val x = rnd.nextFloat() * W; val y = rnd.nextFloat() * H
                    p.color = if (it % 4 == 0) 0x99C9B6FF.toInt() else 0x66FFFFFF
                    cv.drawCircle(x, y, if (it % 9 == 0) 3.5f else 1.8f, p)
                }
            }
            "linies" -> {
                p.strokeWidth = 2f; p.color = 0x2200E5FF
                var x = -H.toFloat(); while (x < W) { cv.drawLine(x, H.toFloat(), x + H, 0f, p); x += 70f }
                p.color = 0x5500E5FF; p.style = Paint.Style.FILL
                repeat(40) { cv.drawCircle(rnd.nextFloat() * W, rnd.nextFloat() * H, 2.5f, p) }
            }
        }
    }

    /** Peu: data i text a l'esquerra, QR per baixar l'app a la dreta. */
    private fun footer(c: Context, cv: Canvas, date: String, th: Theme = VIRTUOS) {
        fun left(size: Float, weight: Int, color: Int) = text(c, size, weight, color).apply { textAlign = Paint.Align.LEFT }
        cv.drawLine(90f, 1105f, W - 90f, 1105f, Paint().apply { color = th.line; strokeWidth = 2f })
        cv.drawText(date, 90f, 1180f, left(38f, 400, th.text))
        cv.drawText("No tens aquest repte? Actualitza Purgatònic.", 90f, 1228f, left(28f, 400, th.muted))
        cv.drawText("Escaneja el codi per baixar-la", 90f, 1268f, left(28f, 600, th.accent))
        drawQr(cv, DOWNLOAD, RectF(W - 90f - 165f, 1125f, W - 90f, 1290f))
    }

    private fun bigGold(c: Context, size: Float, top: Float, bottom: Float, th: Theme = VIRTUOS) = text(c, size, 600, GOLD).apply {
        shader = LinearGradient(0f, top, 0f, bottom, th.big, null, Shader.TileMode.CLAMP)
    }

    fun render(c: Context, r: Record, place: String?): Bitmap {
        val (bmp, cv) = base(c, "Repte de l'afinador")
        fun text(size: Float, weight: Int, color: Int, spacing: Float = 0f) = text(c, size, weight, color, spacing)
        val cx = W / 2f

        // Posició
        val title = when {
            place == null -> "Marca"
            place == "el meu rècord" -> "🏆  Rècord"
            else -> place.replaceFirstChar { it.uppercase() }.replace("del meu", "del")
        }
        cv.drawText(title, cx, 570f, text(58f, 600, GOLD_LIGHT))

        // Temps
        val time = bigGold(c, 250f, 590f, 790f)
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

        footer(c, cv, r.date)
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

    /** Targeta del repte d'escales: l'escala, el percentatge en verd, les estrelles i la dificultat. */
    fun renderScale(c: Context, r: Scales.Result, best: Boolean): Bitmap {
        val th = theme(r.level)
        val (bmp, cv) = base(c, if (Arpeggios.categoryOf(r.key) != null) "Repte d'arpegis" else "Repte d'escales", th)
        val cx = W / 2f
        val (title, detail) = Arpeggios.nameAndOctaves(r) ?: (r.title to r.detail)
        val named = detail.isNotEmpty()          // arpegis: a sota, quins, o les octaves si és un de sol
        cv.drawText(if (best) "🏆  $title" else title, cx, if (named) 538f else 560f, text(c, if (named) 48f else 52f, 600, th.title))
        if (named) cv.drawText(detail, cx, 592f, text(c, 36f, 400, th.text))
        val num = "${r.percent}"
        val big = bigGold(c, 250f, 590f, 790f, th).apply { textAlign = Paint.Align.LEFT; setShadowLayer(18f, 0f, 6f, 0x40000000) }
        val unit = text(c, 110f, 400, th.big[1]).apply { textAlign = Paint.Align.LEFT }
        val start = cx - (big.measureText(num) + 16f + unit.measureText("%")) / 2
        cv.drawText(num, start, 800f, big)
        cv.drawText("%", start + big.measureText(num) + 16f, 800f, unit)
        cv.drawText("del temps en verd", cx, 880f, text(c, 40f, 400, th.text))
        val sp = text(c, 86f, 400, th.accent).apply { textAlign = Paint.Align.LEFT; setShadowLayer(10f, 0f, 3f, 0x30000000) }
        val step = sp.measureText("★ ")
        var x = cx - (step * (Scales.STARS - 1) + sp.measureText("★")) / 2
        (0 until Scales.STARS).forEach { i ->
            sp.color = if (i < r.stars) th.accent else th.starOff
            cv.drawText("★", x, 990f, sp); x += step
        }
        cv.drawText("Afinació ${tuningName(r.key.endsWith("|N")).lowercase()} · ${r.level.label}", cx, 1060f, text(c, 34f, 400, th.subtitle))
        footer(c, cv, r.date, th)
        return bmp
    }

    fun scalePng(c: Context, r: Scales.Result, best: Boolean): ByteArray =
        java.io.ByteArrayOutputStream().also { renderScale(c, r, best).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()

    fun png(c: Context, r: Record, place: String?): ByteArray =
        java.io.ByteArrayOutputStream().also { render(c, r, place).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
}
