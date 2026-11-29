package com.eversorm.weeklyschedule.data

import com.eversorm.weeklyschedule.domain.ActivityProgress
import com.eversorm.weeklyschedule.domain.weekStartOf
import com.eversorm.weeklyschedule.domain.weeklyProgress
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import java.time.DayOfWeek
import java.time.LocalDate

/** What the widget and the notifications need about one day. */
data class TodaySnapshot(
    val today: LocalDate,
    val progress: List<ActivityProgress>,
    /** Today's sessions with the activity name. */
    val todaySessions: List<Pair<Session, String>>,
)

/**
 * The single entry point to the data for the rest of the app (screens, widget,
 * notifications). Keeps "what the app does" separate from "how it is stored".
 *
 * [onChange] is called after every change, so the widget and reminders can follow.
 * Its argument is true when activities changed (reminder times may be different).
 */
class RoutineRepository(
    private val dao: RoutineDao,
    private val onChange: suspend (activitiesChanged: Boolean) -> Unit,
) {

    /** All activities, including archived ones (needed to show names of old sessions). */
    val activities: Flow<List<Activity>> = dao.observeActivities()

    val template: Flow<List<TemplateSlot>> = dao.observeTemplate()

    fun observeWeekSessions(weekStart: LocalDate): Flow<List<Session>> =
        dao.observeSessions(weekStart, weekStart.plusDays(6))

    /**
     * Makes sure a week is pre-filled from the typical week before it is shown.
     * Past weeks (before the current one) are never pre-filled: they show what really happened.
     */
    suspend fun prepareWeek(weekStart: LocalDate, today: LocalDate) {
        if (weekStart >= weekStartOf(today)) {
            dao.initializeWeekIfNeeded(weekStart)
        } else {
            dao.seedDefaultsIfFirstRun()
        }
    }

    /** Live progress and today's sessions, for the widget. */
    fun observeToday(today: LocalDate): Flow<TodaySnapshot> = flow {
        val start = weekStartOf(today)
        prepareWeek(start, today)
        emitAll(combine(activities, observeWeekSessions(start)) { activities, sessions ->
            snapshot(today, activities, sessions)
        })
    }

    /** The same, read once (for notifications). */
    suspend fun loadToday(today: LocalDate): TodaySnapshot {
        val start = weekStartOf(today)
        prepareWeek(start, today)
        return snapshot(today, dao.getAllActivities(), dao.getSessions(start, start.plusDays(6)))
    }

    private fun snapshot(today: LocalDate, activities: List<Activity>, weekSessions: List<Session>): TodaySnapshot {
        val names = activities.associate { it.id to it.name }
        return TodaySnapshot(
            today = today,
            progress = weeklyProgress(activities, weekSessions),
            todaySessions = weekSessions.filter { it.date == today }.map { it to (names[it.activityId] ?: "?") },
        )
    }

    suspend fun getActivity(id: Long): Activity? = dao.getActivity(id)

    suspend fun hasPlannedSession(activityId: Long, date: LocalDate): Boolean =
        dao.findPlanned(activityId, date) != null

    // ---- Changes to sessions ----

    suspend fun setDone(session: Session, done: Boolean) {
        val status = if (done) SessionStatus.DONE else SessionStatus.PLANNED
        dao.updateSession(session.copy(status = status))
        onChange(false)
    }

    /** Used by the widget: done <-> not done. */
    suspend fun toggleDone(sessionId: Long) {
        val session = dao.getSession(sessionId) ?: return
        setDone(session, session.status != SessionStatus.DONE)
    }

    /**
     * The "+1" button: if this activity is planned today, mark that session done;
     * otherwise record an extra session done today.
     */
    suspend fun markDoneToday(activityId: Long, today: LocalDate) {
        val planned = dao.findPlanned(activityId, today)
        if (planned != null) {
            dao.updateSession(planned.copy(status = SessionStatus.DONE))
        } else {
            dao.insertSession(Session(activityId = activityId, date = today, status = SessionStatus.DONE))
        }
        onChange(false)
    }

    suspend fun addPlannedSession(activityId: Long, date: LocalDate) {
        dao.insertSession(Session(activityId = activityId, date = date, status = SessionStatus.PLANNED))
        onChange(false)
    }

    /** Skip without moving: stays on its day, marked "skipped", and counts as not done. */
    suspend fun skip(session: Session) {
        dao.updateSession(session.copy(status = SessionStatus.SKIPPED))
        onChange(false)
    }

    /** Move to another day you picked. Remembers the original day (shown as "moved from"). */
    suspend fun moveTo(session: Session, newDate: LocalDate) {
        dao.updateSession(
            session.copy(
                date = newDate,
                status = SessionStatus.PLANNED,
                originalDate = session.originalDate ?: session.date,
            ),
        )
        onChange(false)
    }

    /** Undo a skip: planned again on the same day. */
    suspend fun planAgain(session: Session) {
        dao.updateSession(session.copy(status = SessionStatus.PLANNED))
        onChange(false)
    }

    suspend fun deleteSession(session: Session) {
        dao.deleteSession(session)
        onChange(false)
    }

    // ---- Changes to activities ----

    suspend fun saveActivity(activity: Activity, typicalDays: Set<DayOfWeek>) {
        dao.saveActivityWithDays(activity, typicalDays)
        onChange(true)
    }

    suspend fun setArchived(activity: Activity, archived: Boolean) {
        dao.updateActivity(activity.copy(archived = archived))
        onChange(true)
    }
}
