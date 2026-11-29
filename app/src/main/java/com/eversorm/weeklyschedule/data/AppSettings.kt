package com.eversorm.weeklyschedule.data

import android.content.Context
import java.time.LocalDate

/**
 * Small app settings, stored in Android's "SharedPreferences" (a simple key-value file
 * inside the app's private storage). Not part of the database because they are
 * single values, not lists of things.
 */
class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** The "still missing this week" notifications on Friday evening and Saturday morning. */
    var weeklyCheckEnabled: Boolean
        get() = prefs.getBoolean(KEY_WEEKLY_CHECK, true)
        set(value) = prefs.edit().putBoolean(KEY_WEEKLY_CHECK, value).apply()

    /** Minutes after midnight. Default 19:00. */
    var fridayMinutes: Int
        get() = prefs.getInt(KEY_FRIDAY, 19 * 60)
        set(value) = prefs.edit().putInt(KEY_FRIDAY, value).apply()

    /** Minutes after midnight. Default 09:00. */
    var saturdayMinutes: Int
        get() = prefs.getInt(KEY_SATURDAY, 9 * 60)
        set(value) = prefs.edit().putInt(KEY_SATURDAY, value).apply()

    /** The Monday of the last week for which the "week complete" popup was shown. */
    var celebratedWeek: LocalDate?
        get() = prefs.getString(KEY_CELEBRATED, null)?.let(LocalDate::parse)
        set(value) = prefs.edit().putString(KEY_CELEBRATED, value?.toString()).apply()

    private companion object {
        const val KEY_WEEKLY_CHECK = "weekly_check_enabled"
        const val KEY_FRIDAY = "friday_minutes"
        const val KEY_SATURDAY = "saturday_minutes"
        const val KEY_CELEBRATED = "celebrated_week"
    }
}
