package com.eversorm.weeklyschedule.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.eversorm.weeklyschedule.data.Activity
import com.eversorm.weeklyschedule.data.AppSettings
import com.eversorm.weeklyschedule.data.RoutineRepository
import com.eversorm.weeklyschedule.data.Session
import com.eversorm.weeklyschedule.data.SessionStatus
import com.eversorm.weeklyschedule.domain.ActivityProgress
import com.eversorm.weeklyschedule.domain.allGoalsReached
import com.eversorm.weeklyschedule.domain.daysOfWeek
import com.eversorm.weeklyschedule.domain.rescheduleOptions
import com.eversorm.weeklyschedule.domain.weekStartOf
import com.eversorm.weeklyschedule.domain.weeklyProgress
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Everything the week screen needs to draw itself. */
data class WeekUiState(
    val weekStart: LocalDate,
    val today: LocalDate,
    /** The day whose sessions are shown below the calendar. */
    val selectedDate: LocalDate,
    val progress: List<ActivityProgress>,
    val days: List<DayItem>,
    /** Activities you can add to a day (not archived). */
    val activeActivities: List<Activity>,
) {
    val isCurrentWeek: Boolean get() = weekStart == weekStartOf(today)
    val selectedDay: DayItem get() = days.first { it.date == selectedDate }
}

data class DayItem(val date: LocalDate, val sessions: List<SessionItem>)

data class SessionItem(val session: Session, val activityName: String) {
    val status: SessionStatus get() = session.status
    val isDone: Boolean get() = status == SessionStatus.DONE
}

/**
 * The "brain" of the week screen: holds which week and day are shown, combines the data
 * from the repository into a WeekUiState, and handles taps. The screen only draws the state.
 * A ViewModel survives screen rotation and switching to the other screens.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class WeekViewModel(
    private val repo: RoutineRepository,
    private val settings: AppSettings,
) : ViewModel() {

    private val today = MutableStateFlow(LocalDate.now())
    private val weekStart = MutableStateFlow(weekStartOf(LocalDate.now()))
    private val selectedDate = MutableStateFlow(LocalDate.now())

    /** True while the "week complete" popup should be shown. */
    private val _celebrate = MutableStateFlow(false)
    val celebrate: StateFlow<Boolean> = _celebrate.asStateFlow()

    /** Each time the shown week changes: pre-fill it if needed, then watch its sessions. */
    private val weekSessions = weekStart.flatMapLatest { start ->
        flow {
            repo.prepareWeek(start, today.value)
            emitAll(repo.observeWeekSessions(start).map { sessions -> start to sessions })
        }
    }

    /** null while the first data is loading. */
    val state: StateFlow<WeekUiState?> =
        combine(today, selectedDate, weekSessions, repo.activities) { today, selected, (start, sessions), activities ->
            val names = activities.associate { it.id to it.name }
            val days = daysOfWeek(start)
            WeekUiState(
                weekStart = start,
                today = today,
                // If the selected day is not in this week (e.g. just switched weeks), fall back to Monday.
                selectedDate = if (selected in days) selected else start,
                progress = weeklyProgress(activities, sessions),
                days = days.map { date ->
                    DayItem(
                        date = date,
                        sessions = sessions
                            .filter { it.date == date }
                            .map { SessionItem(it, names[it.activityId] ?: "?") },
                    )
                },
                activeActivities = activities.filter { !it.archived },
            ).also(::checkCelebration)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Shows the popup the first time all goals of the current week are reached (once per week). */
    private fun checkCelebration(state: WeekUiState) {
        if (state.isCurrentWeek && allGoalsReached(state.progress) && settings.celebratedWeek != state.weekStart) {
            settings.celebratedWeek = state.weekStart
            _celebrate.value = true
        }
    }

    fun dismissCelebration() { _celebrate.value = false }

    fun previousWeek() = showWeek(weekStart.value.minusWeeks(1))
    fun nextWeek() = showWeek(weekStart.value.plusWeeks(1))
    fun goToCurrentWeek() = showWeek(weekStartOf(today.value))

    private fun showWeek(start: LocalDate) {
        weekStart.value = start
        // Current week: select today. Other weeks: select Monday.
        selectedDate.value = if (start == weekStartOf(today.value)) today.value else start
    }

    fun selectDay(date: LocalDate) { selectedDate.value = date }

    /** Called when the app comes back to the foreground: the date may have changed (e.g. overnight). */
    fun onResume() {
        val now = LocalDate.now()
        if (now == today.value) return
        val wasOnCurrentWeek = weekStart.value == weekStartOf(today.value)
        today.value = now
        if (wasOnCurrentWeek) showWeek(weekStartOf(now))
    }

    /** Days proposed when skipping this session. */
    fun moveOptions(item: SessionItem): List<LocalDate> = rescheduleOptions(item.session.date, today.value)

    fun setDone(item: SessionItem, done: Boolean) = viewModelScope.launch { repo.setDone(item.session, done) }
    fun markDoneToday(activityId: Long) = viewModelScope.launch { repo.markDoneToday(activityId, today.value) }
    fun addSession(activityId: Long, date: LocalDate) = viewModelScope.launch { repo.addPlannedSession(activityId, date) }
    fun skip(item: SessionItem) = viewModelScope.launch { repo.skip(item.session) }
    fun moveTo(item: SessionItem, date: LocalDate) = viewModelScope.launch { repo.moveTo(item.session, date) }
    fun planAgain(item: SessionItem) = viewModelScope.launch { repo.planAgain(item.session) }
    fun delete(item: SessionItem) = viewModelScope.launch { repo.deleteSession(item.session) }
}
