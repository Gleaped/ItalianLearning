package com.gleaped.italianlearning.domain.life

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.profile.StartLevel
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A line in Italian with its English. */
@Serializable
data class LifeLine(val it: String, val en: String)

/** One moment of a life in Italian, told in the first person as if it were already so. */
@Serializable
data class LifeMoment(
    val id: String,
    val level: String,
    val title: String,
    /** Day and time, "Lunedì, ore 8". */
    val `when`: String,
    val story: String,
    val english: String,
    /** Three lines to have ready. */
    val phrases: List<LifeLine>,
    /** The units and lessons that make it possible. */
    val needs: List<String>,
    /** The conversation that rehearses it. */
    val scene: String,
    /** The same moment for real: for someone in Italy, and for someone anywhere else. */
    val inItaly: LifeLine,
    val anywhere: LifeLine,
    /** What the letter from the future says about it. */
    val letter: LifeLine? = null,
)

@Serializable
data class LifeChapter(val level: String, val title: String, val english: String, val moments: List<LifeMoment>)

@Serializable
data class LifeBook(
    val chapters: List<LifeChapter>,
    /** How the letter from the future begins and ends. */
    val opening: LifeLine? = null,
    val closing: LifeLine? = null,
) {
    val moments: List<LifeMoment> get() = chapters.flatMap { it.moments }
}

/** One part of the letter from the future: in Italian once the learner is ready for its moment ([open]), in English until then. */
data class LetterPart(val text: LifeLine, val moment: LifeMoment?, val open: Boolean)

/** A moment that really happened, with the learner's own words about it. */
@Serializable
data class Lived(val id: String, val epochDay: Long, val note: String = "")

/** How close a moment is. */
enum class LifeStage(val italian: String, val english: String) {
    AHEAD("Più avanti", "On its way"),
    READY("Ci puoi provare", "You can try it"),
    REHEARSED("Provato", "Rehearsed"),
    LIVED("Vissuto", "Lived"),
}

/** One thing a moment needs: a unit, or a single lesson of it. */
data class LifeNeed(val unitId: String, val lessonId: String?, val title: String, val done: Boolean)

/** A moment with what the learner has done towards it. */
data class LifeStep(val moment: LifeMoment, val needs: List<LifeNeed>, val stage: LifeStage, val lived: Lived?)

/**
 * "La tua vita in italiano": the road to fluency as moments of a life instead of units and marks. A
 * moment lights up when its lessons are done, when its scene has been played to the end, and when the
 * learner says it has really happened. Pure Kotlin.
 */
object Life {
    private val json = Json { ignoreUnknownKeys = true }

    fun parse(text: String): LifeBook = json.decodeFromString(LifeBook.serializer(), text)

    /**
     * Every moment in order. What lies below [startLevel] counts as learned: nobody who starts at B1
     * has to do the lesson on ordering a coffee before they may order one.
     */
    fun steps(
        book: LifeBook,
        units: Map<String, CourseUnit>,
        unitDone: (String) -> Boolean,
        lessonDone: (String) -> Boolean,
        /** Scenes finished with their goal reached. */
        played: Set<String>,
        lived: List<Lived>,
        startLevel: StartLevel,
    ): List<LifeStep> = book.moments.map { m ->
        val needs = m.needs.mapNotNull { need(it, units, unitDone, lessonDone, startLevel) }
        val real = lived.firstOrNull { it.id == m.id }
        val stage = when {
            real != null -> LifeStage.LIVED
            m.scene in played -> LifeStage.REHEARSED
            needs.all { it.done } -> LifeStage.READY
            else -> LifeStage.AHEAD
        }
        LifeStep(m, needs, stage, real)
    }

    /**
     * "Una lettera dal futuro": the learner, a few years on, writes about the life they have now. The first and the
     * last lines can be read from the start; the rest turns into Italian as its moments come within reach.
     */
    fun letter(book: LifeBook, steps: List<LifeStep>): List<LetterPart> = buildList {
        book.opening?.let { add(LetterPart(it, null, true)) }
        steps.forEach { s -> s.moment.letter?.let { add(LetterPart(it, s.moment, s.stage != LifeStage.AHEAD)) } }
        book.closing?.let { add(LetterPart(it, null, true)) }
    }

    private fun need(id: String, units: Map<String, CourseUnit>, unitDone: (String) -> Boolean, lessonDone: (String) -> Boolean, start: StartLevel): LifeNeed? {
        fun known(level: String): Boolean = StartLevel.LEVEL_ORDER.indexOf(level) in 0 until start.index
        units[id]?.let { u -> return LifeNeed(u.id, null, u.title, unitDone(u.id) || known(u.level)) }
        val unit = units[id.substringBeforeLast("-l", "")] ?: return null
        val lesson = unit.lessons.firstOrNull { it.id == id } ?: return null
        return LifeNeed(unit.id, lesson.id, lesson.title, lessonDone(lesson.id) || known(unit.level))
    }

    /**
     * The moment to show next: one the learner can already try, from their own level up, before one that
     * still needs lessons. Moments of easier levels come last, for whoever has nothing else open.
     */
    fun next(steps: List<LifeStep>, startLevel: StartLevel): LifeStep? {
        val open = steps.filter { it.stage != LifeStage.LIVED }
        val own = open.filter { StartLevel.LEVEL_ORDER.indexOf(it.moment.level) >= startLevel.index }
        return own.firstOrNull { it.stage == LifeStage.READY }
            ?: own.firstOrNull { it.stage == LifeStage.AHEAD }
            ?: own.firstOrNull()
            ?: open.firstOrNull()
    }

    /** The first lesson still to do for [step], or null when all are done. */
    fun nextNeed(step: LifeStep): LifeNeed? = step.needs.firstOrNull { !it.done }
}

/** The moments that really happened, as kept in life.json. Pure Kotlin. */
object LifeLog {
    const val MAX_NOTE = 600

    @Serializable
    private data class Stored(val lived: List<Lived> = emptyList())

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(lived: List<Lived>): String = json.encodeToString(Stored.serializer(), Stored(lived))

    fun decode(raw: String?): List<Lived> =
        if (raw.isNullOrBlank()) emptyList() else runCatching { json.decodeFromString(Stored.serializer(), raw).lived }.getOrDefault(emptyList())

    /** [entry] added; a second time for the same moment keeps the first day and takes the new words. */
    fun add(lived: List<Lived>, entry: Lived): List<Lived> {
        val clean = entry.copy(note = entry.note.trim().take(MAX_NOTE))
        val before = lived.firstOrNull { it.id == entry.id } ?: return lived + clean
        return lived.map { if (it.id == entry.id) clean.copy(epochDay = before.epochDay) else it }
    }

    fun remove(lived: List<Lived>, id: String): List<Lived> = lived.filter { it.id != id }
}
