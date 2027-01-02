package cat.cellodrone.proves

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import cat.cellodrone.proves.Rankings.objects
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * La zona de rànquings (Jordi, 2-1-2027): «Les meves marques» i una pestanya per a cada rànquing on es participa o que s'ha
 * creat. Mai no es diu a ningú en quin lloc és: es veuen les marques de tothom, prova per prova. També hi ha les pantalles
 * del professorat (crear i gestionar) i la dels codis de professorat, que només s'obre amb el codi mestre.
 */
class RankingsActivity : Activity() {
    private lateinit var holder: FrameLayout
    private val dp get() = resources.displayMetrics.density
    private fun px(v: Int) = (v * dp).toInt()

    /** Les pantalles obertes, l'una sobre l'altra: la fletxa i «enrere» tornen a la de sota. */
    private val stack = ArrayDeque<() -> Unit>()
    private var token = 0                       // les respostes que arriben quan ja s'ha canviat de pantalla no compten
    private var tab = 0                         // 0 = Les meves marques; si no, l'id del rànquing
    private var ever = false
    private var ownKind = 1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Drone.init(this)
        holder = FrameLayout(this)
        setScreen(holder, section = Section.CHALLENGES, inner = "Rànquings")
        Celmat.style(findViewById(android.R.id.content))
        tab = intent.getIntExtra("ranquing", 0)
        go { if (intent.getBooleanExtra("codis", false)) teachers() else home() }
        if (!intent.getBooleanExtra("codis", false)) Rankings.refresh(this) { if (stack.size == 1) home() }
    }

    private fun go(screen: () -> Unit) { stack.addLast(screen); screen() }
    private fun back(): Boolean { if (stack.size < 2) return false; stack.removeLast(); stack.last()(); return true }
    @Deprecated("Deprecated in Java") override fun onBackPressed() { if (!back()) @Suppress("DEPRECATION") super.onBackPressed() }

    // ---------------------------------------------------------------- peces

    /** Les opcions de la pantalla que gairebé no es fan servir: al menú ⋮, a dalt. */
    private var options: List<Pair<String, () -> Unit>> = emptyList()
    private fun options(vararg o: Pair<String, () -> Unit>) { options = o.toList(); invalidateOptionsMenu() }

    private fun show(name: String, subtitle: String?, content: View) {
        options()
        token++
        title = name; actionBar?.subtitle = subtitle
        Celmat.style(content)
        holder.removeAllViews()
        holder.addView(ScrollView(this).apply { addView(content) }, FrameLayout.LayoutParams(-1, -1))
    }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(16), px(12), px(16), px(20)) }
    private fun text(t: CharSequence, size: Float = 16f, muted: Boolean = false, bold: Boolean = false) = TextView(this).apply {
        text = t; textSize = size; if (muted) tag = Celmat.MUTED; if (bold) setTypeface(typeface, Typeface.BOLD) }
    private fun LinearLayout.put(v: View, top: Int = 0, h: Int = -2) = addView(v, LinearLayout.LayoutParams(-1, if (h > 0) px(h) else h).apply { topMargin = px(top) })
    private fun heading(t: String) = TextView(this).apply {
        text = t.uppercase(); textSize = 12f; letterSpacing = 0.12f; tag = Celmat.KEEP; typeface = Celmat.font(context, 600)
        setTextColor(Celmat.accent(context)); setPadding(px(4), px(18), 0, px(6)) }
    private fun button(t: String, primary: Boolean = false, onClick: () -> Unit) = Button(this).apply {
        text = t; if (primary) tag = Celmat.PRIMARY; setOnClickListener { onClick() } }
    private fun card() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; Celmat.card(this); setPadding(px(14), px(12), px(14), px(14)) }

    /** Una fila: nom, detall a sota, i a la dreta el que calgui. */
    private fun row(name: CharSequence, detail: CharSequence?, end: List<View> = emptyList(), onClick: (() -> Unit)? = null) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; Celmat.card(this); setPadding(px(14), px(9), px(10), px(9)); minimumHeight = px(54)
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(text(name, 17f, bold = true)); if (detail != null) addView(text(detail, 14f, muted = true))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        end.forEach { addView(it, LinearLayout.LayoutParams(-2, if (it is Button) px(44) else -2).apply { leftMargin = px(8) }) }
        if (onClick != null) { isClickable = true; foreground = getDrawable(android.R.drawable.list_selector_background); setOnClickListener { onClick() } }
    }
    private fun arrow() = TextView(this).apply { text = "›"; textSize = 24f; tag = Celmat.KEEP; setTextColor(Celmat.accent(context)); typeface = Celmat.font(context, 600); setPadding(0, 0, px(4), 0); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }

    /** Botons on n'hi pot haver més d'un de triat (many) o només un. */
    private fun <T> choices(items: List<T>, label: (T) -> String, chosen: MutableSet<T>, columns: Int, many: Boolean, changed: () -> Unit = {}) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; tag = Celmat.KEEP
        val buttons = items.map { item -> item to Button(context).apply {
            text = label(item); maxLines = 1 + label(item).count { it == '\n' }; setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP) } }
        fun paint() = buttons.forEach { (i, b) -> Celmat.button(b, i in chosen); b.setPadding(px(2), px(2), px(2), px(2)); b.isSelected = i in chosen }
        buttons.chunked(columns).forEachIndexed { k, part ->
            val line = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL; isBaselineAligned = false }
            part.forEachIndexed { j, (item, b) ->
                b.setOnClickListener { if (!many) chosen.clear(); if (item in chosen) { if (chosen.size > 1) chosen.remove(item) } else chosen.add(item); paint(); changed() }
                line.addView(b, LinearLayout.LayoutParams(0, px(if (b.maxLines > 1) 56 else 44), 1f).apply { if (j > 0) leftMargin = px(5) })
            }
            addView(line, LinearLayout.LayoutParams(-1, -2).apply { if (k > 0) topMargin = px(5) })
        }
        paint()
    }

    /** Sense cap exemple a dins (Jordi, 2-1-2027): es confonia amb un text ja escrit i ensenyava com són els codis. */
    private fun field(max: Int, value: String = "", caps: Boolean = false) = EditText(this).apply {
        setText(value); textSize = 18f; isSingleLine = true; filters = arrayOf(InputFilter.LengthFilter(max))
        inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or if (caps) InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS else InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        background = GradientDrawable().apply { cornerRadius = 10 * dp; setColor(Celmat.accentSoft(context)); setStroke(px(1), Celmat.accent(context)) }
        setPadding(px(14), px(11), px(14), px(11))
    }

    private fun tell(message: String) { if (!isFinishing) AlertDialog.Builder(this).setMessage(message).setPositiveButton("D'acord", null).show() }
    private fun sure(message: String, yes: String, action: () -> Unit) {
        AlertDialog.Builder(this).setMessage(message).setPositiveButton(yes) { _, _ -> action() }.setNegativeButton("Cancel·la", null).show() }
    private fun send(t: String) = startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Envia el codi"))

    /** Ho demana al servidor, i fa done només si la pantalla encara és la mateixa. */
    private fun ask(path: String, body: JSONObject = JSONObject(), failed: (String) -> Unit = ::tell, done: (JSONObject) -> Unit) {
        val t = token
        Rankings.call(this, path, body, { if (t == token && !isDestroyed) failed(it) }) { if (t == token && !isDestroyed) done(it) }
    }
    /** Pantalla que s'omple amb el que respon el servidor. */
    private fun loading(name: String, subtitle: String?, path: String, body: JSONObject, head: (LinearLayout) -> Unit = {}, fill: (LinearLayout, JSONObject) -> Unit) {
        val c = column(); head(c)
        val wait = text("Carregant…", muted = true).apply { setPadding(px(4), px(16), 0, 0) }
        c.put(wait); show(name, subtitle, c)
        ask(path, body, { wait.text = it; c.put(button("Torna-ho a provar") { stack.last()() }.also(Celmat::style), 12, 48) }) { r ->
            c.removeView(wait); fill(c, r); Celmat.style(c) }
    }
    private fun id(ranking: Int) = JSONObject().put("ranking", ranking)
    private fun octaves(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"
    private fun counts(r: JSONObject) = octaves(r.getInt("trials"), "prova", "proves") + " · " + octaves(r.getInt("members"), "participant", "participants")

    // ---------------------------------------------------------------- les pestanyes

    private fun tabs(): View {
        val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; tag = Celmat.KEEP }
        (listOf(0 to "Les meves marques") + Rankings.mine(this).map { it.id to it.name }).forEach { (id, name) ->
            val on = id == tab
            line.addView(Button(this).apply {
                text = name; maxLines = 1; Celmat.button(this, on); isSelected = on; setPadding(px(14), 0, px(14), 0)
                setOnClickListener { tab = id; ever = false; home() }
                if (on) post { (line.parent as? HorizontalScrollView)?.smoothScrollTo((left - px(40)).coerceAtLeast(0), 0) }
            }, LinearLayout.LayoutParams(-2, px(44)).apply { rightMargin = px(6) })
        }
        return HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false; clipToPadding = false; addView(line) }
    }

    private fun home() {
        val r = Rankings.mine(this).firstOrNull { it.id == tab }
        if (r == null) { tab = 0; own() } else ranking(r)
    }

    /** Les marques del mòbil: no surten d'aquí si no es pugen. */
    private fun own() {
        val c = column(); c.put(tabs())
        c.put(choices(listOf(0, 1, 2), { listOf("Una nota", "Escales", "Arpegis")[it] }, mutableSetOf(ownKind), 3, false).also { box ->
            val line = (box.getChildAt(0) as LinearLayout)
            (0..2).forEach { k -> line.getChildAt(k).setOnClickListener { ownKind = k; own() } }
        }, 12)
        var any = false
        if (ownKind == 0) Records.top(Records.load(Drone.prefs)).forEach { m -> any = true; c.put(row(m.note.replaceFirstChar { it.uppercase() }, m.date, listOf(value(m.seconds))), 8) }
        else {
            val all = Scales.load(Drone.prefs, if (ownKind == 1) Scales.STORE else "arpegis_resultats").filter { it.counts }
            Scales.LEVELS.forEach { lv ->
                val best = ScaleRankingView.top(all, lv)
                if (best.isNotEmpty()) { any = true; c.put(heading(lv.name)) }
                best.forEachIndexed { i, m -> c.put(row(m.title, m.date, listOf(value("${m.percent} %"))), if (i == 0) 0 else 8) }
            }
        }
        if (!any) c.put(text("Encara no hi ha cap marca.", muted = true).apply { setPadding(px(4), px(18), 0, px(4)) })
        c.put(button("Entra a un rànquing", primary = true) { go { join("") } }, 22, 52)
        if (Rankings.teacher(this)) c.put(button("Crea un rànquing") { val d = Draft(); go { create(d) } }, 8, 52)
        show("Rànquings", "Reptes d'afinació", c)
    }
    private fun value(t: String) = text(t, 18f, bold = true)

    private fun ranking(m: Rankings.Mine) = loading("Rànquings", "Reptes d'afinació", "ranquing", id(m.id), { it.put(tabs()) }) { c, r -> lists(c, r, m) }

    /** Les llistes d'un rànquing, obertes: la millor marca de cadascú a cada prova. m: null si en Jordi el mira sense ser-hi. */
    private fun lists(c: LinearLayout, r: JSONObject, m: Rankings.Mine?) {
        if (m?.joined == true && !m.own && !m.approved) c.put(text(if (m.alias == null) "El teu àlies no s'ha aprovat. Tria'n un altre al menú ⋮."
            else "«${m.alias}» s'ha d'aprovar. Mentrestant surts amb un nom provisional.", 14f, muted = true).apply { setPadding(px(4), px(10), px(4), 0) })
        if (m?.own == true) {
            val wait = r.optJSONArray("people")?.objects().orEmpty().count { it.getBoolean("pending") }
            c.put(row("Gestiona el rànquing", if (wait > 0) octaves(wait, "àlies per aprovar", "àlies per aprovar") else null, listOf(arrow())) { go { manage(m.id) } }, 10)
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        fun fill() {
            box.removeAllViews()
            val all = r.getJSONArray("lists").objects().mapNotNull { l -> Rankings.parse(l.getString("key"))?.let { it to l } }
            fun rows(l: JSONObject) = l.getJSONArray(if (ever) "ever" else "week").objects()
            all.groupBy { it.first.group }.forEach { (group, part) ->
                box.put(heading(group))
                val (full, empty) = part.partition { rows(it.second).isNotEmpty() }
                full.forEachIndexed { n, (trial, l) ->
                    val card = card().apply { setPadding(px(14), px(10), px(14), px(4)) }
                    card.put(text(trial.short, 18f, bold = true))
                    rows(l).forEachIndexed { i, x ->
                        val who = x.getString("name")
                        card.put(LinearLayout(this).apply {
                            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = px(44); isClickable = true
                            foreground = getDrawable(android.R.drawable.list_selector_background)
                            contentDescription = "$who, ${x.getInt("percent")} %"
                            setOnClickListener { go { person(r, l.getInt("trial"), trial, x.getInt("member"), who) } }
                            addView(text("${i + 1}", 14f, muted = true), LinearLayout.LayoutParams(px(26), -2))
                            addView(text(who, 17f), LinearLayout.LayoutParams(0, -2, 1f)); addView(text("${x.getInt("percent")} %", 17f, bold = true))
                        })
                    }
                    box.put(card, if (n == 0) 0 else 8)
                }
                if (empty.isNotEmpty()) box.put(card().apply {
                    put(text(if (ever) "Encara sense marques" else "Sense marques aquesta setmana", 14f, muted = true))
                    empty.forEach { put(text(it.first.short, 16f), 6) }
                }, if (full.isEmpty()) 0 else 8)
            }
            Celmat.style(box)
        }
        c.put(choices(listOf(false, true), { if (it) "De sempre" else "Aquesta setmana" }, mutableSetOf(ever), 2, false).also { b ->
            val line = b.getChildAt(0) as LinearLayout
            fun paint() = (0..1).forEach { k -> (line.getChildAt(k) as Button).let { Celmat.button(it, (k == 1) == ever); it.isSelected = (k == 1) == ever } }
            (0..1).forEach { k -> line.getChildAt(k).setOnClickListener { ever = k == 1; paint(); fill() } }
        }, 12)
        fill(); c.put(box)
        if (m == null) return
        if (!m.joined) c.put(button("Participa-hi") { go { join(r.optString("code")) } }, 22, 48)
        else options("Canvia l'àlies" to { changeAlias(m) }, "Surt del rànquing" to { sure("Vols sortir de «${m.name}»? Les marques que hi has pujat s'esborraran.", "Surt") {
            ask("surt", id(m.id)) { Rankings.refresh(this, ::tell) { tab = 0; home() } } } })
    }

    private val day = SimpleDateFormat("EEEE, HH:mm", Locale("ca"))
    private val date = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("ca"))

    private fun person(r: JSONObject, trialId: Int, trial: Rankings.Trial, member: Int, who: String) =
        loading(who, r.getString("name"), "persona", id(r.getInt("id")).put("member", member).put("trial", trialId), { c ->
            c.put(text(trial.name, 20f, bold = true)); c.put(text(trial.detail, 15f, muted = true)) }) { c, p ->
            val from = p.getLong("week"); val mine = p.getBoolean("own")
            val (week, before) = p.getJSONArray("marks").objects().partition { it.getLong("at") >= from }
            listOf("Aquesta setmana" to week, "Abans" to before).forEach { (name, list) ->
                if (list.isEmpty()) return@forEach
                c.put(heading(name))
                list.forEachIndexed { i, k ->
                    val notes = listOfNotNull(tuningName(k.optInt("just") == 1), if (k.optBoolean("odd")) "molt per sobre de les altres" else null)
                    val can = mine || r.optBoolean("mine")
                    c.put(row((if (name == "Abans") date else day).format(Date(k.getLong("at"))).replaceFirstChar { it.uppercase() }, notes.joinToString(" · "),
                        listOf(value("${k.getInt("percent")} %")), if (!can) null else { -> sure("Vols esborrar aquesta marca del rànquing?", "Esborra") {
                            ask("esborra-marca", JSONObject().put("mark", k.getInt("id"))) { stack.last()() } } }), if (i == 0) 0 else 8)
                }
            }
            if (mine || r.optBoolean("mine")) c.put(text("Toca una marca per esborrar-la.", 14f, muted = true).apply { setPadding(px(4), px(12), 0, 0) })
        }

    // ---------------------------------------------------------------- entrar

    private fun aliasField(value: String = "") = field(20, value)
    private fun suggest(f: EditText) = button("Proposa'n un") { f.setText(Rankings.suggestion(f.text.toString())); f.setSelection(f.text.length) }

    private fun join(known: String) {
        val c = column(); val box = card()
        val code = field(9, known, caps = true); val alias = aliasField()
        val found = text("", 15f, muted = true).apply { visibility = View.GONE }
        box.put(text("Codi del rànquing", 14f, muted = true)); box.put(code, 4); box.put(found, 6)
        box.put(text("El teu àlies", 14f, muted = true), 16); box.put(alias, 4); box.put(suggest(alias), 8, 44)
        c.put(box)
        val info = card()
        info.put(text("Qui veurà el teu àlies i les marques que hi pugis", 15f, bold = true)); info.put(text("Qui té el codi i en Jordi, responsable de l'app.", 15f, muted = true))
        info.put(text("Te'n pots desfer quan vulguis", 15f, bold = true), 10); info.put(text("En sortir del rànquing, s'esborra tot.", 15f, muted = true))
        c.put(info, 10)
        code.setOnFocusChangeListener { _, has -> if (!has && code.text.length >= 6) ask("mira", JSONObject().put("code", code.text.toString()), { found.text = it; found.visibility = View.VISIBLE }) {
            found.text = it.getString("name") + " · " + octaves(it.getInt("trials"), "prova", "proves"); found.visibility = View.VISIBLE } }
        c.put(button("Entra", primary = true) {
            ask("entra", JSONObject().put("code", code.text.toString()).put("alias", alias.text.toString())) { r ->
                tab = r.getInt("id"); Rankings.refresh(this, ::tell) { stack.clear(); go(::home) } }
        }, 14, 52)
        show("Entra a un rànquing", "Només cal fer-ho un cop", c)
    }

    private fun changeAlias(m: Rankings.Mine) {
        val f = aliasField(m.alias ?: "")
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(12), px(20), 0); put(f); put(suggest(f), 8, 44) }
        Celmat.style(box)
        AlertDialog.Builder(this).setTitle("El teu àlies").setView(box).setNegativeButton("Cancel·la", null).setPositiveButton("Canvia'l") { _, _ ->
            ask("alies", id(m.id).put("alias", f.text.toString())) { Rankings.refresh(this, ::tell) { home() } } }.show()
    }

    // ---------------------------------------------------------------- professorat

    private class Draft(var name: String = "", val day: MutableSet<Int> = mutableSetOf(0), val keys: LinkedHashSet<String> = linkedSetOf(), var minors: Boolean = false)

    private fun trialRows(c: LinearLayout, keys: Collection<String>, remove: (String) -> Unit) = 
        keys.mapNotNull { k -> Rankings.parse(k)?.let { k to it } }.groupBy { it.second.group }.forEach { (group, part) ->
            c.put(heading(group))
            c.put(card().apply { setPadding(px(14), px(4), px(10), px(4)); part.forEach { (k, t) -> put(LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = px(48)
                addView(text(t.short, 17f), LinearLayout.LayoutParams(0, -2, 1f))
                addView(button("Treu") { remove(k) }, LinearLayout.LayoutParams(px(64), px(40)))
            }) } })
        }

    private fun create(d: Draft) {
        val c = column(); val box = card()
        val name = field(30, d.name)
        fun keep() { d.name = name.text.toString() }
        box.put(text("Nom", 14f, muted = true)); box.put(name, 4)
        box.put(text("La setmana comença", 14f, muted = true), 14); box.put(choices((0..6).toList(), { listOf("dl", "dt", "dc", "dj", "dv", "ds", "dg")[it] }, d.day, 7, false), 4)
        c.put(box); c.put(text("Què s'hi pot pujar", 18f, bold = true).apply { setPadding(px(4), px(16), 0, px(4)) })
        trialRows(c, d.keys) { k -> keep(); d.keys.remove(k); create(d) }
        c.put(button("+ Afegeix proves") { keep(); go { trials("Rànquing nou") { ks -> d.keys.addAll(ks); back() } } }, if (d.keys.isEmpty()) 0 else 8, 48)
        val ok = CheckBox(this).apply { text = "Si hi ha menors de 14 anys, tinc el permís dels pares o tutors."; textSize = 15f; isChecked = d.minors; setOnCheckedChangeListener { _, v -> d.minors = v }; setPadding(px(6), 0, 0, 0) }
        c.put(ok, 16)
        c.put(button("Crea el rànquing", primary = true) {
            keep()
            when {
                d.name.isBlank() -> tell("Posa un nom al rànquing.")
                d.keys.isEmpty() -> tell("Afegeix almenys una prova.")
                !d.minors -> tell("Cal confirmar el permís per als menors de 14 anys. Si no n'hi ha cap, també ho pots marcar.")
                else -> ask("crea", JSONObject().put("name", d.name).put("week", d.day.first()).put("keys", JSONArray(d.keys.toList())).put("minors", true)) { r ->
                    tab = r.getInt("id"); Rankings.refresh(this, ::tell) { stack.clear(); stack.addLast(::home); go { manage(tab) } } }
            }
        }, 14, 52)
        show("Rànquing nou", "Només professorat", c)
    }

    /** Triar proves: es poden marcar diverses opcions de cada cosa, i el botó diu quantes en surten. */
    private fun trials(subtitle: String, add: (List<String>) -> Unit) {
        var scale = true
        val roots = mutableSetOf(0); val types = mutableSetOf(Scales.TYPES[0].code); val arps = mutableSetOf(1); val octs = mutableSetOf(2); val levels = mutableSetOf(Scales.LEVELS[0])
        fun all() = roots.sorted().flatMap { pc -> (if (scale) Scales.TYPES.map { it.code }.filter { it in types } else arps.sorted().map { "$it" }).flatMap { k ->
            octs.sorted().flatMap { o -> Scales.LEVELS.filter { it in levels }.map { Rankings.Trial(scale, Tonality.ROOTS[pc], k, o, it).key } } } }
        fun draw() {
            val c = column(); val box = card()
            val end = button("", primary = true) { val a = all(); if (a.size > 60) tell("Un rànquing pot tenir fins a 60 proves. Tria'n menys.") else add(a) }
            val sum = text("", 16f).apply { gravity = Gravity.CENTER_HORIZONTAL }
            fun count() {
                val a = all(); end.text = "Afegeix " + octaves(a.size, "prova", "proves")
                fun list(x: List<String>) = if (x.size < 2) x.joinToString() else x.dropLast(1).joinToString(", ") + " i " + x.last()
                val what = if (scale) list(Scales.TYPES.filter { it.code in types }.map { it.name }) else if (arps.size == 1) Arpeggios.ALL.first { it.number in arps }.label(Tonality.ROOTS[roots.min()]) else "${arps.size} arpegis"
                val keys = list(roots.sorted().map { Tonality.ROOTS[it].name.replaceFirstChar { c -> c.uppercase() } })
                sum.text = (if (!scale && arps.size == 1 && roots.size == 1) what else "$keys: $what") + "\n" + list(octs.sorted().map { "$it" }) + (if (octs == setOf(1)) " octava · " else " octaves · ") + list(Scales.LEVELS.filter { it in levels }.map { it.name })
            }
            fun caption(t: String) = box.put(text(t, 14f, muted = true), 12)
            box.put(choices(listOf(true, false), { if (it) "Escales" else "Arpegis" }, mutableSetOf(scale), 2, false).also { b ->
                val line = b.getChildAt(0) as LinearLayout; (0..1).forEach { k -> line.getChildAt(k).setOnClickListener { scale = k == 0; draw() } } })
            box.put(text("Pots triar més d'una opció de cada.", 15f), 12)
            caption("Tonalitats"); box.put(choices(Tonality.ROOTS.map { it.pc }, { Tonality.ROOTS[it].name.replaceFirstChar { x -> x.uppercase() } }, roots, 6, true) { if (scale) count() else draw() }, 4)
            if (scale) { caption("Tipus d'escala"); box.put(choices(Scales.TYPES.map { it.code }, { k -> Scales.TYPES.first { it.code == k }.name.replaceFirstChar { it.uppercase() } }, types, 2, true, ::count), 4) }
            else {
                caption("Arpegis: ${arps.size}")
                box.put(LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL
                    listOf("Galamian" to Arpeggios.GALAMIAN, "Flesch" to Arpeggios.FLESCH, "Tots" to Arpeggios.ALL).forEachIndexed { i, (n, l) ->
                        addView(button(n) { arps.clear(); l.mapTo(arps) { it.number }; draw() }, LinearLayout.LayoutParams(0, px(44), 1f).apply { if (i > 0) leftMargin = px(5) }) } }, 4)
                val root = Tonality.ROOTS[roots.min()]
                Arpeggios.ALL.forEach { a -> box.put(CheckBox(this).apply {
                    text = "${a.label(root)}  (${a.systems})"; textSize = 15f; isChecked = a.number in arps; minHeight = px(44)
                    setOnClickListener { if (!arps.remove(a.number)) arps.add(a.number); if (arps.isEmpty()) arps.add(a.number); draw() } }) }
            }
            caption("Octaves"); box.put(choices(listOf(1, 2, 3, 4), { "$it" }, octs, 4, true, ::count), 4)
            caption("Dificultat"); box.put(choices(Scales.LEVELS, { "${it.name}\n±${it.cents.toInt()}" }, levels, 4, true, ::count), 4)
            c.put(box); count(); c.put(sum, 10); c.put(end, 10, 52)
            val y = (holder.getChildAt(0) as? ScrollView)?.scrollY ?: 0
            val same = title == "Afegeix proves"
            show("Afegeix proves", subtitle, c)
            if (same) holder.getChildAt(0).let { s -> s.post { s.scrollTo(0, y) } }
        }
        draw()
    }

    private fun manage(id: Int) = loading(Rankings.mine(this).firstOrNull { it.id == id }?.name ?: "Rànquing", "Gestiona", "ranquing", id(id)) { c, r ->
        val name = r.getString("name"); val code = r.getString("code")
        title = name
        fun change(path: String, body: JSONObject) = ask(path, body) { Rankings.refresh(this, ::tell) { stack.last()() } }
        c.put(row(code, "Codi per entrar-hi", listOf(button("Comparteix", primary = true) { send("Entra al rànquing «$name» de Purgatònic amb el codi $code. A l'app: Reptes › Rànquings › Entra a un rànquing.") })))
        val people = r.getJSONArray("people").objects()
        val pending = people.filter { it.getBoolean("pending") }
        if (pending.isNotEmpty()) c.put(heading("Àlies per aprovar"))
        pending.forEachIndexed { i, p ->
            val body = { a: String -> id(id).put("member", p.getInt("id")).put("action", a).put("alias", p.getString("name")) }
            c.put(row(p.getString("name"), (if (p.getBoolean("doubt")) "Mira-te'l bé. " else "") + "Ara surt com a ${p.getString("shown")}",
                listOf(button("Aprova", primary = true) { change("participant", body("aprova")) }, button("Rebutja") { change("participant", body("rebutja")) })), if (i == 0) 0 else 8)
        }
        val lists = r.getJSONArray("lists").objects()
        c.put(heading("El rànquing"))
        c.put(row("Participants", if (people.isEmpty()) "Encara no hi ha entrat ningú" else octaves(people.size, "persona", "persones"), listOf(arrow())) { go { people(id) } })
        c.put(row("Què s'hi pot pujar", octaves(lists.size, "prova", "proves"), listOf(arrow())) { go { lists(id) } }, 8)
        val closed = r.getBoolean("closed")
        if (closed) c.put(text("Ara no accepta ningú més. Ho pots canviar al menú ⋮.", 14f, muted = true).apply { setPadding(px(4), px(12), 0, 0) })
        options("Canvia el nom" to {
            val f = field(30, name); val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(12), px(20), 0); put(f) }
            Celmat.style(box)
            AlertDialog.Builder(this).setTitle("Nom del rànquing").setView(box).setNegativeButton("Cancel·la", null).setPositiveButton("Canvia'l") { _, _ -> change("canvia", id(id).put("name", f.text.toString())) }.show(); Unit },
            "Canvia el codi" to { sure("El codi d'ara deixarà de servir per entrar. Els que ja hi són no han de fer res.", "Canvia'l") { change("canvia", id(id).put("newCode", true)) } },
            (if (closed) "Torna a acceptar gent" else "No acceptis ningú més") to { change("canvia", id(id).put("closed", !closed)) },
            "Esborra el rànquing" to { sure("Vols esborrar «$name» amb totes les marques? No es pot desfer.", "Esborra") {
                ask("esborra", id(id)) { Rankings.refresh(this, ::tell) { tab = 0; stack.clear(); go(::home) } } } })
    }

    private fun people(id: Int) = loading("Participants", Rankings.mine(this).firstOrNull { it.id == id }?.name, "ranquing", id(id)) { c, r ->
        val people = r.getJSONArray("people").objects()
        if (people.isEmpty()) c.put(text("Encara no hi ha entrat ningú. Comparteix el codi.", 15f, muted = true).apply { setPadding(px(4), 0, 0, 0) })
        people.forEachIndexed { i, p ->
            val n = p.getInt("marks"); val odd = p.getInt("odd")
            c.put(row(p.getString("name"), octaves(n, "marca", "marques") + if (odd > 0) " · $odd molt per sobre de les altres" else "", listOf(button("Treu") {
                sure("Vols treure ${p.getString("name")} i les seves marques? Si té el codi hi podria tornar a entrar: per evitar-ho, canvia'l després.", "Treu") {
                    ask("participant", id(id).put("member", p.getInt("id")).put("action", "treu")) { Rankings.refresh(this, ::tell) { stack.last()() } } } })), if (i == 0) 0 else 8)
        }
    }

    private fun lists(id: Int) = loading("Què s'hi pot pujar", Rankings.mine(this).firstOrNull { it.id == id }?.name, "ranquing", id(id)) { c, r ->
        val lists = r.getJSONArray("lists").objects(); val name = r.getString("name")
        trialRows(c, lists.map { it.getString("key") }) { k ->
            sure("Vols treure aquesta prova? S'esborraran totes les marques que hi ha.", "Treu") {
                ask("canvia", id(id).put("remove", lists.first { it.getString("key") == k }.getInt("trial"))) { Rankings.refresh(this, ::tell) { stack.last()() } } } }
        c.put(button("+ Afegeix proves") { go { trials(name) { ks -> ask("canvia", id(id).put("add", JSONArray(ks))) { Rankings.refresh(this, ::tell) { back() } } } } }, 8, 48)
    }

    // ---------------------------------------------------------------- codi mestre

    private fun teachers() = loading("Codis de professorat", "Només amb el codi mestre", "professors", JSONObject()) { c, r ->
        c.put(button("Crea un codi", primary = true) {
            val f = field(30); val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(px(20), px(12), px(20), 0); put(f); put(text("El nom només el veus tu.", 14f, muted = true), 6) }
            Celmat.style(box)
            AlertDialog.Builder(this).setTitle("Per a qui és?").setView(box).setNegativeButton("Cancel·la", null).setPositiveButton("Crea'l") { _, _ ->
                ask("professor-nou", JSONObject().put("name", f.text.toString())) { n -> sendTeacher(n.getString("code")); stack.last()() } }.show()
        }, 0, 52)
        r.getJSONArray("teachers").objects().forEachIndexed { i, t ->
            val detail = when { t.getBoolean("revoked") -> "Codi anul·lat"; t.getInt("devices") == 0 -> "Codi sense activar"; else -> octaves(t.getInt("rankings"), "rànquing", "rànquings") }
            c.put(row(t.getString("name"), detail, listOf(arrow())) { go { teacherOf(t.getInt("id")) } }, if (i == 0) 14 else 8)
        }
        c.put(text("Els noms només els veus tu.", 14f, muted = true).apply { setPadding(px(4), px(10), 0, 0) })
    }

    private fun sendTeacher(code: String) = send("El teu codi de professorat de Purgatònic és $code. És personal. Escriu-lo a l'app, a Ajustos › Professorat, i podràs crear rànquings.")

    private fun teacherOf(id: Int) = loading("Professorat", null, "professors", JSONObject()) { c, all ->
        val t = all.getJSONArray("teachers").objects().first { it.getInt("id") == id }
        val revoked = t.getBoolean("revoked"); val name = t.getString("name")
        title = name; actionBar?.subtitle = if (revoked) "Codi anul·lat" else "Activat en " + octaves(t.getInt("devices"), "aparell", "aparells")
        fun change(action: String) = ask("professor-canvia", JSONObject().put("teacher", id).put("action", action)) { r -> if (r.has("code")) sendTeacher(r.getString("code")); stack.last()() }
        if (!revoked) c.put(row(t.getString("code"), "Codi de professorat", listOf(button("Envia", primary = true) { sendTeacher(t.getString("code")) })))
        c.put(heading("Els seus rànquings"))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; c.put(list)
        ask("professor", JSONObject().put("teacher", id)) { p ->
            val rs = p.getJSONArray("rankings").objects()
            if (rs.isEmpty()) list.put(text("Encara no n'ha creat cap.", 15f, muted = true).apply { setPadding(px(4), 0, 0, 0) })
            rs.forEachIndexed { i, r -> list.put(row(r.getString("name"), counts(r), listOf(arrow())) { go { ever = false
                loading(r.getString("name"), name, "ranquing", id(r.getInt("id"))) { box, v -> lists(box, v, null) } } }, if (i == 0) 0 else 8) }
            if (rs.isNotEmpty()) list.put(text("Toca'n un per veure'n les marques. Només el pot canviar qui l'ha creat.", 14f, muted = true).apply { setPadding(px(4), px(8), 0, 0) })
            Celmat.style(list)
        }
        c.put(button("Fes-li un codi nou") { sure("El codi d'ara deixarà de servir, i $name haurà d'escriure el nou. Conserva tots els seus rànquings.", "Fes-lo") { change("codi-nou") } }, 24, 48)
        if (!revoked) c.put(button("Anul·la el codi") { sure("$name ja no podrà crear ni gestionar rànquings. Els que ha creat es conserven, i els participants hi poden continuar pujant marques.", "Anul·la'l") { change("anulla") } }, 8, 48)
    }

    override fun onCreateOptionsMenu(menu: android.view.Menu): Boolean { Modes.addSettings(menu); options.forEachIndexed { i, o -> menu.add(0, OPTION + i, 1 + i, o.first) }; AboutMenu.create(this, menu); return true }
    override fun onOptionsItemSelected(item: android.view.MenuItem): Boolean {
        if (item.itemId == android.R.id.home) { if (!back()) finish(); return true }
        options.getOrNull(item.itemId - OPTION)?.let { it.second(); return true }
        return Modes.handleSettings(this, item, inner = true) || AboutMenu.handle(this, item) || super.onOptionsItemSelected(item)
    }
    private companion object { const val OPTION = 7000 }
}
