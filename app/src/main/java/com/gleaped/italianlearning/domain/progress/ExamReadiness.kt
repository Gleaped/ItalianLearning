package com.gleaped.italianlearning.domain.progress

import com.gleaped.italianlearning.content.CourseUnit
import com.gleaped.italianlearning.domain.practice.AttemptRecord
import kotlin.math.ceil
import kotlin.math.roundToInt

/** The parts of the CELI 3 exam and their converted point maxima (see docs/celi3-exam.md). */
enum class ExamPart(val italian: String, val english: String, val max: Int, val skill: Skill, val written: Boolean) {
    READING("Parte A", "Reading", 40, Skill.READING, true),
    WRITING("Parte B", "Writing", 40, Skill.WRITING, true),
    LANGUAGE("Parte C", "Grammar and vocabulary", 20, Skill.GRAMMAR, true),
    LISTENING("Parte D", "Listening", 40, Skill.LISTENING, true),
    ORAL("Orale", "Speaking", 60, Skill.SPEAKING, false),
}

/** Where an estimate sits against its pass mark. */
enum class Standing { BELOW, NEAR, ABOVE }

/** The estimated points of one exam part; null while there are too few answers. */
data class PartEstimate(val part: ExamPart, val points: Int?)

/** A rough estimate of the exam score on the official scale. */
data class Readiness(val parts: List<PartEstimate>, val written: Int?, val oral: Int?) {
    val overall: Int? get() = if (written != null && oral != null) written + oral else null
}

/**
 * Turns the accuracy per skill into points on the CELI 3 scale, to compare with the pass marks:
 * 84 of 140 written, 33 of 60 oral, 117 of 200 overall. It is a guide only, taken from simulated
 * papers ([fromMocks]); writing and speaking scores come from the learner's own checks.
 */
object ExamReadiness {
    const val WRITTEN_MAX = 140
    const val ORAL_MAX = 60
    const val WRITTEN_PASS = 84
    const val ORAL_PASS = 33
    const val OVERALL_PASS = 117

    fun estimate(scores: List<SkillScore>): Readiness = total(partsOf(scores))

    private fun partsOf(scores: List<SkillScore>): List<PartEstimate> {
        return ExamPart.entries.map { part ->
            val score = scores.firstOrNull { it.skill == part.skill }
            // Recent answers say more about now than the whole history.
            val percent = score?.recent?.percent ?: score?.overall?.percent
            PartEstimate(part, percent?.let { (part.max * it / 100.0).roundToInt() })
        }
    }

    private fun total(parts: List<PartEstimate>): Readiness {
        val written = parts.filter { it.part.written }
        val writtenPoints = if (written.all { it.points != null }) written.sumOf { it.points ?: 0 } else null
        val oralPoints = parts.firstOrNull { !it.part.written }?.points
        return Readiness(parts, writtenPoints, oralPoints)
    }

    /** The lessons that simulate a paper of the exam: the timed ones. */
    fun mockLessonIds(units: Collection<CourseUnit>): Set<String> =
        units.flatMap { it.lessons }.filter { it.timed }.map { it.id }.toSet()

    /** The estimate from simulated papers alone: ordinary lesson answers are too easy to say anything about the exam. */
    fun fromMocks(attempts: List<AttemptRecord>, mockLessonIds: Set<String>, todayEpochDay: Long): Readiness =
        estimate(SkillStats.bySkill(attempts.filter { it.lessonId in mockLessonIds }, todayEpochDay))

    /**
     * The estimate from marked papers: the latest mark of each part, and the learner's own scores
     * for a full oral ([oralPoints]). Papers taken before marks were kept still count, by accuracy.
     */
    fun fromPapers(
        results: List<MockResult>,
        oralPoints: Int?,
        attempts: List<AttemptRecord>,
        mockLessonIds: Set<String>,
        todayEpochDay: Long,
    ): Readiness {
        val older = fromMocks(attempts, mockLessonIds, todayEpochDay)
        return total(
            older.parts.map { old ->
                val marked = if (old.part == ExamPart.ORAL) oralPoints else results.lastOrNull { it.part == old.part }?.points
                when {
                    marked != null -> PartEstimate(old.part, marked)
                    // Handing in a text or speaking says nothing about its mark: only the four criteria do.
                    old.part == ExamPart.WRITING || old.part == ExamPart.ORAL -> PartEstimate(old.part, null)
                    else -> old
                }
            },
        )
    }

    /** Within about 7% of the maximum either side of the pass mark counts as near. */
    fun standing(points: Int, pass: Int, max: Int): Standing {
        val margin = ceil(max * 0.07).toInt()
        return when {
            points >= pass + margin -> Standing.ABOVE
            points >= pass - margin -> Standing.NEAR
            else -> Standing.BELOW
        }
    }
}

/** The countdown and the weekly pace towards an exam date. Pure Kotlin. */
object ExamPlan {
    /** The levels that make up the path to CELI 3 (B2); those below the learner's start are left out by the caller. */
    val PATH_LEVELS = setOf("A1", "A2", "B1", "B2")

    /** Days from [todayEpochDay] to the exam; negative once it has passed. */
    fun daysLeft(examEpochDay: Long, todayEpochDay: Long): Int = (examEpochDay - todayEpochDay).toInt()

    /**
     * The weeks for a whole simulation: about a month before the exam, while there is time to work on what it shows,
     * and again shortly before it, but never in the last days.
     */
    fun simulationWeek(daysLeft: Int): Boolean = daysLeft in 26..32 || daysLeft in 10..14

    /** Whether to suggest a simulation today, [daysSince] days after a part of one was last done: once in each of those weeks. */
    fun simulationDue(daysLeft: Int, daysSince: Int?): Boolean = simulationWeek(daysLeft) && (daysSince == null || daysSince > SIMULATION_REST_DAYS)

    private const val SIMULATION_REST_DAYS = 7

    /** Lessons still to do on the path to B2. */
    fun remainingLessons(levels: List<CourseProgress.LevelProgress>): Int =
        levels.filter { it.levelId in PATH_LEVELS }.sumOf { (it.total - it.completed).coerceAtLeast(0) }

    /** Whole lessons a week that finish [remaining] before the exam; null when there is no time left. */
    fun lessonsPerWeek(remaining: Int, daysLeft: Int): Int? = when {
        remaining <= 0 -> 0
        daysLeft <= 0 -> null
        else -> ceil(remaining * 7.0 / daysLeft).toInt().coerceAtLeast(1)
    }
}
