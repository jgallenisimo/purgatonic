package cat.cellodrone.proves

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.CheckedTextView
import android.widget.ListPopupWindow
import android.widget.ListView
import android.widget.TextView

/**
 * La llista que surt en tocar qualsevol selector (Jordi, 31-12-2026): a dalt, en gris i petit, què s'hi tria («Afinació»), i a
 * sota les opcions amb la triada marcada. El títol no es mou encara que la llista sigui llarga i es llisqui.
 */
object ChoiceList {
    fun show(anchor: View, what: String, options: List<String>, current: Int, pick: (Int) -> Unit): ListPopupWindow {
        val c = anchor.context; val d = c.resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        val title = TextView(c).apply {
            text = what; textSize = 13f; typeface = Celmat.font(c, 500); setTextColor(Celmat.muted(c)); gravity = Gravity.CENTER_VERTICAL
            setPadding(px(16), px(12), px(16), px(4)); maxLines = 1
            if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
        }
        val rows = object : BaseAdapter() {
            override fun getCount() = options.size
            override fun getItem(i: Int) = options[i]
            override fun getItemId(i: Int) = i.toLong()
            override fun getView(i: Int, old: View?, parent: ViewGroup?): View = (old as? CheckedTextView ?: CheckedTextView(c).apply {
                textSize = 17f; gravity = Gravity.CENTER_VERTICAL; minHeight = px(48); setPadding(px(16), px(6), px(16), px(6))
                setTextColor(Celmat.ink(c))
                val mark = c.obtainStyledAttributes(intArrayOf(android.R.attr.listChoiceIndicatorSingle))
                checkMarkDrawable = mark.getDrawable(0); mark.recycle()
            }).apply { text = options[i]; typeface = Celmat.font(c, if (i == current) 600 else 400) }
        }
        // Tan ampla com l'opció més llarga, i com a mínim com el selector.
        val free = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val widest = (options.indices.map { rows.getView(it, null, null) } + title).maxOf { it.measure(free, free); it.measuredWidth }
        val most = c.resources.displayMetrics.widthPixels - px(32)
        return ListPopupWindow(c).apply {
            anchorView = anchor; isModal = true
            setPromptView(title); promptPosition = ListPopupWindow.POSITION_PROMPT_ABOVE
            setAdapter(rows)
            // Fons propi: alguns mòbils canvien els colors dels desplegables del sistema.
            setBackgroundDrawable(android.graphics.drawable.LayerDrawable(arrayOf(android.graphics.drawable.GradientDrawable().apply {
                cornerRadius = 12 * d; setColor(c.getColor(R.color.celmat_card)); setStroke(px(1), c.getColor(R.color.celmat_line))
            })).apply { setPadding(0, 0, 0, px(6)) })
            setContentWidth(maxOf(widest + px(8), anchor.width).coerceAtMost(most))
            setOnItemClickListener { _, _, i, _ -> dismiss(); pick(i) }
            show()
            listView?.run { choiceMode = ListView.CHOICE_MODE_SINGLE; setItemChecked(current, true); setSelection(maxOf(0, current - 2)) }
        }
    }
}
