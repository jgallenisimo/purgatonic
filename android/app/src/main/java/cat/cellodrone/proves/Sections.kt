package cat.cellodrone.proves

import android.app.Activity
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Les tres parts de l'app (Jordi, 30-12-2026): Afinador, Drons i Reptes d'afinació. La pàgina inicial (MainActivity) hi
 * porta amb tres targetes, i dins de cada part hi ha una barra fixa a baix per passar d'una a l'altra.
 */
enum class Section(val label: String, val title: String, val about: String, val icon: Int, val screen: Class<out Activity>) {
    TUNER("Afinador", "Afinador", "Toca una nota i mira com està afinada", R.drawable.ic_seccio_afinador, TunerActivity::class.java),
    DRONES("Drons", "Drons", "L'harmonia com a referència", R.drawable.ic_seccio_drons, FreeActivity::class.java),
    CHALLENGES("Reptes", "Reptes d'afinació", "Una nota, escales i arpegis", R.drawable.ic_seccio_reptes, ChallengesActivity::class.java);

    companion object {
        /** Barra fixa de baix. inner = pantalla de dins d'una part (un repte): tocar la part on ja s'és torna a la llista. */
        fun bar(a: Activity, current: Section, inner: Boolean): View {
            val d = a.resources.displayMetrics.density
            fun px(v: Int) = (v * d).toInt()
            val row = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; Celmat.bottomPanel(this); setPadding(0, px(1), 0, 0) }
            entries.forEach { s ->
                val on = s == current
                val item = LinearLayout(a).apply {
                    orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                    setPadding(0, px(7), 0, px(7))
                    isClickable = true; isFocusable = false      // el pedal fa de teclat: que no s'hi quedi el focus
                    isSelected = on; contentDescription = s.title
                    setOnClickListener { if (!on) go(a, s) else if (inner) a.finish() }
                }
                item.addView(ImageView(a).apply {
                    setImageResource(s.icon); scaleType = ImageView.ScaleType.CENTER
                    imageTintList = ColorStateList.valueOf(if (on) a.getColor(R.color.celmat_on_accent) else Celmat.muted(a))
                    if (on) background = GradientDrawable().apply { cornerRadius = 15 * d; setColor(Celmat.accent(a)) }
                }, LinearLayout.LayoutParams(px(60), px(30)))
                item.addView(TextView(a).apply {
                    text = s.label; textSize = 13f; gravity = Gravity.CENTER; maxLines = 1; tag = Celmat.KEEP
                    typeface = Celmat.font(a, if (on) 600 else 500)
                    setTextColor(if (on) Celmat.ink(a) else Celmat.muted(a))
                }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(2) })
                row.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
            }
            return row
        }

        private fun homeIntent(a: Activity) = Intent(a, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)

        /** Passa a una altra part. A sota sempre hi queda la pàgina inicial, i prou: enrere hi torna. */
        private fun go(a: Activity, target: Section) {
            a.startActivities(arrayOf(homeIntent(a), Intent(a, target.screen).addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)))
            a.finish()
            @Suppress("DEPRECATION") a.overridePendingTransition(0, 0)
        }

        /** Fletxa de dalt: d'un repte a la llista de reptes; de la resta, a la pàgina inicial. */
        fun up(a: Activity, inner: Boolean) {
            if (!inner) a.startActivity(homeIntent(a))
            a.finish()
        }
    }
}
