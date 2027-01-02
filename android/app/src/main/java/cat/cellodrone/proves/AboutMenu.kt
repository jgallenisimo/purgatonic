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

    private const val INTRO = "Una eina per aprendre a afinar: veus com està cada nota, toques amb una harmonia de referència i et poses a prova. " +
        "Gratuïta, sense anuncis i sense comptes."

    /** Què fa cada part (títol i text), en l'ordre de la pàgina inicial. Si una part canvia, cal canviar-ho també aquí. */
    private val PARTS = Section.entries.map { it.title to when (it) {
        Section.TUNER -> "Toca una nota i mira com està afinada, amb la desviació en cents. També hi trobes la desviació de cada nota " +
            "dins dels acords, en afinació justa."
        Section.DRONES -> "Una nota, una quinta o un acord que sona mentre toques, en afinació temperada o justa.\nLliure: el so es manté.\n" +
            "Manual: passes d'acord quan vols, també amb un pedal.\nProgramat: avança sol, amb tempo, compàs i metrònom.\n" +
            "Les seqüències es poden compartir."
        Section.CHALLENGES -> "Una nota: aguanta-la en verd tant com puguis.\nEscales i arpegis: puja i baixa sense sortir del verd, amb quatre " +
            "dificultats; al final tens el percentatge, les estrelles i consells per millorar.\nLes millors marques queden al rànquing " +
            "i es poden compartir amb una targeta.\nRànquings: amb el codi que et dona el professorat, pots veure les marques del grup i pujar-hi les teves."
    } } + listOf(
        "Privacitat" to "L'app no envia cap dada teva si no fas servir els rànquings. Només fa servir el micròfon a l'afinador i als reptes, per sentir les notes en " +
            "directe: no grava ni desa res. Es connecta a internet per mirar a GitHub si hi ha una versió nova, i la baixa només si toques «Actualitza» (no hi envia res teu). " +
            "Si entres en un rànquing, en un servidor de la Unió Europea es guarden el teu àlies, les marques que puges (només quan toques «Puja»), quan les has fet " +
            "i una clau a l'atzar que identifica aquesta instal·lació. No s'hi guarda el teu nom, ni cap correu, ni cap so. Ho veuen els qui tenen el codi del rànquing i en Jordi, " +
            "i en sortir del rànquing s'esborra. " +
            "Les seqüències i els rècords dels reptes es guarden en aquest dispositiu i només en surten si tu les comparteixes o les puges. " +
            "Al menú hi ha l'opció voluntària «Feedback pel desenvolupador»: obre un formulari de Google al navegador i només s'envia el " +
            "que tu hi escriguis.",
        "Contacte" to "Desenvolupada per Jordi Gallén. Per a suggeriments, errors o qualsevol consulta:\njordigallensimo@gmail.com\nInstagram @jordigallensimo",
    )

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
        val text = android.text.SpannableStringBuilder("Versió ${version(a)}\n\n$INTRO")
        PARTS.forEach { (title, about) ->
            text.append("\n\n")
            text.append(title, android.text.style.TypefaceSpan(Celmat.font(a, 600)), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.append("\n").append(about)
        }
        val dialog = AlertDialog.Builder(a).setTitle("Sobre Purgatònic").setMessage(text).setPositiveButton("D'acord", null).show()
        dialog.findViewById<android.widget.TextView>(android.R.id.message)?.apply { typeface = Celmat.font(a); setTextColor(Celmat.ink(a)) }
    }
}
