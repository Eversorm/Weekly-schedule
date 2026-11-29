package com.eversorm.weeklyschedule.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.eversorm.weeklyschedule.RoutineApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android calls this when one of our alarms goes off (see ReminderScheduler), and also
 * after the phone restarts or the clock/time zone changes (alarms are lost or wrong then).
 * Declared in AndroidManifest.xml.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as RoutineApp
        // goAsync() lets us do database work in the background after onReceive returns.
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                when (intent.action) {
                    ACTION_ACTIVITY -> app.notifier.activityReminder(intent.getLongExtra(EXTRA_ACTIVITY_ID, -1))
                    ACTION_WEEKLY_CHECK -> app.notifier.weeklyCheck()
                    else -> Unit // new day, restart, time change: just refresh below
                }
                app.refreshWidget()
                app.scheduler.rescheduleAll()
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION_ACTIVITY = "com.eversorm.weeklyschedule.ACTIVITY_REMINDER"
        private const val ACTION_WEEKLY_CHECK = "com.eversorm.weeklyschedule.WEEKLY_CHECK"
        private const val ACTION_NEW_DAY = "com.eversorm.weeklyschedule.NEW_DAY"
        private const val EXTRA_ACTIVITY_ID = "activityId"

        fun activityIntent(context: Context, activityId: Long) =
            Intent(context, ReminderReceiver::class.java)
                .setAction(ACTION_ACTIVITY)
                .putExtra(EXTRA_ACTIVITY_ID, activityId)

        fun weeklyCheckIntent(context: Context) =
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_WEEKLY_CHECK)

        fun newDayIntent(context: Context) =
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_NEW_DAY)
    }
}
