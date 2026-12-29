package cat.cellodrone.proves

import android.app.Activity
import android.app.AlertDialog
import android.view.Menu
import android.view.MenuItem

/** Menú «Quant a l'app» (els tres punts de dalt), compartit per totes les pantalles. */
object AboutMenu {
    private const val ITEM_ABOUT = 1
    /** Formulari voluntari de feedback (menú › «Feedback pel desenvolupador»). */
    const val USAGE_FORM = "https://forms.gle/HzsAWKgmMQtbmBd98"

    private const val ABOUT = """Eina gratuïta per afinar amb un drone d'acords en tres modes: Lliure (el so es manté), Manual (passes d'acord quan vols) i Programat (amb tempo, compàs i metrònom), i un afinador que mostra la desviació en cents. Sense anuncis i sense comptes.

Privacitat: l'app no recull ni envia cap dada teva. Només fa servir el micròfon a l'afinador, per sentir la nota en directe: no grava ni desa res. Només es connecta a internet per mirar a GitHub si hi ha una versió nova (no hi envia res teu). Les seqüències i els rècords de l'afinador es guarden només en aquest dispositiu i només en surten si tu les comparteixes. Al menú hi ha l'opció voluntària «Feedback pel desenvolupador»: obre un formulari de Google al navegador i només s'envia el que tu hi escriguis.

Desenvolupada per Jordi Gallén. Per a suggeriments, errors o qualsevol consulta:

jordigallensimo@gmail.com
Instagram @jordigallensimo"""

    fun version(a: android.content.Context): String = runCatching {
        a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    /** Posa la versió a la barra de dalt, perquè sempre es vegi quina hi ha instal·lada. */
    fun showVersionInTitle(a: Activity) {
        a.actionBar?.subtitle = "versió ${version(a)}"
    }

    private const val ITEM_FEEDBACK = 2

    private const val GROUP_APP = 1

    /**
     * Afegeix al final del menu ⋮ el que és de tota l'app (feedback i «Quant a l'app»), en gris i separat per una
     * línia, i posa en negreta les opcions pròpies de la pantalla, que ja hi han de ser. Crideu-lo l'últim.
     */
    fun create(a: Activity, menu: Menu) {
        for (i in 0 until menu.size()) {
            val item = menu.getItem(i)
            if (item.groupId == Menu.NONE && item.icon == null)
                item.title = android.text.SpannableString(item.title).apply {
                    setSpan(android.text.style.StyleSpan(android.graphics.Typeface.BOLD), 0, length, 0)
                }
        }
        fun grey(t: String) = android.text.SpannableString(t).apply {
            setSpan(android.text.style.ForegroundColorSpan(Celmat.muted(a)), 0, length, 0)
        }
        menu.add(GROUP_APP, ITEM_FEEDBACK, 100, grey("Feedback pel desenvolupador"))
        menu.add(GROUP_APP, ITEM_ABOUT, 101, grey("Quant a l'app"))
        menu.setGroupDividerEnabled(true)
    }

    fun handle(a: Activity, item: MenuItem): Boolean = when (item.itemId) {
        ITEM_ABOUT -> { show(a); true }
        ITEM_FEEDBACK -> { openFeedback(a); true }
        else -> false
    }

    /** Formulari voluntari de Jordi: s'obre al navegador; l'app no envia res pel seu compte. */
    fun openFeedback(a: Activity) {
        try {
            a.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(USAGE_FORM)))
        } catch (e: android.content.ActivityNotFoundException) {
            AlertDialog.Builder(a).setTitle("No hi ha cap navegador")
                .setMessage("Per obrir el formulari cal un navegador. També el pots obrir des d'un altre aparell:\n\n$USAGE_FORM")
                .setPositiveButton("D'acord", null).show()
        }
    }

    fun show(a: Activity) {
        val text = "Versió ${version(a)}\n\n$ABOUT"
        AlertDialog.Builder(a).setTitle("Sobre Purgatònic").setMessage(text.trim()).setPositiveButton("D'acord", null).show()
    }
}
