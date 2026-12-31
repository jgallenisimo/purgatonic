package cat.cellodrone.proves

import android.app.Activity
import android.app.AlertDialog
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File

/** Diàlegs del mode Manual (les seqüències es diuen «sessions» al codi): triar un acord, posar nom, editar una sessió. */

fun sessionStore(a: Activity) = SessionStore(File(a.filesDir, "sessions.json"))

private fun Activity.px(v: Int) = (v * resources.displayMetrics.density).toInt()

/** Tria una nota i un tipus d'acord. */
fun pickChord(a: Activity, initial: Chord, title: String, onPick: (Chord) -> Unit) {
    var root = initial.root
    var type = initial.type
    val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(a.px(20), a.px(8), a.px(20), 0) }
    box.addView(choiceSpinner(a, "Nota", (0 until 12).toList(), { NOTE_NAMES[it] }, root) { root = it })
    box.addView(choiceSpinner(a, "Tipus d'acord", Chords.TYPES, { chordTypeLabel(it) }, Chords.TYPES.indexOf(type)) { type = it })
    Celmat.style(box)
    AlertDialog.Builder(a).setTitle(title).setView(box)
        .setPositiveButton("D'acord") { _, _ -> onPick(Chord(root, type)) }
        .setNegativeButton("Cancel·la", null)
        .show()
}

/** Demana un nom (sessió nova o canvi de nom). */
fun askName(a: Activity, title: String, initial: String, onName: (String) -> Unit) {
    val edit = EditText(a).apply { setText(initial); hint = "p. ex. Minuet en sol major"; setSingleLine() }
    val box = LinearLayout(a).apply { setPadding(a.px(20), a.px(8), a.px(20), 0); addView(edit, LinearLayout.LayoutParams(-1, -2)) }
    Celmat.style(box)
    AlertDialog.Builder(a).setTitle(title).setView(box)
        .setPositiveButton("D'acord") { _, _ -> onName(edit.text.toString().trim().ifEmpty { "Seqüència sense nom" }) }
        .setNegativeButton("Cancel·la", null)
        .show()
}

/**
 * Edita una sessió: nom, ordre dels acords, afegir-ne i treure'n, o esborrar-la.
 * onDone(null) = esborrada.
 */
fun editSession(a: Activity, session: Session, onDone: (Session?) -> Unit) {
    val work = session.copy(chords = session.chords.toMutableList())
    val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; setPadding(a.px(20), a.px(8), a.px(20), a.px(8)) }
    val name = EditText(a).apply { setText(work.name); hint = "Nom de la seqüència"; setSingleLine() }
    box.addView(name, LinearLayout.LayoutParams(-1, -2))
    val rows = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
    box.addView(rows)

    fun small(t: String, onClick: () -> Unit) = Button(a).apply {
        text = t; minWidth = 0; minimumWidth = 0; setPadding(0, 0, 0, 0); setOnClickListener { onClick() }
    }
    lateinit var fill: () -> Unit
    fill = {
        rows.removeAllViews()
        if (work.chords.isEmpty()) rows.addView(TextView(a).apply {
            text = "Encara no hi ha cap acord. Afegeix-ne 4 o 5, els que necessitis per a l'obra."
            tag = Celmat.MUTED; setPadding(0, a.px(10), 0, a.px(4))
        })
        work.chords.forEachIndexed { i, c ->
            val r = LinearLayout(a).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            r.addView(TextView(a).apply { text = "${i + 1}. ${c.title()}"; textSize = 17f; setOnClickListener {
                pickChord(a, c, "Canvia l'acord ${i + 1}") { work.chords[i] = it; fill() }
            } }, LinearLayout.LayoutParams(0, -2, 1f))
            val lp = { LinearLayout.LayoutParams(a.px(44), a.px(44)).apply { leftMargin = a.px(4) } }
            r.addView(small("↑") { if (i > 0) { work.chords.add(i - 1, work.chords.removeAt(i)); fill() } }, lp())
            r.addView(small("↓") { if (i < work.chords.size - 1) { work.chords.add(i + 1, work.chords.removeAt(i)); fill() } }, lp())
            r.addView(small("✕") { work.chords.removeAt(i); fill() }, lp())
            rows.addView(r, LinearLayout.LayoutParams(-1, -2).apply { topMargin = a.px(6) })
        }
        rows.addView(Button(a).apply {
            text = "+  Afegeix un acord"
            isEnabled = work.chords.size < Limits.CHORDS
            setOnClickListener { pickChord(a, work.chords.lastOrNull() ?: Drone.chord, "Afegeix un acord") { work.chords += it; fill() } }
        }, LinearLayout.LayoutParams(-1, a.px(48)).apply { topMargin = a.px(10) })
        Celmat.style(rows)
    }
    fill()
    Celmat.style(box)
    AlertDialog.Builder(a).setTitle("Edita la seqüència").setView(ScrollView(a).apply { addView(box) })
        .setPositiveButton("Desa") { _, _ ->
            work.name = name.text.toString().trim().ifEmpty { "Seqüència sense nom" }
            onDone(work)
        }
        .setNeutralButton("Esborra") { _, _ ->
            AlertDialog.Builder(a).setMessage("Vols esborrar «${session.name}»?")
                .setPositiveButton("Esborra") { _, _ -> onDone(null) }
                .setNegativeButton("Cancel·la", null).show()
        }
        .setNegativeButton("Cancel·la", null)
        .show()
}

/** Envia la seqüència com a fitxer .json pel menú de compartir d'Android. */
fun shareSession(a: Activity, s: Session) {
    val uri = ShareProvider.publish(a, SessionFile.fileName(s), SessionFile.encode(s))
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = "application/json"
        putExtra(android.content.Intent.EXTRA_STREAM, uri)
        putExtra(android.content.Intent.EXTRA_SUBJECT, "Seqüència (Manual): ${s.name}")
        putExtra(android.content.Intent.EXTRA_TEXT, "Seqüència «${s.name}» per al mode Manual de Purgatònic. Obre el fitxer amb l'app.")
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    a.startActivity(android.content.Intent.createChooser(send, "Comparteix «${s.name}»"))
}

/**
 * Si el text és una seqüència del mode Manual, pregunta si es vol importar i, si és que sí, la desa (a dalt
 * de tot, amb un nom que no es repeteixi) i l'obre. Retorna false si no ho és.
 */
fun importSession(a: Activity, text: String, onImported: () -> Unit = {}): Boolean {
    val s = SessionFile.decode(text) ?: return false
    s.name = Limits.cleanName(s.name).ifEmpty { "Importada" }
    confirmImport(a, s.name, s.chords.size, Modes.MANUAL) {
        val store = sessionStore(a)
        val list = store.load()
        s.name = AccompanimentFile.uniqueName(s.name, list.map { it.name })
        list.add(0, s)
        store.save(list)
        android.widget.Toast.makeText(a, "Importada i desada: ${s.name}", android.widget.Toast.LENGTH_LONG).show()
        a.startActivity(android.content.Intent(a, SessionActivity::class.java).putExtra("sessio", 0))
        onImported()
    }
    return true
}
