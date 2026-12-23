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

/** Llista de sessions: cada una és una sèrie curta d'acords per a una obra. */
class SessionsActivity : Activity() {
    private lateinit var listBox: LinearLayout
    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Drone.init(this)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(16)) }
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(listBox)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(10), px(16), px(16)); Celmat.bottomPanel(this) }
        bottom.addView(Button(this).apply {
            text = "+  Sessió nova"; tag = Celmat.PRIMARY; textSize = 18f
            setOnClickListener { newSession() }
        }, LinearLayout.LayoutParams(-1, px(60)))
        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        screen.addView(bottom)
        applySystemBarPadding(screen)
        setContentView(screen)
    }

    override fun onResume() {
        super.onResume()
        fill()
    }

    private fun fill() {
        listBox.removeAllViews()
        val list = sessionStore(this).load()
        if (list.isEmpty()) listBox.addView(TextView(this).apply {
            text = "Encara no tens cap sessió.\n\nUna sessió és una sèrie curta d'acords per a una obra (per exemple, 4 o 5 acords en sol major) " +
                "per passar d'un a l'altre amb un botó gros o dient «dron, següent».\n\nCrea'n una amb el botó de baix, o des de Tocar amb «Afegeix a una sessió»."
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

    private fun open(i: Int) = startActivity(Intent(this, SessionActivity::class.java).putExtra("sessio", i))

    private fun newSession() = askName(this, "Sessió nova", "") { name ->
        val store = sessionStore(this)
        val list = store.load()
        list += Session(name)
        store.save(list)
        startActivity(Intent(this, SessionActivity::class.java).putExtra("sessio", list.size - 1).putExtra("edita", true))
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean { AboutMenu.create(menu); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
    }
}
