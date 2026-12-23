package cat.cellodrone.proves

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.Menu
import android.view.MenuItem
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Base de les pantalles que fan sonar el drone (Tocar, Sessió, Ajustos): ordres de veu (botó «Parla»
 * i escolta contínua amb «dron»), comprovació del so i peces d'interfície comunes.
 */
abstract class DroneActivity : Activity() {
    protected val ui = Handler(Looper.getMainLooper())
    protected val voice get() = Drone.voice
    protected val prefs get() = Drone.prefs
    protected val dp get() = resources.displayMetrics.density
    protected val pad get() = (16 * dp).toInt()
    protected fun px(v: Int) = (v * dp).toInt()

    @Volatile protected var listening = false
    private var continuousThread: Thread? = null
    protected val continuousOn get() = continuousThread != null
    /** Botó «Parla» de la pantalla, si en té. */
    protected var talkButton: Button? = null
    private val onDroneChange: () -> Unit = { droneChanged() }

    val voiceEnabled get() = prefs.getBoolean("veu", false)
    val continuousMode get() = prefs.getBoolean("veu_continua", false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Drone.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        Drone.listen(onDroneChange)
    }

    override fun onDestroy() {
        Drone.unlisten(onDroneChange)
        super.onDestroy()
    }

    /** Quan canvia l'acord, l'afinació, el volum o si sona. */
    protected open fun droneChanged() {}

    /** Missatge curt per a l'usuari (a la franja de baix). */
    protected abstract fun showPrompt(text: String)

    /** Aplica una ordre de veu. Les sessions hi afegeixen «següent» i «anterior». */
    protected open fun onCommand(cmd: VoiceCommand) {
        when (cmd) {
            is VoiceCommand.Play -> Drone.play(cmd.chord)
            VoiceCommand.Stop -> Drone.stop()
            VoiceCommand.Louder -> Drone.setVolume(Drone.volume + 0.1)
            VoiceCommand.Softer -> Drone.setVolume(Drone.volume - 0.1)
            is VoiceCommand.Tuning -> Drone.setTuning(cmd.natural)
            VoiceCommand.Next, VoiceCommand.Previous -> showPrompt("«següent» i «anterior» funcionen dins d'una sessió")
        }
    }

    // ------------------------------------------------------------------ veu

    private fun hasMic(): Boolean {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return true
        requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        return false
    }

    protected fun prepareVoice(then: (() -> Unit)? = null) {
        if (voice.ready) { then?.invoke(); return }
        showPrompt(if (voice.downloaded) "Preparant el reconeixement de veu…" else "Baixant el model de veu…")
        talkButton?.isEnabled = false
        Thread {
            val ok = runCatching { voice.prepare { p -> ui.post { showPrompt("Baixant el model de veu… $p %") } } }
            ui.post {
                talkButton?.isEnabled = true
                if (ok.isFailure) showPrompt("No s'ha pogut preparar la veu: ${ok.exceptionOrNull()?.message}")
                else { showPrompt("Veu a punt"); then?.invoke() }
            }
        }.start()
    }

    /** Activa les ordres de veu; el primer cop demana permís per baixar el model. */
    protected fun enableVoice(onDone: (Boolean) -> Unit) {
        if (voice.downloaded) {
            prefs.edit().putBoolean("veu", true).apply(); prepareVoice { startContinuous() }; onDone(true); return
        }
        AlertDialog.Builder(this)
            .setTitle("Baixar el model de veu")
            .setMessage("Per entendre les ordres en català, l'app ha de baixar una sola vegada el model de veu " +
                "(${VoiceInput.MODEL_MB} MB, d'alphacephei.com). Millor amb wifi. Després tot funciona sense internet " +
                "i l'àudio no surt mai del mòbil.")
            .setPositiveButton("Baixa'l") { _, _ -> prefs.edit().putBoolean("veu", true).apply(); prepareVoice(); onDone(true) }
            .setNegativeButton("Ara no") { _, _ -> onDone(false) }
            .setOnCancelListener { onDone(false) }
            .show()
    }

    protected fun disableVoice() {
        prefs.edit().putBoolean("veu", false).apply()
        stopContinuous()
    }

