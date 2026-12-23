package cat.cellodrone.proves

import android.app.Activity
import android.app.AlertDialog
import android.view.Menu
import android.view.MenuItem

/** Menú «Quant a l'app» (els tres punts de dalt), compartit per totes les pantalles. */
object AboutMenu {
    private const val ITEM_ABOUT = 1
    /** Formulari voluntari perquè en Jordi sàpiga qui fa servir l'app (Ajustos › Més). */
    const val USAGE_FORM = "https://forms.gle/HzsAWKgmMQtbmBd98"

    private const val ABOUT = """Eina gratuïta per afinar amb un drone d'acords, tocar acompanyaments programats i fer servir de metrònom. Sense anuncis i sense comptes.

Privacitat: l'app no recull ni envia cap dada teva. Només es connecta a internet una vegada, si actives les ordres de veu, per baixar el model de veu en català; el reconeixement funciona dins el mòbil i l'àudio no en surt mai. Els acompanyaments i les sessions es guarden només en aquest dispositiu i només en surten si tu els comparteixes. A Ajustos hi ha un enllaç voluntari per fer saber a en Jordi que fas servir l'app: obre un formulari de Google al navegador i només s'envia el que tu hi escriguis.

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

    fun create(menu: Menu) {
        menu.add(Menu.NONE, ITEM_ABOUT, Menu.NONE, "Quant a l'app")
    }

    fun handle(a: Activity, item: MenuItem): Boolean {
        if (item.itemId != ITEM_ABOUT) return false
        show(a)
        return true
    }

    fun show(a: Activity) {
        val text = "Versió ${version(a)}\n\n$ABOUT"
        AlertDialog.Builder(a).setTitle("Sobre Purgatònic").setMessage(text.trim()).setPositiveButton("D'acord", null).show()
    }
}
