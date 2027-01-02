package cat.cellodrone.proves

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem

/** Reptes d'afinació (Jordi, 30-12-2026): una nota, escales i arpegis. */
class ChallengesActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        fun door(title: String, about: String, art: DoorArt.Kind, screen: Class<out Activity>) =
            Doors.door(this, title, about, art, arrow = true) { startActivity(Intent(this, screen)) }
        setScreen(Doors.page(this, listOf(
            door("Una nota", "Aguanta-la en verd tant com puguis", DoorArt.Kind.NOTE, NoteChallengeActivity::class.java),
            door("Escales", "Puja i baixa sense sortir del verd", DoorArt.Kind.SCALE, ScaleActivity::class.java),
            door("Arpegis", "D'un en un o en seqüència", DoorArt.Kind.ARPEGGIO, ArpeggioActivity::class.java),
        ), last = android.widget.Button(this).apply {
            text = "🏆  Rànquings"; minHeight = (52 * resources.displayMetrics.density).toInt()
            setOnClickListener { startActivity(Intent(this@ChallengesActivity, RankingsActivity::class.java)) }
        }), section = Section.CHALLENGES)
        Celmat.style(findViewById(android.R.id.content))
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean { Modes.addSettings(menu); AboutMenu.create(this, menu); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        Modes.handleSettings(this, item) || AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
}
