package cat.cellodrone.proves

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowPopupMenu

/** Manual: els tres botons de dalt ensenyen el que sona i cadascun obre les seves opcions. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi")
class SequenceOptionsTest {
    private fun buttons(v: View): List<Button> = when (v) {
        is Button -> listOf(v)
        is ViewGroup -> (0 until v.childCount).flatMap { buttons(v.getChildAt(it)) }
        else -> emptyList()
    }

    @Test fun threeButtons() {
        val main = Robolectric.buildActivity(FreeActivity::class.java).setup().get()
        sessionStore(main).save(listOf(Session("Prova", mutableListOf(Chord(7, Chords.byCode("M"))))))
        Drone.setTuning(true); Drone.setA4(442.0); Drone.setTimbre(Timbre.PURE)
        val a = Robolectric.buildActivity(SessionActivity::class.java, Intent(main, SessionActivity::class.java).putExtra("sessio", 0)).setup().get()
        fun top() = buttons(a.window.decorView).filter { it.text.endsWith("▾") }
        fun pick(button: Int, option: Int): List<String> {
            top()[button].performClick()
            val menu = ShadowPopupMenu.getLatestPopupMenu().menu
            val names = (0 until menu.size()).map { (if (menu.getItem(it).isChecked) "*" else "") + menu.getItem(it).title }
            shadowOf(ShadowPopupMenu.getLatestPopupMenu()).onMenuItemClickListener.onMenuItemClick(menu.getItem(option))
            ShadowLooper.idleMainLooper()
            return names
        }
        assertEquals(listOf("Justa ▾", "Pur ▾", "442 ▾"), top().map { it.text.toString() })
        assertEquals(listOf("Temperada", "*Justa"), pick(0, 0))
        assertEquals(listOf("*Pur", "Càlid", "Orgue"), pick(1, 2))
        assertEquals(listOf("440", "441", "*442"), pick(2, 0))
        assertEquals(listOf("Temperada ▾", "Orgue ▾", "440 ▾"), top().map { it.text.toString() })
        assertEquals(listOf(false, Timbre.ORGAN, 440.0), listOf(Drone.natural, Drone.timbre, Drone.a4))
    }
}
