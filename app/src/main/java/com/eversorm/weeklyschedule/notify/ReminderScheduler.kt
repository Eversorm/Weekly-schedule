package com.eversorm.weeklyschedule.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.eversorm.weeklyschedule.data.AppSettings
import com.eversorm.weeklyschedule.data.RoutineDao
import com.eversorm.weeklyschedule.domain.nextDailyTime
import com.eversorm.weeklyschedule.domain.nextWeeklyTime
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Sets the alarms (AlarmManager) that wake the app up at the right time.
 * When an alarm goes off, Android calls ReminderReceiver, which decides whether to show a
 * notification and then calls rescheduleAll() again to set the next alarm.
 *
 * Alarms:
 *  - one per activity that has a reminder time, every day at that time
 *    (the receiver only notifies if that activity is planned and not done today);
 *  - Friday and Saturday "still missing this week";
 *  - just after midnight, to refresh the widget for the new day.
 *
 * rescheduleAll() is safe to call any time: it replaces the existing alarms.
 */
class ReminderScheduler(
    private val context: Context,
    private val dao: RoutineDao,
    private val settings: AppSettings,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)

    suspend fun rescheduleAll() {
        val now = LocalDateTime.now()

        for (activity in dao.getAllActivities()) {
            val intent = ReminderReceiver.activityIntent(context, activity.id)
            val pending = pendingIntent(activity.id.toInt(), intent)
            alarmManager.cancel(pending)
            val minutes = activity.reminderMinutes
            if (!activity.archived && minutes != null) {
                set(nextDailyTime(now, minutes), pending)
            }
        }

        val friday = pendingIntent(REQUEST_FRIDAY, ReminderReceiver.weeklyCheckIntent(context))
        val saturday = pendingIntent(REQUEST_SATURDAY, ReminderReceiver.weeklyCheckIntent(context))
        alarmManager.cancel(friday)
        alarmManager.cancel(saturday)
        if (settings.weeklyCheckEnabled) {
            set(nextWeeklyTime(now, DayOfWeek.FRIDAY, settings.fridayMinutes), friday)
            set(nextWeeklyTime(now, DayOfWeek.SATURDAY, settings.saturdayMinutes), saturday)
        }

        val midnight = pendingIntent(REQUEST_MIDNIGHT, ReminderReceiver.newDayIntent(context))
        set(now.toLocalDate().plusDays(1).atTime(0, 1), midnight)
    }

    private fun pendingIntent(requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Exact alarm when allowed (always on Android 13+ for this app), otherwise within a few minutes. */
    private fun set(time: LocalDateTime, pending: PendingIntent) {
        val millis = time.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val exactAllowed = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        if (exactAllowed) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, millis, pending)
        }
    }

    private companion object {
        // Activity alarms use the activity id (1, 2, 3, ...) as request code; these are negative so they never clash.
        const val REQUEST_FRIDAY = -1
        const val REQUEST_SATURDAY = -2
        const val REQUEST_MIDNIGHT = -3
    }
}
