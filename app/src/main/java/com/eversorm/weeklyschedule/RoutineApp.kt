package com.eversorm.weeklyschedule

import android.app.Application
import com.eversorm.weeklyschedule.backup.BackupManager
import com.eversorm.weeklyschedule.data.AppSettings
import com.eversorm.weeklyschedule.data.RoutineDatabase
import com.eversorm.weeklyschedule.data.RoutineRepository
import com.eversorm.weeklyschedule.notify.Notifier
import com.eversorm.weeklyschedule.notify.ReminderScheduler
import com.eversorm.weeklyschedule.widget.updateWeeklyWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Created by Android once, when the app process starts (declared in AndroidManifest.xml
 * as android:name=".RoutineApp") — also when only the widget or an alarm needs the app.
 * Holds the single instances that screens, widget and notifications share.
 *
 * "by lazy" = created the first time it is used, not before.
 */
class RoutineApp : Application() {
    /** For background work that is not tied to a screen. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { RoutineDatabase.create(this) }
    val settings by lazy { AppSettings(this) }

    val repository by lazy {
        RoutineRepository(database.dao()) { activitiesChanged ->
            refreshWidget()
            if (activitiesChanged) scheduler.rescheduleAll() // reminder times may have changed
        }
    }

    val backupManager by lazy {
        BackupManager(database.dao()) {
            refreshWidget()
            scheduler.rescheduleAll()
        }
    }

    val scheduler by lazy { ReminderScheduler(this, database.dao(), settings) }
    val notifier by lazy { Notifier(this, repository) }

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        // Make sure the alarms exist every time the app starts (cheap, and self-repairing).
        appScope.launch { scheduler.rescheduleAll() }
    }

    suspend fun refreshWidget() = updateWeeklyWidgets(this)
}
