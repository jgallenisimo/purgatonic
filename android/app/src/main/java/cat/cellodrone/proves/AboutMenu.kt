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

    private const val ABOUT = """Eina gratuïta per afinar amb un drone d'acords, tocar acompanyaments programats i fer servir de metrònom. Sense anuncis i sense comptes.

Privacitat: l'app no recull ni envia cap dada teva. Només es connecta a internet una vegada, si actives les ordres de veu, per baixar el model de veu en català; el reconeixement funciona dins el mòbil i l'àudio no en surt mai. Els acompanyaments i les sessions es guarden només en aquest dispositiu i només en surten si tu els comparteixes. Al menú hi ha l'opció voluntària «Feedback pel desenvolupador»: obre un formulari de Google al navegador i només s'envia el que tu hi escriguis.

Desenvolupada per Jordi Gallén. Per a suggeriments, errors o qualsevol consulta:

jordigallensimo@gmail.com
Instagram @jordigallensimo"""

    fun version(a: Activity): String = runCatching {
        a.packageManager.getPackageInfo(a.packageName, 0).versionName ?: "?"
    }.getOrDefault("?")

    /** Posa la versió a la barra de dalt, perquè sempre es vegi quina hi ha instal·lada. */
    fun showVersionInTitle(a: Activity) {
        a.actionBar?.subtitle = "versió ${version(a)}"
    }

    private const val ITEM_FEEDBACK = 2

    fun create(menu: Menu) {
        menu.add(Menu.NONE, ITEM_FEEDBACK, 1, "Feedback pel desenvolupador")
        menu.add(Menu.NONE, ITEM_ABOUT, 2, "Quant a l'app")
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
