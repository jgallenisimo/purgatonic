package cat.cellodrone.proves

import android.content.Intent
import android.os.Bundle
import android.app.AlertDialog
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/** Ajustos: el La, el pedal i la resta d'eines (taula, acompanyament, «Quant a»). */
class SettingsActivity : DroneActivity() {
    private lateinit var laButtons: List<Button>
    private lateinit var pedalInfo: TextView
    private lateinit var pedalReset: Button
    private lateinit var prof: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = "Ajustos"
        setScreen(buildUi(), up = true)
        Celmat.style(findViewById(android.R.id.content))
        refresh()
    }

    private fun card() = vertical().also { Celmat.card(it); it.setPadding(pad, px(12), pad, px(14)) }

    private fun link(t: String, onClick: () -> Unit) = horizontal().apply {
        gravity = Gravity.CENTER_VERTICAL; isClickable = true; setPadding(0, px(14), 0, px(14))
        addView(text(t, 17f), lp(0, WRAP, 1f))
        addView(text("›", 22f, muted = true))
        setOnClickListener { onClick() }
    }

    private fun buildUi(): View {
        val content = vertical().apply { setPadding(pad, px(4), pad, pad) }

        content.addView(section("SO"))
        val so = card()
        so.addView(text("La de referència", 15f, muted = true))
        laButtons = listOf(440.0, 441.0, 442.0).map { v -> choice("${v.toInt()}") { Drone.setA4(v) } }
        so.addView(row(laButtons, 48), lp(MATCH, WRAP).apply { topMargin = px(8) })
        content.addView(so, lp(MATCH, WRAP))

        content.addView(section("PEDAL"))
        val pedal = card()
        pedal.addView(text("Per passar d'acord en mode Manual amb un pedal Bluetooth de passar pàgines. " +
            "La majoria funcionen sense fer res; si el teu no respon, assigna'l aquí.", 14f, muted = true))
        pedalInfo = text("", 15f).apply { setPadding(0, px(8), 0, 0) }
        pedal.addView(pedalInfo)
        pedal.addView(Button(this).apply { text = "Assigna el pedal"; setOnClickListener { assignPedal() } },
            lp(MATCH, px(48)).apply { topMargin = px(8) })
        pedalReset = Button(this).apply {
            text = "Torna a les tecles habituals"
            setOnClickListener { prefs.edit().remove("pedal_seguent").remove("pedal_anterior").apply(); refresh() }
        }
        pedal.addView(pedalReset, lp(MATCH, px(48)).apply { topMargin = px(6) })
        content.addView(pedal, lp(MATCH, WRAP))

        content.addView(section("PROFESSORAT"))
        prof = card()
        content.addView(prof, lp(MATCH, WRAP))
        fillTeacher()

        content.addView(section("MÉS"))
        val mes = card().apply { setPadding(pad, 0, pad, 0) }
        mes.addView(link("Taula d'acords") { showChordTable(this) })
        mes.addView(link("Sobre l'app") { AboutMenu.show(this) })
        content.addView(mes, lp(MATCH, WRAP))

        val screen = ScrollView(this).apply { addView(content) }
        return screen
    }

    /** El rol de professorat (Jordi, 2-1-2027): un codi personal que permet crear rànquings. */
    private fun fillTeacher() {
        prof.removeAllViews()
        val on = Rankings.teacher(this)
        prof.addView(text(if (on) "Rol de professorat activat: pots crear rànquings." else "Vols crear rànquings? Escriu el codi de professorat. És personal: te'l dona en Jordi.", 14f, muted = true))
        if (on) prof.addView(link("Rànquings") { startActivity(Intent(this, RankingsActivity::class.java)) })
        if (Rankings.master(this)) prof.addView(link("Codis de professorat") { startActivity(Intent(this, RankingsActivity::class.java).putExtra("codis", true)) })
        if (!on) prof.addView(Button(this).apply { text = "Tinc un codi"; setOnClickListener { askCode() } }, lp(MATCH, px(48)).apply { topMargin = px(8) })
        Celmat.style(prof)
    }

    private fun askCode() {
        val f = android.widget.EditText(this).apply {
            isSingleLine = true; textSize = 18f
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        }
        val box = vertical().apply { setPadding(px(22), px(8), px(22), 0); addView(f, lp(MATCH, WRAP)) }
        Celmat.style(box)
        AlertDialog.Builder(this).setTitle("Codi de professorat").setView(box).setNegativeButton("Cancel·la", null).setPositiveButton("Activa") { _, _ -> activate(f.text.toString()) }.show()
    }

    internal fun activate(code: String) {
        fun tell(m: String) { if (!isDestroyed) AlertDialog.Builder(this).setMessage(m).setPositiveButton("D'acord", null).show() }
        Rankings.call(this, "rol", org.json.JSONObject().put("code", code), ::tell) { r ->
            // Primer cop d'en Jordi: el codi mestre definitiu, que no es torna a ensenyar mai més.
            if (r.has("code") && !isDestroyed) AlertDialog.Builder(this).setCancelable(false).setTitle("El teu codi mestre")
                .setMessage("${r.getString("code")}\n\nGuarda'l en un lloc segur: no es tornarà a veure. El necessitaràs si canvies de mòbil o reinstal·les l'app. No el donis a ningú.")
                .setNeutralButton("Copia'l") { _, _ -> (getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("Codi mestre", r.getString("code"))) }
                .setPositiveButton("Ja el tinc guardat", null).show()
            Rankings.refresh(this, ::tell) { if (!isDestroyed) fillTeacher() }
        }
    }

    override fun droneChanged() { if (::laButtons.isInitialized) refresh() }

    private fun refresh() {
        laButtons.forEachIndexed { i, b -> mark(b, Drone.a4.toInt() == 440 + i) }
        val next = prefs.getInt("pedal_seguent", -1); val prev = prefs.getInt("pedal_anterior", -1)
        pedalInfo.text = if (next < 0 && prev < 0) "Ara: tecles habituals (fletxes, pàgina avall/amunt, espai…)"
            else "Ara: Següent = ${keyName(next)} · Anterior = ${keyName(prev)}"
        pedalReset.visibility = if (next < 0 && prev < 0) View.GONE else View.VISIBLE
    }


    private fun keyName(k: Int) = if (k < 0) "—" else KeyEvent.keyCodeToString(k).removePrefix("KEYCODE_").lowercase().replace('_', ' ')

    /** «Prem el pedal per a Següent», després «…per a Anterior». Serveix per a qualsevol pedal que faci de teclat. */
    private fun assignPedal() {
        val keys = mutableListOf<Int>()
        val steps = listOf("Següent", "Anterior")
        val dialog = AlertDialog.Builder(this)
            .setTitle("Assigna el pedal")
            .setMessage("Prem el pedal que vols per a «Següent».")
            .setNegativeButton("Cancel·la", null)
            .create()
        dialog.setOnKeyListener { d, code, event ->
            if (code == KeyEvent.KEYCODE_BACK) return@setOnKeyListener false
            if (event.action != KeyEvent.ACTION_DOWN || event.repeatCount > 0) return@setOnKeyListener true
            if (keys.isNotEmpty() && keys[0] == code) {
                dialog.setMessage("Aquest pedal ja és «Següent». Prem l'altre per a «Anterior».")
                return@setOnKeyListener true
            }
            keys += code
            if (keys.size < steps.size) dialog.setMessage("Fet. Ara prem el pedal que vols per a «Anterior».")
            else {
                prefs.edit().putInt("pedal_seguent", keys[0]).putInt("pedal_anterior", keys[1]).apply()
                d.dismiss(); refresh()
                android.widget.Toast.makeText(this, "Pedal assignat", android.widget.Toast.LENGTH_SHORT).show()
            }
            true
        }
        dialog.show()
    }
}
