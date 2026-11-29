package com.eversorm.weeklyschedule.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.eversorm.weeklyschedule.RoutineApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Called by Android after a phone restart, an app update, or a change of time/time zone.
 * Alarms are lost (restart) or may be wrong (time change), so they are set again.
 * Separate from ReminderReceiver because it must accept broadcasts from the system.
 */
class SystemEventsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as RoutineApp
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                app.scheduler.rescheduleAll()
                app.refreshWidget()
            } finally {
                pending.finish()
            }
        }
    }
}
