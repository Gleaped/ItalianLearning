package com.gleaped.italianlearning.domain.speech

/**
 * Who is talking, as far as the words themselves tell: "Mi chiamo Elisa" and "sono arrivata" need
 * the woman's voice, "Grazie, dottore" is said to a man. Every pattern here is mirrored in
 * tools/audio/render_pack.py (own_voice, addressed_voice, starts_second), so the app asks for the
 * recordings the script made. Pure Kotlin.
 */
object SpeakerGender {
    /** The voice the speaker of [text] needs, or null when the words do not say. */
    fun ownVoice(text: String): String? {
        for (match in INTRODUCTION.findAll(text)) byName(match.groupValues[1])?.let { return it }
        OWN_ROLE.find(text)?.let { return byEnding(it.groupValues[1].lowercase()) }
        val endings = AGREEMENT.findAll(text).map { it.groupValues[1].lowercase() }.toSet()
        return endings.singleOrNull()?.let(::byEnding)
    }

    /** The voice of the person [text] is said to ("Signora Bruni, …"), or null when it does not say. */
    fun addressedVoice(text: String): String? {
        val title = TITLE.find(text)
        val name = CALLED.findAll(text).firstOrNull { it.groupValues[1] in WOMEN || it.groupValues[1] in MEN }
        return when {
            title != null && (name == null || title.range.first <= name.range.first) ->
                if (title.groupValues[1].lowercase() in WOMAN_TITLES) AudioKey.VOICE_MAIN else AudioKey.VOICE_SECOND
            name != null -> if (name.groupValues[1] in WOMEN) AudioKey.VOICE_MAIN else AudioKey.VOICE_SECOND
            else -> null
        }
    }

    /**
     * Whether the man starts a dialogue of [turns] nobody gave voices: the first turn that shows who
     * is talking, or who is being talked to, decides. Without a sign the woman starts.
     */
    fun startsSecond(turns: List<String>): Boolean {
        turns.forEachIndexed { index, turn ->
            val speaker = ownVoice(turn)
                ?: addressedVoice(turn)?.let { if (it == AudioKey.VOICE_MAIN) AudioKey.VOICE_SECOND else AudioKey.VOICE_MAIN }
            if (speaker != null) return (speaker == AudioKey.VOICE_SECOND) != (index % 2 == 1)
        }
        return false
    }

    private fun byName(name: String): String? = when {
        name in MEN -> AudioKey.VOICE_SECOND
        name in WOMEN -> AudioKey.VOICE_MAIN
        else -> byEnding(name.takeLast(1))
    }

    private fun byEnding(ending: String): String? = when (ending) {
        "o", "il" -> AudioKey.VOICE_SECOND
        "a", "la" -> AudioKey.VOICE_MAIN
        else -> null
    }

    private val MEN = (
        "Alessandro Andrea Antonio Battista Carlo Cesare Daniele Davide Elia Ettore Fabio Francesco Franco Gabriele Giorgio " +
            "Giovanni Giuseppe Lorenzo Luca Luigi Marco Marek Mario Matteo Mattia Michele Nicola Paolo Pietro Raffaele Roberto " +
            "Sandro Simone Stefano Tommaso"
        ).split(" ").toSet()
    private val WOMEN = (
        "Adele Alessandra Alice Anna Beatrice Caterina Chiara Elena Elisa Franca Francesca Giulia Ingrid Irene Laura Lucia Maria " +
            "Marta Martina Matilde Paola Roberta Sara Silvia Sofia Teresa Valentina"
        ).split(" ").toSet()
    private val WOMAN_TITLES = setOf("signora", "signorina", "dottoressa", "professoressa", "ingegnera", "avvocata", "assessora")

    private val INTRODUCTION = Regex("\\b(?:[Ss]ono|[Mm]i chiamo) ([A-Z][a-zàèéìòù]+)(?![a-zàèéìòù])(?! e )")
    private val OWN_ROLE = Regex("\\b[Ss]ono (la|il) (?:figlia|figlio|madre|padre|mamma|papà|mediatrice|moglie|marito)(?![a-zàèéìòù])")

    /** "sono andata", "ero così stanco": the speaker's own participles and adjectives. */
    private val AGREEMENT = Regex(
        "\\b(?:sono|ero|sarei|sarò|fossi)\\s+" +
            "(?:(?:appena|sempre|già|ancora|così|proprio|davvero|mai|molto|più|stat[oa])\\s+)?" +
            "(?:andat|arrivat|tornat|partit|rimast|stat|uscit|venut|entrat|nat|cresciut|salit|sces|diventat|riuscit|iscritt|" +
            "trasferit|svegliat|alzat|vestit|sentit|divertit|sbagliat|accort|pentit|abituat|laureat|sposat|innamorat|" +
            "addormentat|dimenticat|preoccupat|arrabbiat|fermat|sedut|pers|mess|fatt|res|stanc|sicur|content|pront|convint|" +
            "emozionat|stupit|sorpres|caut)([oa])(?![a-zàèéìòù])",
        RegexOption.IGNORE_CASE,
    )

    /** A title said to someone, or a guest being introduced; never "la signora del secondo piano". */
    private val TITLE = Regex(
        "(?:^|[.!?,:] |[Bb]uongiorno |[Bb]uonasera |[Gg]razie |[Cc]on la |[Cc]on il |[Cc]on l')" +
            "([Ss]ignora|[Ss]ignorina|[Dd]ottoressa|[Pp]rofessoressa|[Ii]ngegnera|[Aa]vvocata|[Aa]ssessora|" +
            "[Ss]ignor|[Dd]ottore|[Dd]ottor|[Pp]rofessore|[Pp]rofessor)(?=[,.?!]| [A-Z])",
    )
    private val CALLED = Regex(
        "(?:^|[.!?,] |[Aa]llora |[Cc]iao |[Gg]razie |[Cc]on |[Cc]on noi )([A-Z][a-z]+)(?=[,.?!]| [A-Z][a-z]+,)",
    )
}
