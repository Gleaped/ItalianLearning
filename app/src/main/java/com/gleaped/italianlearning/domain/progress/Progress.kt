package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.content.Course
import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.content.Lesson
import com.gleaped.italianlearning.content.UnitRef
import com.gleaped.italianlearning.domain.profile.StartLevel

/**
 * Streak = days practised in a row, ending today (or yesterday, if today is still open).
 * One missed day is forgiven as a rest day, at most one in any [REST_WINDOW] days, so a
 * single bad day does not wipe out weeks of work. Rest days are not counted.
 */
object Streak {
    /** Rest days used must be at least this many days apart. */
    const val REST_WINDOW = 7

    fun current(activeEpochDays: Collection<Long>, todayEpochDay: Long): Int {
        if (activeEpochDays.isEmpty()) return 0
        val days = activeEpochDays.toHashSet()
        var day = if (todayEpochDay in days) todayEpochDay else todayEpochDay - 1
        var count = 0
        var lastRest: Long? = null
        while (true) {
            if (day in days) {
                count++
                day--
                continue
            }
            // A missed day only counts as a rest day when practice came before it.
            val restAllowed = (day - 1) in days && (lastRest == null || lastRest - day >= REST_WINDOW)
            if (!restAllowed) break
            lastRest = day
            day--
        }
        return count
    }
}

enum class UnitStatus { UNLOCKED, LOCKED, COMING_SOON }

/**
 * Course navigation rules:
 *  - remedial and foundation (A1, A2) units are always open when available
 *  - exam-preparation units (CELI3) are always open when available; they are not part
 *    of the main path
 *  - units whose level is not declared in course.json are treated like exam units
 *    (open, off the main path) rather than being hidden or blocking the path
 *  - main-path units (B1 → B2 → C1, by order) open one after another: a unit is
 *    open when every lesson of the previous available unit is complete
 *  - `available: false` units are "coming soon"
 *  - the learner joins at [startLevel]: path units of lower levels are open too, and the next
 *    lesson comes from the first unfinished unit from there on, A1 and A2 included
 */
