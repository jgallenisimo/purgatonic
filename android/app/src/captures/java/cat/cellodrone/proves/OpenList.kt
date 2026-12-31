package cat.cellodrone.proves

import android.view.View
import android.view.ViewGroup
import android.widget.ListView
import android.widget.PopupWindow
import android.widget.TextView
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLooper

/** La llista d'un selector, oberta (ChoiceList): el títol, les opcions i la marcada. */
class OpenList(val window: PopupWindow) {
    private val views: List<View> = all(window.contentView.rootView)
    val list = views.filterIsInstance<ListView>().single()
    val title = views.filterIsInstance<TextView>().first { !inside(it, list) }.text.toString()
    val options = (0 until list.adapter.count).map { (list.adapter.getView(it, null, list) as TextView).text.toString() }
    val checked get() = list.checkedItemPosition
    fun pick(i: Int) { list.performItemClick(list, i, i.toLong()); ShadowLooper.idleMainLooper() }

    companion object {
        fun latest(): OpenList { ShadowLooper.idleMainLooper(); return OpenList(shadowOf(RuntimeEnvironment.getApplication()).latestPopupWindow) }
        private fun all(v: View): List<View> = listOf(v) + ((v as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { all(g.getChildAt(it)) } } ?: emptyList())
        private fun inside(v: View, p: View): Boolean { var x: Any? = v; while (x is View) { if (x === p) return true; x = x.parent }; return false }
    }
}
