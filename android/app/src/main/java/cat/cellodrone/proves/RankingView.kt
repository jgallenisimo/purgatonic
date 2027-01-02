package cat.cellodrone.proves

import android.app.Activity
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Finestra del rànquing de l'afinador (Jordi, 29-12-2026): les 5 millors marques en absolut i, a sota, les 3
 * millors de cada nota. Cada marca porta una medalla amb la posició; tocar-la la comparteix.
 */
object RankingView {
    private val MEDALS = listOf(0xFFE0A526.toInt(), 0xFFA8A9AD.toInt(), 0xFFC07A3A.toInt())

    fun build(a: Activity, list: List<Record>, onShare: (Record, String) -> Unit): View {
        val d = a.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(px(18), px(18), px(18), px(6)) }

        box.addView(TextView(a).apply {
            text = "Les meves marques"; textSize = 24f; typeface = Celmat.font(a, 600); setTextColor(Celmat.ink(a))
        })
        box.addView(TextView(a).apply {
            text = "Temps seguit en verd (entre −0,5 i +0,5 cents). Toca una marca per compartir-la."
            textSize = 13f; typeface = Celmat.font(a); setTextColor(Celmat.muted(a)); setPadding(0, px(2), 0, px(10))
        })
        if (list.isEmpty()) {
            box.addView(TextView(a).apply {
                text = "Encara no hi ha cap marca. Activa el repte i mantén una nota en verd almenys 1 segon."
                textSize = 16f; typeface = Celmat.font(a); setTextColor(Celmat.ink(a)); setPadding(0, px(8), 0, px(12))
            })
            return ScrollView(a).apply { addView(box) }
        }

        fun section(title: String) = box.addView(TextView(a).apply {
            text = title.uppercase(); textSize = 12f; letterSpacing = 0.12f; typeface = Celmat.font(a, 600)
            setTextColor(Celmat.accent(a)); setPadding(0, px(14), 0, px(6))
        })

        fun row(pos: Int, r: Record, big: Boolean, place: String): View {
            val line = LinearLayout(a).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(px(10), px(if (big) 10 else 7), px(8), px(if (big) 10 else 7))
                background = GradientDrawable().apply {
                    cornerRadius = 14 * d
                    setColor(if (pos == 0 && big) 0x1FE0A526 else a.getColor(R.color.celmat_card))
                    setStroke(px(1), if (pos == 0 && big) 0x80E0A526.toInt() else a.getColor(R.color.celmat_line))
                }
                isClickable = true
                setOnClickListener { onShare(r, place) }
            }
            val size = px(if (big) 34 else 26)
            line.addView(TextView(a).apply {
                text = "${pos + 1}"; gravity = Gravity.CENTER; textSize = if (big) 16f else 13f
                typeface = Celmat.font(a, 600)
                setTextColor(if (pos < 3) 0xFFFFFFFF.toInt() else Celmat.muted(a))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (pos < 3) MEDALS[pos] else a.getColor(R.color.celmat_line))
                }
            }, LinearLayout.LayoutParams(size, size).apply { rightMargin = px(12) })
            val mid = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
            mid.addView(TextView(a).apply {
                text = r.seconds; textSize = if (big) 22f else 18f; typeface = Celmat.font(a, 600); setTextColor(Celmat.ink(a))
            })
            mid.addView(TextView(a).apply {
                text = listOfNotNull(if (big) r.note else null, if (r.target == "0") null else "objectiu ${r.target}", r.date).joinToString(" · ")
                textSize = 12f; typeface = Celmat.font(a); setTextColor(Celmat.muted(a))
            })
            line.addView(mid, LinearLayout.LayoutParams(0, -2, 1f))
            line.addView(ImageView(a).apply {
                setImageResource(android.R.drawable.ic_menu_share)
                imageTintList = android.content.res.ColorStateList.valueOf(Celmat.muted(a))
                contentDescription = "Comparteix"
            }, LinearLayout.LayoutParams(px(28), px(28)))
            return line
        }

        fun ordinal(n: Int) = when (n) { 1 -> "1r"; 2 -> "2n"; 3 -> "3r"; 4 -> "4t"; else -> "${n}è" }

        section("Absolut")
        Records.top(list).forEachIndexed { i, r ->
            box.addView(row(i, r, true, if (i == 0) "el meu rècord" else "${ordinal(i + 1)} del meu rànquing"),
                LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(6) })
        }
        section("Per nota")
        Records.byNote(list).forEach { (note, l) ->
            box.addView(TextView(a).apply {
                text = note; textSize = 17f; typeface = Celmat.font(a, 600); setTextColor(Celmat.ink(a)); setPadding(px(2), px(8), 0, px(4))
            })
            l.forEachIndexed { i, r ->
                box.addView(row(i, r, false, "${ordinal(i + 1)} amb el $note"),
                    LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = px(5) })
            }
        }
        return ScrollView(a).apply { addView(box) }
    }
}
