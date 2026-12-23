package com.gleaped.italianlearning.domain.profile

/** Where the learner joins the course. Everything below it counts as known; nothing below it is closed. */
enum class StartLevel(val id: String, val italian: String, val english: String, val example: String) {
    A1("A1", "Parto da zero", "Starting from zero", "New to Italian, or a few words"),
    A2("A2", "Un po'", "A little", "I can order a coffee and introduce myself"),
    B1("B1", "Me la cavo", "I get by", "I can tell you about my weekend"),
    B2("B2", "Bene", "Well", "I can argue a point"),
    ;

    companion object {
        /** For a learner who never chose: the course started at B1 before the choice existed. */
        val DEFAULT = B1

        fun of(id: String?): StartLevel = entries.firstOrNull { it.id == id } ?: DEFAULT

        /** The course levels in order; the first four are the ones a learner can start at. */
        val LEVEL_ORDER = listOf("A1", "A2", "B1", "B2", "C1")

        /** How soon an item of [level] should come up for a learner at [learner]: their own level first, then easier ones, then harder ones. */
        fun distance(level: String, learner: String): Int {
            val gap = LEVEL_ORDER.indexOf(learner) - LEVEL_ORDER.indexOf(level)
            return if (gap >= 0) gap else LEVEL_ORDER.size - gap
        }

        /** The highest of the [offered] levels that is not above [learner]; the lowest when all are. */
        fun fit(learner: String, offered: List<String>): String {
            val at = LEVEL_ORDER.indexOf(learner)
            val sorted = offered.sortedBy { LEVEL_ORDER.indexOf(it) }
            return sorted.lastOrNull { LEVEL_ORDER.indexOf(it) <= at } ?: sorted.first()
        }

        /** The exam corner shows from B1, or for anyone who has set an exam date. */
        fun examMatters(learner: String, examDateEpochDay: Long): Boolean =
            examDateEpochDay > 0L || LEVEL_ORDER.indexOf(learner) >= LEVEL_ORDER.indexOf("B1")
    }

    /** Position of this level in [LEVEL_ORDER]. */
    val index: Int get() = LEVEL_ORDER.indexOf(id)
}

/** One question of the short placement check. */
data class PlacementQuestion(val level: StartLevel, val sentence: String, val options: List<String>, val answer: Int)

/**
 * "Not sure?": up to twelve questions, three a level, easiest first. It stops at the first level
 * where fewer than two of three are right and suggests starting there. A suggestion only: the
 * learner can pick another level on the same page. Pure Kotlin.
 */
object Placement {
    private const val NEEDED = 2

    val questions: List<PlacementQuestion> = listOf(
        PlacementQuestion(StartLevel.A1, "Come ___? — Mi chiamo Anna.", listOf("si chiamano", "ti chiami", "mi chiamo"), 1),
        PlacementQuestion(StartLevel.A1, "Vorrei ___ caffè, per favore.", listOf("un", "una", "gli"), 0),
        PlacementQuestion(StartLevel.A1, "Domani io ___ al cinema con Marco.", listOf("vai", "va", "vado"), 2),
        PlacementQuestion(StartLevel.A2, "Ieri sera ___ una pizza buonissima.", listOf("sono mangiato", "ho mangiato", "mangerò"), 1),
        PlacementQuestion(StartLevel.A2, "Da bambino, ogni estate ___ al mare.", listOf("andavo", "andrò", "andare"), 0),
        PlacementQuestion(StartLevel.A2, "Hai visto Laura? — Sì, ___ ho vista ieri.", listOf("le", "gli", "l'"), 2),
        PlacementQuestion(StartLevel.B1, "Se avessi più tempo, ___ di più.", listOf("leggerei", "leggessi", "leggerò"), 0),
        PlacementQuestion(StartLevel.B1, "Penso che Paolo ___ ragione.", listOf("avere", "abbiano", "abbia"), 2),
        PlacementQuestion(StartLevel.B1, "È il ragazzo ___ ti ho parlato.", listOf("che", "di cui", "a cui"), 1),
        PlacementQuestion(StartLevel.B2, "Se me l'avessi detto prima, ___ ad aiutarti.", listOf("sarei venuto", "verrò", "fossi venuto"), 0),
        PlacementQuestion(StartLevel.B2, "Nonostante ___ tardi, siamo usciti lo stesso.", listOf("sarebbe", "essere", "fosse"), 2),
        PlacementQuestion(StartLevel.B2, "Credevo che ___ già partiti.", listOf("saranno", "fossero", "essere"), 1),
    )

    /** The question after the [given] answers (true = right), or null when the result is known. */
    fun next(given: List<Boolean>): PlacementQuestion? = if (result(given) != null) null else questions.getOrNull(given.size)

    /** Where to start, or null while more answers are needed. */
    fun result(given: List<Boolean>): StartLevel? {
        StartLevel.entries.forEach { level ->
            val places = questions.indices.filter { questions[it].level == level }
            val answers = places.mapNotNull { given.getOrNull(it) }
            val right = answers.count { it }
            val wrong = answers.size - right
            if (wrong > places.size - NEEDED) return level
            if (answers.size < places.size) return null
        }
        return StartLevel.entries.last()
    }
}
