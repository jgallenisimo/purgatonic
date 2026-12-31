package cat.cellodrone.proves

import android.app.Activity
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Pàgina inicial (Jordi, 30-12-2026): tres targetes, Afinador, Drons i Reptes d'afinació. La classe es diu MainActivity
 * perquè la icona que ja hi ha a la pantalla del mòbil apunta aquí. La pantalla Lliure d'abans és FreeActivity.
 */
class MainActivity : Activity() {
    private lateinit var updateCard: LinearLayout
    private lateinit var updateText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Drone.init(this)
        val doors = Section.entries.map { s ->
            Doors.door(this, s.title, s.about, when (s) {
                Section.TUNER -> DoorArt.Kind.DIAL
                Section.DRONES -> DoorArt.Kind.WAVES
                Section.CHALLENGES -> DoorArt.Kind.SCALE
            }, when (s) {
                Section.TUNER -> Doors.Look.CARD
                Section.DRONES -> Doors.Look.DARK
                Section.CHALLENGES -> Doors.Look.ACCENT
            }) { startActivity(Intent(this, s.screen)) }
        }
        setScreen(Doors.page(this, doors, updateNotice()), home = true)
        AboutMenu.showVersionInTitle(this)
        Celmat.style(findViewById(android.R.id.content))
    }

    /** Avís de versió nova (Updates): amagat fins que n'hi ha una. */
    private fun updateNotice(): View {
        val d = resources.displayMetrics.density
        fun px(v: Int) = (v * d).toInt()
        updateText = TextView(this).apply { textSize = 16f; setTypeface(typeface, Typeface.BOLD) }
        updateCard = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; visibility = View.GONE }
        Celmat.card(updateCard)
        updateCard.setPadding(px(16), px(12), px(16), px(12))
        updateCard.addView(updateText)
        updateCard.addView(Button(this).apply {
            text = "Baixa-la"; tag = Celmat.PRIMARY
            setOnClickListener { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updates.APK))) } }
        }, LinearLayout.LayoutParams(-1, px(52)).apply { topMargin = px(8) })
        return updateCard
    }

    override fun onResume() {
        super.onResume()
        Updates.known(this)?.let { showUpdate(it) } ?: run { updateCard.visibility = View.GONE }
        Updates.check(this) { showUpdate(it) }
    }

    private fun showUpdate(v: String) {
        updateText.text = "Hi ha una versió nova de Purgatònic ($v)"
        updateCard.visibility = View.VISIBLE
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean { Modes.addSettings(menu); AboutMenu.create(this, menu); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        Modes.handleSettings(this, item) || AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
}
