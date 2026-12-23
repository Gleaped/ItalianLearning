package com.gleaped.italianlearning.domain.reminders

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit

/** One user-configured reminder. [days] empty means the reminder never fires. */
data class ReminderSpec(
    val id: Long,
    val hour: Int,
    val minute: Int,
    val days: Set<DayOfWeek>,
    val enabled: Boolean = true,
)

/**
 * Pure scheduling rules for practice reminders.
 *
 * Only one alarm is ever registered with the OS: the earliest upcoming reminder.
 * When it fires, the app posts (or suppresses) the notification and asks the
 * planner for the next one.
 *
 * Quiet mode: if the app has not been opened for [inactiveThreshold] (2 days) at
 * the moment a reminder would fire, at most one reminder is delivered per
 * calendar day, until the user opens the app again. The longer the app stays closed,
 * the rarer they get: every third day after a week, once a week after a month ([gapDays]).
 */
object ReminderPlanner {

    val inactiveThreshold: Duration = Duration.ofDays(2)

    fun isInactiveAt(at: Instant, lastOpened: Instant?): Boolean =
        lastOpened != null && Duration.between(lastOpened, at) >= inactiveThreshold

    /** Days there must be between two reminders at [at]: 0 while the app is in use, then ever more. */
    fun gapDays(at: Instant, lastOpened: Instant?): Long {
        val away = lastOpened?.let { Duration.between(it, at) } ?: return 0
        return when {
            away >= Duration.ofDays(30) -> 7
            away >= Duration.ofDays(7) -> 3
            away >= inactiveThreshold -> 1
            else -> 0
        }
    }

    /** Whether a reminder at [at] keeps the distance [gapDays] asks for since the last one shown. */
    private fun farEnough(at: ZonedDateTime, lastOpened: Instant?, lastFired: Instant?): Boolean {
        // One shown "later" than now comes from a phone whose clock was ahead; it must not silence the rest.
        val last = lastFired?.takeIf { !it.isAfter(at.toInstant()) }?.atZone(at.zone)?.toLocalDate() ?: return true
        return ChronoUnit.DAYS.between(last, at.toLocalDate()) >= gapDays(at.toInstant(), lastOpened)
    }

    /**
     * Next moment a notification should be shown, strictly after [now], or null if none
     * (paused, no enabled reminders, or no selected days).
     */
    fun nextFireTime(
        reminders: List<ReminderSpec>,
        now: ZonedDateTime,
        lastOpened: Instant?,
        lastFired: Instant?,
        paused: Boolean,
    ): ZonedDateTime? {
        if (paused) return null
        val active = reminders.filter { it.enabled && it.days.isNotEmpty() && validTime(it) }
        if (active.isEmpty()) return null
        val zone: ZoneId = now.zone
        val today = now.toLocalDate()

        // 8 days covers "same weekday next week" for a reminder earlier than now today.
        // Another week covers the longest gap of quiet mode, for a reminder on one weekday only.
        for (offset in 0L..15L) {
            val date = today.plusDays(offset)
            val candidates = active
                .filter { date.dayOfWeek in it.days }
                .map { ZonedDateTime.of(date, LocalTime.of(it.hour, it.minute), zone) }
                .filter { it.isAfter(now) }
                .sorted()
            for (t in candidates) {
                if (farEnough(t, lastOpened, lastFired)) return t
            }
        }
        return null
    }

    /** Checked again when an alarm actually fires, since state may have changed since scheduling. */
    fun shouldNotify(
        now: ZonedDateTime,
        lastOpened: Instant?,
        lastFired: Instant?,
        paused: Boolean,
        /** The learner asked for no reminders on a day they have already practised. */
        quietAfterPractice: Boolean = false,
        practicedToday: Boolean = false,
    ): Boolean {
        if (paused) return false
        if (quietAfterPractice && practicedToday) return false
        return farEnough(now, lastOpened, lastFired)
    }

    /** How long "Later" on a reminder waits before it comes back. */
    val snooze: Duration = Duration.ofHours(1)

    private fun validTime(r: ReminderSpec) = r.hour in 0..23 && r.minute in 0..59
}
