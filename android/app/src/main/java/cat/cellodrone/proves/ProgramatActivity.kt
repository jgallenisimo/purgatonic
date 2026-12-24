package cat.cellodrone.proves

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.MenuItem
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.io.File

/**
 * Mode Programat: la llista de seqüències, com a Manual. En tocar-ne una s'obre (AccompanimentActivity),
 * i allà es toca, s'edita, es comparteix o s'esborra. També rep els fitxers compartits des d'altres apps.
 */
class ProgramatActivity : Activity() {
    private lateinit var listBox: LinearLayout
    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()
    private fun store() = AccompanimentStore(File(filesDir, "acompanyaments.json"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Drone.init(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(16)) }
        listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(listBox)
        val bottom = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(10), px(16), px(16)); Celmat.bottomPanel(this) }
        bottom.addView(Button(this).apply {
            text = "+  Seqüència nova"; tag = Celmat.PRIMARY; textSize = 18f
            setOnClickListener { newSequence() }
        }, LinearLayout.LayoutParams(-1, px(60)))
        val screen = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        screen.addView(ScrollView(this).apply { addView(content) }, LinearLayout.LayoutParams(-1, 0, 1f))
        screen.addView(bottom)
        setScreen(screen, mode = Modes.AUTO)
        AboutMenu.showVersionInTitle(this)
        Celmat.style(findViewById(android.R.id.content))
        if (savedInstanceState == null) handleIncoming(intent)
    }

    override fun onResume() {
        super.onResume()
        fill()
    }

    private fun fill() {
        listBox.removeAllViews()
        val list = store().load()
        if (list.isEmpty()) listBox.addView(TextView(this).apply {
            text = "Encara no tens cap seqüència.\n\nUna seqüència programada és una sèrie d'acords, cadascun amb la seva durada, " +
                "que l'app fa sonar sola seguint el tempo i el compàs, amb el metrònom.\n\nCrea'n una amb «+ Seqüència nova»."
            tag = Celmat.MUTED; textSize = 16f; setPadding(px(4), px(8), px(4), 0)
        })
        list.forEachIndexed { i, a ->
            val card = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; isClickable = true }
            Celmat.card(card)
            card.setPadding(px(16), px(14), px(16), px(14))
            card.addView(TextView(this).apply {
                text = a.name.ifBlank { "Sense nom" }; textSize = 20f; setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            card.addView(TextView(this).apply {
                // Els acords en ordre, sense repetir el mateix dues vegades seguides (com a Manual).
                val names = a.steps.map { s -> s.type?.let { Chord(s.root, it).title() } ?: "silenci" }
                    .fold(mutableListOf<String>()) { l, n -> if (l.lastOrNull() != n) l.add(n); l }
                text = if (names.isEmpty()) "Només metrònom" else names.joinToString("  ·  ")
                tag = Celmat.MUTED; textSize = 14f; setPadding(0, px(4), 0, 0)
                maxLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END
            })
            card.setOnClickListener { open(i) }
            listBox.addView(card, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(if (i == 0) 0 else 10) })
        }
        Celmat.style(listBox)
    }

    /** La seqüència que s'obre passa a ser la primera de la llista (la darrera feta servir, a dalt). */
    private fun open(i: Int) {
        val s = store()
        val list = s.load()
        if (i in list.indices && i > 0) { list.add(0, list.removeAt(i)); s.save(list) }
        startActivity(Intent(this, AccompanimentActivity::class.java))
    }

    /** Una seqüència nova comença amb l'afinació, el La i l'amplitud que fas servir a la resta de l'app. */
    private fun newSequence() = askName(this, "Seqüència nova", "") { name ->
        val s = store()
        val list = s.load()
        list.add(0, Accompaniment(name = AccompanimentFile.uniqueName(Limits.cleanName(name), list.map { it.name }),
            natural = Drone.natural, a4 = Drone.a4, width = Drone.width))
        s.save(list)
        startActivity(Intent(this, AccompanimentActivity::class.java))
    }

    // ---------------------------------------------------------------- fitxers

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncoming(intent)
    }

    /** Fitxer rebut des d'una altra app (WhatsApp, correu, gestor de fitxers…). */
    private fun handleIncoming(intent: Intent?) {
        val uri: Uri? = when (intent?.action) {
            Intent.ACTION_VIEW -> intent.data
            @Suppress("DEPRECATION")
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM)
            else -> null
        }
        if (uri != null) importFrom(uri, external = true)
        setIntent(Intent(this, ProgramatActivity::class.java))     // no el tornis a importar
    }

    /** Una seqüència programada es queda aquí (a dalt de la llista); una del mode Manual va a Manual. */
    private fun importFrom(uri: Uri, external: Boolean = false) {
        val text = readSequenceFile(this, uri) ?: return
        if (importSession(this, text) { if (external) finish() }) return
        val imported = AccompanimentFile.decode(text)
        if (imported == null) {
            Toast.makeText(this, "Aquest fitxer no és una seqüència de Purgatònic", Toast.LENGTH_LONG).show(); return
        }
        imported.name = Limits.cleanName(imported.name).ifEmpty { "Importada" }
        confirmImport(this, imported.name, imported.steps.size, Modes.AUTO) {
            val s = store()
            val list = s.load()
            imported.name = AccompanimentFile.uniqueName(imported.name, list.map { it.name })
            list.add(0, imported)
            s.save(list)
            fill()
            Toast.makeText(this, "Importada i desada: ${imported.name}", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean {
        Modes.addSettings(menu)
        menu.add(android.view.Menu.NONE, REQUEST_IMPORT, 0, "Importa un fitxer")
        AboutMenu.create(this, menu); return true
    }

    @Deprecated("API d'Activity sense AndroidX")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_IMPORT && resultCode == RESULT_OK) data?.data?.let { importFrom(it) }
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (Modes.handleSettings(this, item)) return true
        if (item.itemId == REQUEST_IMPORT) {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }, REQUEST_IMPORT)
            return true
        }
        return AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
    }

    companion object { private const val REQUEST_IMPORT = 31 }
}
