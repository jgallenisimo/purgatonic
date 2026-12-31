package cat.cellodrone.proves

/** Missatges motivadors del repte d'escales (textos de Jordi, 30-12-2026), segons les estrelles. */
object Praise {
    val EXTRAORDINARI = listOf(
        "Brutal! Ho has clavat!", "Espectacular! Quin nivell de precisió!", "Uau! Això és extraordinari!",
        "Impressionant! Gairebé impecable!", "Quina passada! Avui tot ha encaixat!", "Magistral! Una execució excepcional!",
        "Això ja són paraules majors!", "Quin nivellàs! Es nota la feina feta!", "Sublim! Has fregat la perfecció!",
        "Fantàstic! Precisió en estat pur!", "Rodó! No es pot demanar gaire més!",
        "Extraordinari! Avui la precisió ha estat protagonista!", "Uau! Això sí que és un gran resultat!",
        "De primera! Un resultat magnífic!", "Quina meravella! Tot molt ben treballat!")
    val MOLT_BE = listOf(
        "Excel·lent! Molt bona precisió.", "Fantàstic! Es nota que controles el que fas.",
        "Molt bé! Has treballat amb molta precisió.", "Gran resultat! Continua així.",
        "Això és tocar amb confiança i control!", "Molt bona feina! Cada detall compta.",
        "Has aconseguit un resultat magnífic!", "Quina precisió! Estàs consolidant molt bé els coneixements.",
        "Molt bé! La constància dona fruits.", "Enhorabona! Una prova de gran qualitat.",
        "Es nota que tens els conceptes ben treballats.", "Molt bon nivell! Ara toca mantenir aquesta precisió.")
    val EN_PROCES = listOf(
        "Molt bé! Ja tens una bona base. Continua treballant!", "Vas pel bon camí! Una mica més de pràctica i milloraràs.",
        "Cada intent t'ajuda a afinar una mica més.", "Bona feina! Encara hi ha detalls per polir.",
        "Els encerts ja hi són. Ara toca consolidar-los!", "Estàs avançant! No deixis de practicar.",
        "La precisió es construeix a poc a poc.", "Cada error és una pista per millorar.",
        "Tens moltes coses ben apreses. Continua afinant!", "No cal tenir pressa: la regularitat és important.",
        "Ja ho tens força ben encaminat!", "Un altre intent et pot ajudar a fer un pas endavant.")
    val CONSOLIDAR = listOf(
        "No passa res! Prova-ho una mica més lent i busca la precisió.",
        "Ves amb calma. Tocar més lent t'ajudarà a controlar millor cada nota.",
        "No tinguis pressa! Primer assegurem els encerts i després ja augmentarem la velocitat.",
        "Un bon exercici comença a poc a poc. Torna-ho a provar!",
        "Baixa una mica la velocitat i concentra't en fer-ho bé.",
        "Cada error t'ensenya alguna cosa. Prova-ho més lentament!",
        "Primer precisió, després velocitat. Tu pots!",
        "Dona't temps per pensar cada moviment. La millora arribarà.",
        "No cal córrer! Busca un ritme que et permeti encertar.",
        "Practicar més lentament és una bona manera de millorar.",
        "Anem pas a pas! Redueix una mica la velocitat i torna-ho a intentar.",
        "La precisió es construeix amb calma. Continua practicant!")

    /** A partir d'aquí, a més, una enhorabona destacada (Jordi, 30-12-2026). */
    const val CONGRATS = 95

    /** Una estrella: més lent; dues o tres: en procés; quatre o cinc: molt bé; i des del 95 %, extraordinari (Jordi, 31-12-2026). */
    fun band(percent: Int) = when { percent >= CONGRATS -> EXTRAORDINARI; Scales.starsOf(percent) >= 4 -> MOLT_BE; Scales.starsOf(percent) >= 2 -> EN_PROCES; else -> CONSOLIDAR }

    /** Un missatge a l'atzar de la franja, diferent de l'anterior. */
    fun pick(percent: Int, previous: String?, random: kotlin.random.Random = kotlin.random.Random): String {
        val options = band(percent).filter { it != previous }
        return options[random.nextInt(options.size)]
    }
}
