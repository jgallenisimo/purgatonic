package cat.cellodrone.proves

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Rànquing dels reptes d'escales i d'arpegis: les 5 millors marques de cada dificultat, amb medalles. Tocar-ne una la
 * comparteix. header: el que es posa a dalt per triar quines marques es veuen (als arpegis, un rànquing per a cada arpegi
 * i un per a cada quantitat); rep la funció que les filtra.
 */
object ScaleRankingView {
    private val MEDALS = listOf(0xFFE0A526.toInt(), 0xFFA8A9AD.toInt(), 0xFFC07A3A.toInt())
    const val TOP = 5

    fun top(list: List<Scales.Result>, level: Scales.Level) =
        list.filter { it.level.name == level.name }.sortedWith(compareByDescending<Scales.Result> { it.percent }.thenBy { it.at }).take(TOP)

    fun build(a: Activity, list: List<Scales.Result>, subtitle: String = "Les teves millors escales de cada dificultat. Toca una marca per compartir-la.",
              empty: String = "Encara no hi ha cap marca. Fes una escala sencera, pujant i baixant.", header: ((LinearLayout, show: ((Scales.Result) -> Boolean) -> Unit) -> Unit)? = null,
              onShare: (Scales.Result, Boolean) -> Unit): View {
        val d = a.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(px(18), px(18), px(18), px(6)) }
        box.addView(TextView(a).apply { text = "Les meves marques"; textSize = 24f; typeface = Celmat.font(a, 600); setTextColor(Celmat.ink(a)) })
        box.addView(TextView(a).apply {
            text = subtitle
            textSize = 13f; typeface = Celmat.font(a); setTextColor(Celmat.muted(a)); setPadding(0, px(2), 0, px(10))
        })
        val rows = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
        if (header != null) header(box) { show -> fill(a, rows, list.filter(show), empty, onShare) }
        else fill(a, rows, list, empty, onShare)
        box.addView(rows)
        return ScrollView(a).apply { addView(box) }
    }

    private fun fill(a: Activity, box: LinearLayout, list: List<Scales.Result>, empty: String, onShare: (Scales.Result, Boolean) -> Unit) {
        val d = a.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        box.removeAllViews()
        if (list.isEmpty()) {
            box.addView(TextView(a).apply {
                text = empty
                textSize = 16f; typeface = Celmat.font(a); setTextColor(Celmat.ink(a)); setPadding(0, px(8), 0, px(12))
            })
            return
        }
        fun row(pos: Int, r: Scales.Result): View {
            val line = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(px(10), px(9), px(8), px(9))
                background = GradientDrawable().apply {
                    cornerRadius = 14 * d
                    setColor(if (pos == 0) 0x1FE0A526 else a.getColor(R.color.celmat_card))
                    setStroke(px(1), if (pos == 0) 0x80E0A526.toInt() else a.getColor(R.color.celmat_line))
                }
                isClickable = true
                setOnClickListener { onShare(r, pos == 0) }
            }
            line.addView(TextView(a).apply {
                text = "${pos + 1}"; gravity = Gravity.CENTER; textSize = 15f; typeface = Celmat.font(a, 600)
                setTextColor(if (pos < 3) 0xFFFFFFFF.toInt() else Celmat.muted(a))
                background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(if (pos < 3) MEDALS[pos] else a.getColor(R.color.celmat_line)) }
            }, LinearLayout.LayoutParams(px(32), px(32)).apply { rightMargin = px(12) })
            val mid = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
            // Als arpegis, el nom a dalt i les octaves a baix, perquè hi càpiguen (quants n'hi ha ja ho diu el selector).
            val one = Arpeggios.nameAndOctaves(r) ?: Arpeggios.categoryOf(r.key)?.let { r.title.substringBefore(" · ") to r.title.substringAfterLast(" · ") }
            mid.addView(TextView(a).apply { text = "${r.percent} %  ·  ${one?.first ?: r.title}"; textSize = 17f; typeface = Celmat.font(a, 600); setTextColor(Celmat.ink(a)) })
            mid.addView(TextView(a).apply {
                text = (one?.let { "${it.second} · " } ?: "") + tuningName(r.key.endsWith("|N")) + " · " + r.date + if (r.detail.isNotEmpty()) "\n${r.detail}" else ""
                textSize = 12f; typeface = Celmat.font(a); setTextColor(Celmat.muted(a))
            })
            line.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(ImageView(a).apply {
                setImageResource(android.R.drawable.ic_menu_share)
                imageTintList = android.content.res.ColorStateList.valueOf(Celmat.muted(a)); contentDescription = "Comparteix"
            }, LinearLayout.LayoutParams(px(28), px(28)))
            return line
        }
        Scales.LEVELS.forEach { lv ->
            val l = top(list, lv)
            if (l.isEmpty()) return@forEach
            box.addView(TextView(a).apply {
                text = "${lv.name} · ±${Scales.fmt(lv.cents)}".uppercase(); textSize = 12f; letterSpacing = 0.12f; typeface = Celmat.font(a, 600)
                setTextColor(Celmat.accent(a)); setPadding(0, px(14), 0, px(6))
            })
            l.forEachIndexed { i, r -> box.addView(row(i, r), LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(6) }) }
        }
    }
}
