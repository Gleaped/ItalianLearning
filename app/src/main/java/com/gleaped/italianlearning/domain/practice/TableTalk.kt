package com.gleaped.italianlearning.domain.practice

import com.gleaped.italianlearning.domain.speech.Place
import kotlin.random.Random

data class TableQuestion(val text: String, val right: String, val wrong: List<String>)

/**
 * A meal with the family: [turns] between several people, [questions] about it, then what somebody asks the learner
 * ([asked]) with two [answers] that would do, and what there was to hear ([note]).
 */
data class TableTalk(
    val id: String,
    val level: String,
    val title: String,
    val scene: String,
    val turns: List<LiveTurn>,
    val questions: List<TableQuestion>,
    val asked: LiveTurn,
    val answers: List<String>,
    val note: String,
    val place: Place = Place.TABLE,
    /** What happened before, in Italian; empty where every talk stands alone. */
    val before: String = "",
) {
    /** Those who speak, in the order they are first heard. */
    val present: List<Char> get() = turns.map { it.voice }.distinct()

    /** A woman and a man tell the story so far in turn: she the first episode, he the second. Mirrored in render_pack.py. */
    val manTells: Boolean get() = (id.takeLastWhile(Char::isDigit).toIntOrNull() ?: 0) % 2 == 0

    /** For [LiveListening]'s studio: the whole talk as one piece in its place. */
    val piece: LivePiece get() = LivePiece(id, level, place, title, turns, "", "", emptyList(), "")
}

/**
 * "A tavola": the hardest thing for a learner is not a fast speaker but five of them, changing subject and answering
 * one another. The same six people come back at every meal, always with the same voices, so that the ear learns who is
 * speaking and can give its attention to what they mean. Pure Kotlin.
 */
object TableTalks {
    data class Person(val name: String, val who: String)

    val PEOPLE = mapOf(
        'a' to Person("Giulia", "Rosa's daughter"),
        'b' to Person("Marco", "Giulia's husband"),
        'c' to Person("Nonno Aldo", "the grandfather"),
        'd' to Person("Rosa", "the mother"),
        'e' to Person("Chiara", "Giulia's friend"),
        'f' to Person("Zio Dino", "Rosa's brother"),
    )

    /** The voices of the "Radiodramma" ([RadioDrama]). */
    val CAST = mapOf(
        'a' to Person("Marta", "took the wrong suitcase"),
        'b' to Person("Davide", "works at the lost property office"),
        'c' to Person("Ettore", "mends violins"),
        'd' to Person("L'ispettrice Bassi", "of the police"),
        'e' to Person("Sonia", "Marta's best friend"),
        'f' to Person("Corrado Valenti", "very polite, and in a hurry"),
    )

    fun parse(text: String): List<TableTalk> {
        val out = ArrayList<TableTalk>()
        var head: List<String>? = null
        var turns = ArrayList<LiveTurn>()
        var questions = ArrayList<TableQuestion>()
        var asked: LiveTurn? = null
        var before = ""
        var answers = ArrayList<String>()
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.length < 2 || line[0] == '#') continue
            val rest = line.drop(1).trim()
            when {
                line[0] == '@' -> {
                    head = rest.split('|').map { it.trim() }
                    turns = ArrayList()
                    questions = ArrayList()
                    asked = null
                    before = ""
                    answers = ArrayList()
                }
                line[0] == '<' -> before = rest
                line[0] == '?' -> questions += TableQuestion(rest, "", emptyList())
                line[0] == '=' -> questions += (questions.removeLastOrNull() ?: continue).copy(right = rest)
                line[0] == '-' -> questions += (questions.removeLastOrNull() ?: continue).let { it.copy(wrong = it.wrong + rest) }
                line[0] == '~' -> answers += rest
                line[0] == '!' -> {
                    val h = head?.takeIf { it.size in 4..5 } ?: continue
                    out += TableTalk(h[0], h[1], h[2], h[3], turns, questions, asked ?: continue, answers, LiveListening.quoted(rest), h.getOrNull(4)?.let(Place::of) ?: Place.TABLE, before)
                }
                line[0] in PEOPLE && line[1] == ':' -> turns += LiveTurn(line[0], line.drop(2).trim())
                line[0] in PEOPLE && line[1] == '>' -> asked = LiveTurn(line[0], line.drop(2).trim())
            }
        }
        return out
    }

    fun options(question: TableQuestion, random: Random): List<String> = (question.wrong + question.right).shuffled(random)

    /** The meal to offer: one due again, then the first not heard yet from the learner's [level] down, then up, then the one heard longest ago. */
    fun next(all: List<TableTalk>, level: String, states: Map<String, ItemMemory>, today: Long): TableTalk? {
        val order = RealItalian.LEVELS
        val own = order.indexOf(level)
        fun distance(t: TableTalk) = (order.indexOf(t.level) - own).let { if (it <= 0) -it else it + order.size }
        return all.filter { t -> states[t.id]?.let { it.due <= today && it.box < DrillMemory.LEARNED } == true }.minByOrNull { states.getValue(it.id).due }
            ?: all.filter { it.id !in states }.minByOrNull(::distance)
            ?: all.minByOrNull { states[it.id]?.due ?: 0 }
    }
}
