package cat.cellodrone.proves

import android.content.Intent
import android.os.Bundle
import android.app.AlertDialog
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView

/** Ajustos: el La i l'amplitud, les ordres de veu i la resta d'eines (taula, acompanyament, «Quant a»). */
class SettingsActivity : DroneActivity() {
    private lateinit var laButtons: List<Button>
    private lateinit var widthButtons: List<Button>
    private lateinit var voiceBox: CheckBox
    private lateinit var modeRow: View
    private lateinit var modeSpinner: Spinner
    private lateinit var checkButton: Button
    private lateinit var prompt: TextView
    private var updating = false
    private lateinit var pedalInfo: TextView
    private lateinit var pedalReset: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        actionBar?.setDisplayHomeAsUpEnabled(true)
        title = "Ajustos"
        setContentView(buildUi())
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
        so.addView(text("Amplitud", 15f, muted = true), lp(MATCH, WRAP).apply { topMargin = px(16) })
        widthButtons = listOf(Width.WIDE, Width.NARROW).map { w ->
            choice(if (w == Width.WIDE) "Ample · 5 octaves" else "Estret · 1 octava") { Drone.setWidth(w) }
        }
        so.addView(row(widthButtons, 48), lp(MATCH, WRAP).apply { topMargin = px(8) })
        content.addView(so, lp(MATCH, WRAP))

        content.addView(section("VEU"))
        val veu = card()
        voiceBox = CheckBox(this).apply {
            text = "Ordres de veu"; textSize = 17f
            setOnCheckedChangeListener { box, on ->
                if (updating) return@setOnCheckedChangeListener
                if (on) enableVoice { ok -> if (!ok) box.isChecked = false; refresh() } else { disableVoice(); refresh() }
            }
        }
        veu.addView(voiceBox)
        val mode = horizontal().apply { gravity = Gravity.CENTER_VERTICAL }
        mode.addView(text("Manera", 15f, muted = true), lp(WRAP, WRAP).apply { rightMargin = px(10) })
        modeSpinner = choiceSpinner(this, listOf(false, true), { if (it) "Escolta contínua: «dron, …»" else "Botó «Parla»" },
            if (continuousMode) 1 else 0) { continuous ->
            if (updating) return@choiceSpinner
            if (continuous && !continuousMode) runSoundCheck { refresh() }     // abans d'activar-la, comprova el so
            else if (!continuous && continuousMode) { prefs.edit().putBoolean("veu_continua", false).apply(); stopContinuous(); refresh() }
        }
        mode.addView(modeSpinner, lp(0, WRAP, 1f))
        modeRow = mode
        veu.addView(mode, lp(MATCH, WRAP).apply { topMargin = px(6) })
        checkButton = Button(this).apply { text = "Comprova el so"; setOnClickListener { runSoundCheck { refresh() } } }
        veu.addView(checkButton, lp(MATCH, px(48)).apply { topMargin = px(8) })
        prompt = text("", 14f).apply { visibility = View.GONE; setPadding(0, px(8), 0, 0) }
        veu.addView(prompt)
        content.addView(veu, lp(MATCH, WRAP))

        content.addView(section("PEDAL"))
        val pedal = card()
        pedal.addView(text("Per passar d'acord a les sessions amb un pedal Bluetooth de passar pàgines. " +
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

        content.addView(section("MÉS"))
        val mes = card().apply { setPadding(pad, 0, pad, 0) }
        mes.addView(link("Taula d'acords") { showChordTable(this) })
        mes.addView(link("Acompanyament i metrònom") {
            Drone.stop()
            startActivity(Intent(this, AccompanimentActivity::class.java))
        })
        mes.addView(link("Fes saber a en Jordi que la fas servir") { openUsageForm() })
        mes.addView(link("Sobre l'app") { AboutMenu.show(this) })
        content.addView(mes, lp(MATCH, WRAP))

        val screen = ScrollView(this).apply { addView(content) }
        applySystemBarPadding(screen)
        return screen
    }

    override fun droneChanged() { if (::laButtons.isInitialized) refresh() }

    private fun refresh() {
        updating = true
        laButtons.forEachIndexed { i, b -> mark(b, Drone.a4.toInt() == 440 + i) }
        widthButtons.forEachIndexed { i, b -> mark(b, (i == 0) == (Drone.width == Width.WIDE)) }
        voiceBox.isChecked = voiceEnabled
        modeRow.visibility = if (voiceEnabled) View.VISIBLE else View.GONE
        if (modeSpinner.selectedItemPosition != (if (continuousMode) 1 else 0)) modeSpinner.setSelection(if (continuousMode) 1 else 0)
        checkButton.visibility = if (voiceEnabled && continuousMode) View.VISIBLE else View.GONE
        val next = prefs.getInt("pedal_seguent", -1); val prev = prefs.getInt("pedal_anterior", -1)
        pedalInfo.text = if (next < 0 && prev < 0) "Ara: tecles habituals (fletxes, pàgina avall/amunt, espai…)"
            else "Ara: Següent = ${keyName(next)} · Anterior = ${keyName(prev)}"
        pedalReset.visibility = if (next < 0 && prev < 0) View.GONE else View.VISIBLE
        // el Spinner avisa de la selecció més tard, en el pas de disposició: deixem passar aquest avís
        ui.post { updating = false }
    }

    override fun showPrompt(text: String) = setPrompt(prompt, text)

    /** Formulari voluntari de Jordi: s'obre al navegador; l'app no envia res pel seu compte. */
    private fun openUsageForm() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(AboutMenu.USAGE_FORM)))
        } catch (e: android.content.ActivityNotFoundException) {
            AlertDialog.Builder(this).setTitle("No hi ha cap navegador")
                .setMessage("Per obrir el formulari cal un navegador. També el pots obrir des d'un altre aparell:\n\n${AboutMenu.USAGE_FORM}")
                .setPositiveButton("D'acord", null).show()
        }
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
