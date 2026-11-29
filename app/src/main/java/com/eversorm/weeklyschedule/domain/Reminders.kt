package com.eversorm.weeklyschedule.domain

import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters

/* Pure time calculations for the notifications (unit-tested). */

fun timeOfDay(minutes: Int): LocalTime = LocalTime.of(minutes / 60, minutes % 60)

/** "18:30" */
fun formatTime(minutes: Int): String = "%02d:%02d".format(minutes / 60, minutes % 60)

/** The next moment (strictly after [now]) at the given time of day: today if still ahead, else tomorrow. */
fun nextDailyTime(now: LocalDateTime, minutes: Int): LocalDateTime {
    val todayAt = now.toLocalDate().atTime(timeOfDay(minutes))
    return if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)
}

/** The next moment (strictly after [now]) on the given weekday at the given time. */
fun nextWeeklyTime(now: LocalDateTime, day: DayOfWeek, minutes: Int): LocalDateTime {
    val candidate = now.toLocalDate().with(TemporalAdjusters.nextOrSame(day)).atTime(timeOfDay(minutes))
    return if (candidate.isAfter(now)) candidate else candidate.plusWeeks(1)
}

/**
 * Text of the "still missing this week" notification, e.g. "German: 2 left · Climbing: 1 left".
 * Null when every goal is reached (then no notification is sent).
 */
fun missingSummary(progress: List<ActivityProgress>): String? {
    val missing = progress.filter { it.target > 0 && !it.activity.archived && it.done < it.target }
    if (missing.isEmpty()) return null
    return missing.joinToString(" · ") { "${it.activity.name}: ${it.target - it.done} left" }
}

/** True when there is at least one goal and all goals are reached. */
fun allGoalsReached(progress: List<ActivityProgress>): Boolean {
    val goals = progress.filter { it.target > 0 && !it.activity.archived }
    return goals.isNotEmpty() && goals.all { it.reached }
}