class CourseProgress(
    private val course: Course,
    private val units: Map<String, CourseUnit>,
    private val completedLessons: Set<String>,
    private val unlockAll: Boolean = false,
    private val startLevel: StartLevel = StartLevel.DEFAULT,
) {
    private val remedialLevels: Set<String> = course.levels.filter { it.alwaysOpen }.map { it.id }.toSet()
    private val pathLevels: Set<String> = course.levels.filter { !it.alwaysOpen && !it.isExam }.map { it.id }.toSet()
    private val levelOrder: Map<String, Int> = course.levels.mapIndexed { i, l -> l.id to i }.toMap()

    /** Main path in study order (B1 → B2 → C1: by level order then unit order). */
    val mainPath: List<UnitRef> = course.units
        .filter { it.level in pathLevels }
        .sortedWith(compareBy({ levelOrder[it.level] ?: Int.MAX_VALUE }, { it.order }))

    /** The core levels from [startLevel] up, in order: where the next lesson comes from. */
    private val studyLevels: List<String> = StartLevel.LEVEL_ORDER.drop(startLevel.index)

    /** Every core unit from the chosen level up, in study order. */
    val studyPath: List<UnitRef> = course.units
        .filter { it.level in studyLevels }
        .sortedWith(compareBy({ studyLevels.indexOf(it.level) }, { it.order }))

    private fun isBelowStart(ref: UnitRef): Boolean =
        ref.level in StartLevel.LEVEL_ORDER && ref.level !in studyLevels

    fun isRemedial(ref: UnitRef): Boolean = ref.level in remedialLevels

    /** Open-access units outside the main path: exam prep and units of undeclared levels. */
    fun isOffPath(ref: UnitRef): Boolean = ref.level !in remedialLevels && ref.level !in pathLevels

    fun isUnitComplete(unitId: String): Boolean {
        val unit = units[unitId] ?: return false
        return unit.lessons.isNotEmpty() && unit.lessons.all { it.id in completedLessons || skipped(unitId, it) }
    }

    /** The furthest unit of the study order in which a lesson has been done. */
    private val furthest: Int by lazy {
        order.indexOfLast { id -> units[id]?.lessons.orEmpty().any { it.id in completedLessons } }
    }

    private val order: List<String> = course.units
        .filter { it.level in StartLevel.LEVEL_ORDER }
        .sortedWith(compareBy({ StartLevel.LEVEL_ORDER.indexOf(it.level) }, { it.order }))
        .map { it.id }

    /** A lesson added to a unit the learner has already gone past: open to anyone who wants it, but it holds nobody up. */
    fun skipped(unitId: String, lesson: Lesson): Boolean = lesson.added && order.indexOf(unitId) < furthest

    fun status(ref: UnitRef): UnitStatus {
        if (!ref.available || units[ref.id] == null) return UnitStatus.COMING_SOON
        if (unlockAll || isRemedial(ref) || isOffPath(ref) || isBelowStart(ref)) return UnitStatus.UNLOCKED
        val index = mainPath.indexOfFirst { it.id == ref.id }
        if (index <= 0) return UnitStatus.UNLOCKED
        val previous = mainPath.subList(0, index).lastOrNull { it.available && units[it.id] != null }
            ?: return UnitStatus.UNLOCKED
        if (isBelowStart(previous)) return UnitStatus.UNLOCKED
        return if (isUnitComplete(previous.id)) UnitStatus.UNLOCKED else UnitStatus.LOCKED
    }

    /** The level of the next lesson, or the last level once every lesson is done. */
    fun learnerLevel(): String = nextLesson()?.first?.level?.takeIf { it in StartLevel.LEVEL_ORDER } ?: StartLevel.LEVEL_ORDER.last()

    /** First incomplete lesson on the study path that is unlocked. */
    fun nextLesson(): kotlin.Pair<CourseUnit, Lesson>? {
        for (ref in studyPath) {
            if (status(ref) != UnitStatus.UNLOCKED) continue
            val unit = units[ref.id] ?: continue
            val lesson = unit.lessons.firstOrNull { it.id !in completedLessons && !skipped(unit.id, it) } ?: continue
            return unit to lesson
        }
        // The whole course is done: now the lessons added since are new.
        return studyPath.mapNotNull { units[it.id] }.firstNotNullOfOrNull { unit ->
            unit.lessons.firstOrNull { it.added && it.id !in completedLessons }?.let { unit to it }
        }
    }

    /** A lesson added to a unit the learner has gone past, the latest unit first: something new for a day of older things. */
    fun addedLesson(): kotlin.Pair<CourseUnit, Lesson>? = order.asReversed().firstNotNullOfOrNull { id ->
        val unit = units[id] ?: return@firstNotNullOfOrNull null
        unit.lessons.firstOrNull { it.id !in completedLessons && skipped(id, it) }?.takeIf { unit.lessons.any { l -> l.id in completedLessons } }?.let { unit to it }
    }

    /**
     * The next exam-preparation lesson that fits in a day's session: papers done against the clock
     * and long ones are for a day set aside. The papers of the exam take turns, so speaking and
     * listening are not left for the last weeks.
     */
    fun nextExamLesson(maxMinutes: Int = EXAM_STEP_MINUTES): kotlin.Pair<CourseUnit, Lesson>? {
        val examLevels = course.levels.filter { it.isExam }.map { it.id }.toSet()
        val open = course.units.filter { it.level in examLevels && it.available && it.id !in WRITING_UNITS && it.id != LEVEL_TEST }.sortedBy { it.order }.mapNotNull { units[it.id] }
        val papers = EXAM_PAPERS.map { ids -> ids.mapNotNull { id -> open.firstOrNull { it.id == id } } } +
            listOf(open.filter { unit -> EXAM_PAPERS.none { unit.id in it } })
        return papers
            .map { paper -> paper.flatMap { unit -> unit.lessons.filter { !it.timed && it.minutes <= maxMinutes }.map { unit to it } } }
            .filter { paper -> paper.any { it.second.id !in completedLessons } }
            // Whichever paper has had the fewest lessons so far.
            .minByOrNull { paper -> paper.count { it.second.id in completedLessons } }
            ?.first { it.second.id !in completedLessons }
    }

    /** The next part of a full mock paper, done against the clock: for a day with an hour to spare. */
    fun nextTimedPaper(): kotlin.Pair<CourseUnit, Lesson>? {
        val examLevels = course.levels.filter { it.isExam }.map { it.id }.toSet()
        val timed = course.units.filter { it.level in examLevels && it.available }.sortedBy { it.order }.mapNotNull { units[it.id] }
            .flatMap { unit -> unit.lessons.filter { it.timed }.map { unit to it } }
        return timed.firstOrNull { it.second.id !in completedLessons } ?: timed.firstOrNull()
    }

    /**
     * The next weekly writing task. For the exam it is a composition and a letter in turn, then the C1 workshop.
     * A learner at C1 with no exam ahead ([forExam] false) starts with the workshop.
     */
    fun nextWriting(forExam: Boolean = true): kotlin.Pair<CourseUnit, Lesson>? =
        if (!forExam && learnerLevel() == "C1") nextWriting(WORKSHOP) ?: nextWriting(WRITING_UNITS)
        else nextWriting(WRITING_UNITS) ?: nextWriting(WORKSHOP)

    private fun nextWriting(ids: List<String>): kotlin.Pair<CourseUnit, Lesson>? = ids.mapNotNull { units[it] }
        .mapNotNull { unit -> unit.lessons.withIndex().firstOrNull { it.value.id !in completedLessons }?.let { Triple(it.index, unit, it.value) } }
        .minByOrNull { it.first }
        ?.let { it.second to it.third }

    data class LevelProgress(val levelId: String, val title: String, val completed: Int, val total: Int, val plannedUnits: Int, val availableUnits: Int) {
        val fraction: Float get() = if (total == 0) 0f else completed.toFloat() / total
    }

    /** Progress in the core levels the learner is working through, from the chosen level up. */
    fun studyProgress(): List<LevelProgress> = levelProgress().filter { it.levelId in studyLevels && it.total > 0 }

    fun levelProgress(): List<LevelProgress> = course.levels.map { level ->
        val refs = course.units.filter { it.level == level.id }
        // A lesson added behind the learner never takes back progress already made.
        val lessons = refs.mapNotNull { units[it.id] }.flatMap { unit -> unit.lessons.filter { it.id in completedLessons || !skipped(unit.id, it) } }
        LevelProgress(
            levelId = level.id,
            title = level.title,
            completed = lessons.count { it.id in completedLessons },
            total = lessons.size,
            plannedUnits = refs.size,
            availableUnits = refs.count { it.available && units[it.id] != null },
        )
    }

    private companion object {
        const val EXAM_STEP_MINUTES = 20

        /** The units of each paper of the exam: reading, speaking, listening, language, writing. */
        private val EXAM_PAPERS = listOf(
            listOf("celi-01", "celi-07", "celi-11"),
            listOf("celi-13", "celi-05"),
            listOf("celi-02", "celi-12", "celi-08"),
            listOf("celi-03", "celi-10"),
            listOf("celi-04"),
        )

        /** The C-tests measure a level once a month (Progressi says when); they are no exam paper. */
        private const val LEVEL_TEST = "celi-14"

        /** One writing task a week (tools/authoring/scrivere.py); the day's plan gives them turns of their own. */
        private val WRITING_UNITS = listOf("celi-16", "celi-17")

        /** The C1 writing workshop (tools/authoring/scrivere_c1.py). */
        private val WORKSHOP = listOf("scr-c1-01")
    }
}