    /** Silencia el drone, escolta una ordre i l'aplica. */
    protected fun pushToTalk() {
        if (listening || !hasMic()) return
        if (!voice.ready) { prepareVoice { pushToTalk() }; return }
        val resume = continuousOn
        stopContinuous()
        listening = true
        talkButton?.isEnabled = false
        val wasPlaying = Drone.playing
        if (wasPlaying) Drone.mute(true)
        showPrompt("Escoltant…")
        Thread {
            Thread.sleep(if (wasPlaying) 350L else 0L)       // que el drone s'apagui del tot abans d'escoltar
            val heard = runCatching { voice.listenOnce() }.getOrDefault("")
            ui.post {
                listening = false
                talkButton?.isEnabled = true
                Drone.mute(false)
                if (resume) startContinuous()
                val cmd = VoiceCommands.parse(heard)
                if (cmd == null) {
                    showPrompt(if (heard.isBlank() || heard == "[unk]") "No t'he entès. Torna-hi" else "No t'he entès («$heard»)")
                } else {
                    showPrompt("«${heard.removePrefix(VoiceCommands.WAKE + " ")}»")
                    onCommand(cmd)
                }
            }
        }.start()
    }

    /**
     * Comprovació del so: 2 s de drone en silenci (nivell del drone al micròfon) i, amb el drone callat,
     * una ordre de prova (nivell de la veu). Si la veu no queda prou per sobre, avisa.
     * onResult(true) = l'escolta contínua queda activada.
     */
    protected fun runSoundCheck(onResult: (Boolean) -> Unit = {}) {
        if (listening) return
        if (!hasMic()) { onResult(false); return }
        if (!voice.ready) { prepareVoice { runSoundCheck(onResult) }; return }
        stopContinuous()
        listening = true
        talkButton?.isEnabled = false
        Drone.start()
        showPrompt("Comprovant el so: silenci uns segons…")
        Thread {
            Thread.sleep(800)                                     // que el drone ja soni de ple
            val droneLevels = runCatching { voice.measure(2.0) }.getOrDefault(emptyList())
            // Sense mesura del drone no es pot dir res: es tracta com a «massa fort» (mai no aprova per error).
            val drone = if (droneLevels.size < 20) 0.0 else SoundCheck.meanDb(droneLevels)
            ui.post { Drone.mute(true); showPrompt("Ara digues: «dron, do major»") }
            Thread.sleep(350)
            val levels = mutableListOf<Double>()
            val heard = runCatching { voice.listenOnce(4.0, levels) }.getOrDefault("")
            val result = SoundCheck.Result(drone, SoundCheck.voiceDb(levels), heard)
            ui.post {
                listening = false
                talkButton?.isEnabled = true
                Drone.mute(false)
                showPrompt("")
                showCheckResult(result, onResult)
            }
        }.start()
    }

    private fun showCheckResult(r: SoundCheck.Result, onResult: (Boolean) -> Unit) {
        val b = AlertDialog.Builder(this).setTitle("Comprovació del so")
        fun useButton() { prefs.edit().putBoolean("veu_continua", false).apply(); onResult(false); showPrompt("Fes servir el botó «Parla»") }
        fun enable() {
            prefs.edit().putBoolean("veu_continua", true).putFloat("veu_volum_comprovat", Drone.volume.toFloat()).apply()
            onResult(true); startContinuous()
        }
        if (r.heard.replace("[unk]", "").isBlank() || r.voiceDb < -50) {
            b.setMessage("No t'he sentit dir l'ordre. Torna-ho a provar parlant amb la veu de sempre.")
                .setPositiveButton("Torna a provar") { _, _ -> runSoundCheck(onResult) }
                .setNegativeButton("Fes servir el botó") { _, _ -> useButton() }
        } else when (r.verdict) {
            SoundCheck.Verdict.GOOD -> {
                b.setMessage("El so arriba bé: et sentiré per sobre del drone. Digues «dron» abans de cada ordre.")
                    .setPositiveButton("D'acord", null)
                enable()
            }
            SoundCheck.Verdict.TIGHT -> b.setMessage("El marge és just: alguna ordre pot fallar. Abaixa una mica el volum del drone " +
                    "o allunya l'altaveu del mòbil i torna a comprovar.")
                .setPositiveButton("Activa-la igualment") { _, _ -> enable() }
                .setNeutralButton("Torna a comprovar") { _, _ -> runSoundCheck(onResult) }
                .setNegativeButton("Fes servir el botó") { _, _ -> useButton() }
            SoundCheck.Verdict.BAD -> b.setMessage("El drone arriba massa fort al micròfon: amb el drone sonant no t'entendria. " +
                    "Fes servir el botó «Parla», o abaixa molt el volum o allunya l'altaveu i torna a comprovar.")
                .setPositiveButton("Fes servir el botó") { _, _ -> useButton() }
                .setNeutralButton("Torna a comprovar") { _, _ -> runSoundCheck(onResult) }
        }
        if (r.verdict != SoundCheck.Verdict.GOOD) b.setOnCancelListener { useButton() }
        b.show()
    }

