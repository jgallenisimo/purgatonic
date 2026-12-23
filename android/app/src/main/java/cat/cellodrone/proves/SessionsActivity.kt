package cat.cellodrone.proves

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Mode Voluntari: la llista de seqüències (una sèrie curta d'acords per a una obra). */
class SessionsActivity : Activity() {
    private lateinit var listBox: LinearLayout
    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Drone.init(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(16)) }
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(listBox)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(10), px(16), px(16)); Celmat.bottomPanel(this) }
        bottom.addView(Button(this).apply {
            text = "+  Seqüència nova"; tag = Celmat.PRIMARY; textSize = 18f
            setOnClickListener { newSession() }
        }, LinearLayout.LayoutParams(-1, px(60)))
        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        screen.addView(bottom)
        setScreen(screen, mode = Modes.MANUAL)
        AboutMenu.showVersionInTitle(this)
        Celmat.style(findViewById(android.R.id.content))
    }

    override fun onResume() {
        super.onResume()
        fill()
    }

    private fun fill() {
        listBox.removeAllViews()
        val list = sessionStore(this).load()
        if (list.isEmpty()) listBox.addView(TextView(this).apply {
            text = "Encara no tens cap seqüència.\n\nUna seqüència és una sèrie curta d'acords per a una obra (per exemple, 4 o 5 acords en sol major). " +
                "Passes d'un a l'altre quan vols, amb un botó gros o amb un pedal de passar pàgines.\n\nCrea'n una amb «+ Seqüència nova»."
            tag = Celmat.MUTED; textSize = 16f; setPadding(px(4), px(8), px(4), 0)
        })
        list.forEachIndexed { i, s ->
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; isClickable = true }
            Celmat.card(card)
            card.setPadding(px(16), px(14), px(16), px(14))
            card.addView(TextView(this).apply { text = s.name; textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD) })
            card.addView(TextView(this).apply {
                text = if (s.chords.isEmpty()) "Sense acords" else s.chords.joinToString("  ·  ") { it.title() }
                tag = Celmat.MUTED; textSize = 14f; setPadding(0, px(4), 0, 0)
            })
            card.setOnClickListener { open(i) }
            listBox.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(if (i == 0) 0 else 10) })
        }
        Celmat.style(listBox)
    }

    /** La sessió que s'obre passa a ser la primera de la llista (la darrera feta servir, a dalt). */
    private fun open(i: Int) {
        val store = sessionStore(this)
        val list = store.load()
        if (i in list.indices && i > 0) { list.add(0, list.removeAt(i)); store.save(list) }
        startActivity(Intent(this, SessionActivity::class.java).putExtra("sessio", 0))
    }

    private fun newSession() = askName(this, "Seqüència nova", "") { name ->
        val store = sessionStore(this)
        val list = store.load()
        list.add(0, Session(name))
        store.save(list)
        startActivity(Intent(this, SessionActivity::class.java).putExtra("sessio", 0).putExtra("edita", true))
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        Modes.addSettings(menu)
        menu.add(android.view.Menu.NONE, 30, 0, "Importa un fitxer")
        AboutMenu.create(menu); return true
    }

    @Deprecated("API d'Activity sense AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 30 || resultCode != RESULT_OK) return
        val text = data?.data?.let { u -> runCatching { contentResolver.openInputStream(u)!!.use { it.readBytes().decodeToString() } }.getOrNull() }
        if (text == null || !importSession(this, text))
            android.widget.Toast.makeText(this, "Aquest fitxer no és una seqüència del mode Voluntari", android.widget.Toast.LENGTH_LONG).show()
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        if (Modes.handleSettings(this, item)) return true
        if (item.itemId == 30) {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, 30)
            return true
        }
        return AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
    }
}
