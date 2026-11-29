package com.eversorm.weeklyschedule.domain

import java.time.LocalDate

/**
 * Days a skipped session can be moved to: the remaining days of its own week (today or
 * later), except the day it is on now. No other rules: you decide what fits.
 */
fun rescheduleOptions(sessionDate: LocalDate, today: LocalDate): List<LocalDate> =
    daysOfWeek(weekStartOf(sessionDate)).filter { it >= today && it != sessionDate }