    /** Si s'apuja el volum per sobre del que es va comprovar, l'escolta contínua potser ja no entén. */
    protected fun warnIfLouderThanChecked() {
        val checked = prefs.getFloat("veu_volum_comprovat", -1f)
        if (continuousOn && checked >= 0 && Drone.volume > checked + 0.05)
            showPrompt("Has apujat el volum: potser ja no t'entendrà. Torna a comprovar el so a Ajustos")
    }

    protected fun startContinuous() {
        if (continuousThread != null || !voice.ready || !voiceEnabled || !continuousMode) return
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return
        showPrompt("Escoltant: digues «dron» i l'ordre")
        continuousThread = Thread {
            runCatching {
                voice.listenContinuously({ text ->
                    val cmd = VoiceCommands.parse(text, requireWake = true) ?: return@listenContinuously
                    ui.post { showPrompt("«${text.removePrefix(VoiceCommands.WAKE + " ")}»"); onCommand(cmd) }
                })
            }
        }.apply { start() }
    }

    protected fun stopContinuous() {
        val t = continuousThread ?: return
        voice.cancel()
        t.join(1500)
        continuousThread = null
    }

    override fun onResume() {
        super.onResume()
        if (voiceEnabled && continuousMode) {
            if (voice.ready) startContinuous() else if (voice.downloaded) prepareVoice { startContinuous() }
        }
    }

    override fun onPause() {
        stopContinuous()
        super.onPause()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean { AboutMenu.create(menu); return true }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { finish(); return true }
        return AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
    }

    // ------------------------------------------------------- peces de pantalla

    protected fun lp(w: Int, h: Int, weight: Float = 0f) = LinearLayout.LayoutParams(w, h, weight)
    protected val MATCH = LinearLayout.LayoutParams.MATCH_PARENT
    protected val WRAP = LinearLayout.LayoutParams.WRAP_CONTENT

    protected fun vertical() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    protected fun horizontal() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

    /** Etiqueta de secció en gris i majúscules petites («SO», «VEU»). */
    protected fun section(t: String) = TextView(this).apply {
        text = t; tag = Celmat.MUTED; textSize = 12f; letterSpacing = 0.12f; setPadding(px(4), pad, 0, px(6))
    }

    protected fun text(t: String, size: Float = 16f, muted: Boolean = false, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size
        if (muted) tag = Celmat.MUTED
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    /** Botó d'opció: taronja si està triat. */
    protected fun choice(t: String, onClick: () -> Unit) = Button(this).apply {
        text = t; setOnClickListener { onClick() }; setPadding(px(4), 0, px(4), 0)
    }

    protected fun mark(b: Button, selected: Boolean) {
        b.tag = if (selected) Celmat.PRIMARY else null
        Celmat.button(b, selected)
    }

    /** Fila de botons repartits a parts iguals, amb un petit espai entre ells. */
    protected fun row(buttons: List<View>, height: Int = 52, gap: Int = 6): LinearLayout = horizontal().apply {
        buttons.forEachIndexed { i, b ->
            addView(b, lp(0, px(height), 1f).apply { if (i > 0) leftMargin = px(gap) })
        }
    }

    /** Text de missatges a la franja de baix: s'amaga sol quan no hi ha res a dir. */
    protected fun promptView() = TextView(this).apply {
        textSize = 15f; gravity = Gravity.CENTER; visibility = View.GONE; setPadding(0, 0, 0, px(8))
    }

    private var clearPrompt: Runnable? = null
    protected fun setPrompt(view: TextView, t: String) {
        clearPrompt?.let { ui.removeCallbacks(it) }
        view.text = t
        view.visibility = if (t.isBlank()) View.GONE else View.VISIBLE
        // Els missatges passatgers s'esborren al cap d'uns segons; «Escoltant…» es queda.
        if (t.isNotBlank() && !t.startsWith("Escoltant") && !t.startsWith("Baixant") && !t.startsWith("Comprovant") && !t.startsWith("Ara digues")) {
            clearPrompt = Runnable {
                if (continuousOn) { view.text = "Escoltant: digues «dron» i l'ordre" } else view.visibility = View.GONE
            }.also { ui.postDelayed(it, 5000) }
        }
    }
}
