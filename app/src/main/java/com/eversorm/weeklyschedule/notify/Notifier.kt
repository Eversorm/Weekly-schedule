package com.eversorm.weeklyschedule.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.eversorm.weeklyschedule.MainActivity
import com.eversorm.weeklyschedule.R
import com.eversorm.weeklyschedule.data.RoutineRepository
import com.eversorm.weeklyschedule.domain.missingSummary
import java.time.LocalDate

/** Builds and shows the notifications. */
class Notifier(private val context: Context, private val repository: RoutineRepository) {

    /** Notification "channels" appear in Android's settings, where each can be turned off separately. */
    fun createChannels() {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_REMINDERS, "Session reminders", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "On the day of a planned session, at the activity's reminder time" },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_WEEKLY, "Still missing this week", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Friday evening and Saturday morning, if some goals are not reached yet" },
        )
    }

    /** Reminder for one activity: only if it is planned (not done, not skipped) today. */
    suspend fun activityReminder(activityId: Long) {
        val today = LocalDate.now()
        repository.loadToday(today) // makes sure this week is pre-filled from the typical week
        val activity = repository.getActivity(activityId) ?: return
        if (activity.archived || activity.reminderMinutes == null) return
        if (!repository.hasPlannedSession(activityId, today)) return
        show(
            id = NOTIFICATION_ACTIVITY_BASE + activityId.toInt(),
            channel = CHANNEL_REMINDERS,
            title = activity.name,
            text = "Planned for today",
        )
    }

    /** "Still missing this week": not sent when everything is done. */
    suspend fun weeklyCheck() {
        val snapshot = repository.loadToday(LocalDate.now())
        val summary = missingSummary(snapshot.progress) ?: return
        show(
            id = NOTIFICATION_WEEKLY,
            channel = CHANNEL_WEEKLY,
            title = "Still missing this week",
            text = summary,
        )
    }

    private fun show(id: Int, channel: String, title: String, text: String) {
        // Android 13+: only if you allowed notifications for the app.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        // Tapping the notification opens the app.
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    private companion object {
        const val CHANNEL_REMINDERS = "reminders"
        const val CHANNEL_WEEKLY = "weekly_check"
        const val NOTIFICATION_WEEKLY = 1
        const val NOTIFICATION_ACTIVITY_BASE = 1000
    }
}
