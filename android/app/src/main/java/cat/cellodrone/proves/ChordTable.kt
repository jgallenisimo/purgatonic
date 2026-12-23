package cat.cellodrone.proves

import android.app.Activity
import android.graphics.Typeface
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Taula de nomenclatura: sempre amb do com a fonamental. */
fun showChordTable(a: Activity) {
    val pad = (8 * a.resources.displayMetrics.density).toInt()
    val table = android.widget.TableLayout(a).apply { setPadding(pad * 2, pad, pad * 2, pad); isStretchAllColumns = false }
    fun row(vararg cells: String, bold: Boolean = false) {
        val r = android.widget.TableRow(a)
        cells.forEachIndexed { i, c ->
            r.addView(TextView(a).apply {
                text = c; textSize = 13f; setPadding(0, pad / 2, pad * 2, pad / 2)
                if (bold) typeface = Typeface.DEFAULT_BOLD
                if (i == 2) maxWidth = (170 * a.resources.displayMetrics.density).toInt()
            })
        }
        table.addView(r)
    }
    row("Acord", "Com dir-ho", "NATURAL: desviació en cents", bold = true)
    Chords.TYPES.forEach { row(if (it.code == "nota") "nota sola" else "do ${it.code}", if (it.code == "nota") "dron, do\n(o «do nota sola»)" else it.example, Chords.deviationsOverDo(it)) }
    val note = TextView(a).apply {
        setPadding(pad * 2, pad, pad * 2, pad); textSize = 12f
        text = "Exemples amb do com a fonamental: per a qualsevol altra nota, canvia «do» pel nom de la nota " +
            "(«dron, si bemoll menor setena»). Desviacions de la nota més aguda a la més greu; la fonamental " +
            "no es desvia mai i en afinació TEMPERADA cap nota es desvia."
    }
    val box = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL; addView(note); addView(table) }
    Celmat.style(box)
    android.app.AlertDialog.Builder(a)
        .setTitle("Taula d'acords")
        .setView(ScrollView(a).apply { addView(android.widget.HorizontalScrollView(a).apply { addView(box) }) })
        .setPositiveButton("Tancar", null)
        .show()
}

