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
    private lateinit var updateButton: Button
    private var resumed = false
    private var watcher: ((Boolean?) -> Unit)? = null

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
        updateButton = Button(this).apply { text = "Actualitza"; tag = Celmat.PRIMARY; setOnClickListener { update() } }
        updateCard.addView(updateButton, LinearLayout.LayoutParams(-1, px(52)).apply { topMargin = px(8) })
        return updateCard
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        watcher = { done ->
            Updates.known(this)?.let { showUpdate(it) }
            if (done == true && resumed) install()
            if (done == false) updateText.text = "No s'ha pogut baixar. Mira si tens internet i torna-ho a provar."
        }
        Updates.watcher = watcher
        Updates.known(this)?.let { showUpdate(it) } ?: run { updateCard.visibility = View.GONE; Updates.clear(this) }
        Updates.check(this) { showUpdate(it) }
    }

    override fun onPause() { super.onPause(); resumed = false }
    override fun onDestroy() { super.onDestroy(); if (Updates.watcher === watcher) Updates.watcher = null }

    private fun update() {
        val v = Updates.known(this) ?: return
        if (Updates.ready(this, v)) install() else { Updates.download(this); showUpdate(v) }
    }

    /** Si el mòbil no deixa obrir la instal·lació des d'aquí, es baixa pel navegador, com abans. */
    private fun install() {
        runCatching { startActivity(Updates.installer()) }.onFailure { runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Updates.APK))) } }
    }

    private fun showUpdate(v: String) {
        val p = Updates.progress
        updateButton.text = if (p != null) "Baixant… $p %" else if (Updates.ready(this, v)) "Instal·la-la" else "Actualitza"
        updateButton.isClickable = p == null       // no es desactiva: el percentatge s'ha de llegir bé
        updateText.text = "Hi ha una versió nova de Purgatònic ($v)"
        updateCard.visibility = View.VISIBLE
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean { Modes.addSettings(menu); AboutMenu.create(this, menu); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean =
        Modes.handleSettings(this, item) || AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
}
