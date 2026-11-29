package com.eversorm.weeklyschedule.domain

import com.eversorm.weeklyschedule.data.Activity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

class RemindersTest {
    private val wed10 = LocalDateTime.of(2026, 11, 25, 10, 0) // Wednesday 10:00

    @Test
    fun dailyTimeTodayOrTomorrow() {
        assertEquals(LocalDateTime.of(2026, 11, 25, 18, 30), nextDailyTime(wed10, 18 * 60 + 30))
        assertEquals(LocalDateTime.of(2026, 11, 26, 9, 0), nextDailyTime(wed10, 9 * 60))
        assertEquals(LocalDateTime.of(2026, 11, 26, 10, 0), nextDailyTime(wed10, 10 * 60)) // exactly now -> tomorrow
    }

    @Test
    fun weeklyTime() {
        assertEquals(LocalDateTime.of(2026, 11, 27, 19, 0), nextWeeklyTime(wed10, DayOfWeek.FRIDAY, 19 * 60))
        // Wednesday 09:00 already passed today -> next Wednesday
        assertEquals(LocalDateTime.of(2026, 12, 2, 9, 0), nextWeeklyTime(wed10, DayOfWeek.WEDNESDAY, 9 * 60))
    }

    @Test
    fun missingText() {
        val german = Activity(id = 1, name = "German", weeklyTarget = 3)
        val climbing = Activity(id = 2, name = "Climbing", weeklyTarget = 1)
        val progress = listOf(ActivityProgress(german, 1), ActivityProgress(climbing, 1))
        assertEquals("German: 2 left", missingSummary(progress))
        assertFalse(allGoalsReached(progress))

        val done = listOf(ActivityProgress(german, 3), ActivityProgress(climbing, 2))
        assertNull(missingSummary(done))
        assertTrue(allGoalsReached(done))
        assertFalse(allGoalsReached(emptyList()))
    }

    @Test
    fun rescheduleProposesRemainingDaysOfTheWeek() {
        val wed = LocalDate.of(2026, 11, 25)
        // Skipping Wednesday's session on Wednesday: Thu..Sun (all days, no rules)
        assertEquals((26..29).map { LocalDate.of(2026, 11, it) }, rescheduleOptions(wed, today = wed))
        // A Friday session skipped on Wednesday: Wed, Thu, Sat, Sun
        assertEquals(
            listOf(25, 26, 28, 29).map { LocalDate.of(2026, 11, it) },
            rescheduleOptions(LocalDate.of(2026, 11, 27), today = wed),
        )
        // Sunday: nothing left
        val sun = LocalDate.of(2026, 11, 29)
        assertEquals(emptyList<LocalDate>(), rescheduleOptions(sun, today = sun))
    }
}
