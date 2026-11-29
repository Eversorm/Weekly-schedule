package com.eversorm.weeklyschedule.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.eversorm.weeklyschedule.data.Activity
import com.eversorm.weeklyschedule.data.SessionStatus
import com.eversorm.weeklyschedule.domain.ActivityProgress
import java.time.LocalDate

/**
 * Main screen: weekly goals at the top, then a 7-day calendar.
 * Tap a day in the calendar to see and edit its sessions below it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeekScreen(onOpenActivities: () -> Unit, onOpenSettings: () -> Unit) {
    val app = routineApp()
    val vm: WeekViewModel = viewModel { WeekViewModel(app.repository, app.settings) }
    val state by vm.state.collectAsStateWithLifecycle()
    val celebrate by vm.celebrate.collectAsStateWithLifecycle()

    // Each time the app comes back to the foreground, check whether the date changed.
    LifecycleResumeEffect(Unit) {
        vm.onResume()
        onPauseOrDispose { }
    }

    // Which dialog is open (null = none).
    var addingTo by remember { mutableStateOf<LocalDate?>(null) }
    var skipping by remember { mutableStateOf<SessionItem?>(null) }
    var removing by remember { mutableStateOf<SessionItem?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Weekly Schedule") },
                actions = {
                    IconButton(onClick = onOpenActivities) {
                        Icon(Icons.AutoMirrored.Filled.List, contentDescription = "Activities")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
    ) { innerPadding ->
        val s = state ?: return@Scaffold // still loading: show nothing for a split second

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        ) {
            item {
                WeekHeader(
                    state = s,
                    onPrevious = vm::previousWeek,
                    onNext = vm::nextWeek,
                    onCurrent = vm::goToCurrentWeek,
                )
            }

            item { SectionTitle("Goals") }
            if (s.progress.isEmpty()) {
                item { MutedText("No weekly goals. Set them in Activities.") }
            }
            items(s.progress, key = { "goal-${it.activity.id}" }) { p ->
                GoalRow(
                    progress = p,
                    // "+1" means "done today", so it only makes sense in the current week.
                    showPlusOne = s.isCurrentWeek && !p.activity.archived,
                    onPlusOne = { vm.markDoneToday(p.activity.id) },
                )
            }

            item {
                Spacer(Modifier.height(16.dp))
                WeekCalendar(state = s, onSelect = vm::selectDay)
            }

            item {
                SelectedDayHeader(
                    date = s.selectedDate,
                    isToday = s.selectedDate == s.today,
                    onAdd = { addingTo = s.selectedDate },
                )
            }
            if (s.selectedDay.sessions.isEmpty()) {
                item { MutedText("Nothing planned") }
            }
            items(s.selectedDay.sessions, key = { "session-${it.session.id}" }) { item ->
                SessionRow(
                    item = item,
                    canMove = vm.moveOptions(item).isNotEmpty(),
                    onToggle = { vm.setDone(item, it) },
                    onSkip = { skipping = item },
                    onPlanAgain = { vm.planAgain(item) },
                    onRemove = { removing = item },
                )
                HorizontalDivider()
            }
        }

        addingTo?.let { date ->
            AddSessionDialog(
                date = date,
                activities = s.activeActivities,
                onPick = { activity ->
                    vm.addSession(activity.id, date)
                    addingTo = null
                },
                onDismiss = { addingTo = null },
            )
        }

        skipping?.let { item ->
            SkipDialog(
                item = item,
                options = vm.moveOptions(item),
                onMove = { date -> vm.moveTo(item, date); skipping = null },
                onSkip = { vm.skip(item); skipping = null },
                onDismiss = { skipping = null },
            )
        }

        removing?.let { item ->
            AlertDialog(
                onDismissRequest = { removing = null },
                title = { Text("Remove session?") },
                text = { Text("${item.activityName} on ${formatDay(item.session.date)}") },
                confirmButton = {
                    TextButton(onClick = { vm.delete(item); removing = null }) { Text("Remove") }
                },
                dismissButton = {
                    TextButton(onClick = { removing = null }) { Text("Cancel") }
                },
            )
        }

        if (celebrate) {
            CelebrationDialog(onDismiss = vm::dismissCelebration)
        }
    }
}

@Composable
private fun WeekHeader(
    state: WeekUiState,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onCurrent: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onPrevious) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous week")
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(formatWeekRange(state.weekStart), style = MaterialTheme.typography.titleLarge)
            if (state.isCurrentWeek) {
                MutedText("This week")
            } else {
                TextButton(onClick = onCurrent) { Text("Back to this week") }
            }
        }
        IconButton(onClick = onNext) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next week")
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
    )
}

@Composable
private fun MutedText(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun GoalRow(progress: ActivityProgress, showPlusOne: Boolean, onPlusOne: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(progress.activity.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            text = if (progress.target > 0) "${progress.done} / ${progress.target}" else "${progress.done} done",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (progress.reached) FontWeight.Bold else FontWeight.Normal,
            color = if (progress.reached) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (showPlusOne) {
            Spacer(Modifier.width(12.dp))
            FilledTonalButton(onClick = onPlusOne) { Text("+1") }
        }
    }
}

/**
 * The 7 days side by side. Each day shows its name, date number and one mark per session:
 * filled circle = done, ring = planned, small dash = skipped.
 */
@Composable
private fun WeekCalendar(state: WeekUiState, onSelect: (LocalDate) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        state.days.forEach { day ->
            val selected = day.date == state.selectedDate
            val isToday = day.date == state.today
            val colors = MaterialTheme.colorScheme
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) colors.primaryContainer else colors.surface)
                    .border(
                        BorderStroke(1.dp, if (isToday) colors.primary else colors.outlineVariant),
                        RoundedCornerShape(12.dp),
                    )
                    .clickable { onSelect(day.date) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    day.date.dayOfWeek.shortName(),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
                Text(
                    "${day.date.dayOfMonth}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                    color = if (isToday) colors.primary else if (selected) colors.onPrimaryContainer else colors.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                SessionMarks(day.sessions)
            }
        }
    }
}

/** Up to 3 marks per day, then "+n" (keeps cells readable on narrow phones). */
@Composable
private fun SessionMarks(sessions: List<SessionItem>) {
    val colors = MaterialTheme.colorScheme
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier.height(40.dp),
    ) {
        sessions.take(3).forEach { item ->
            val mark = Modifier.size(9.dp).clip(CircleShape)
            when (item.status) {
                SessionStatus.DONE -> Box(mark.background(colors.primary))
                SessionStatus.PLANNED -> Box(mark.border(1.5.dp, colors.primary, CircleShape))
                SessionStatus.SKIPPED -> Box(Modifier.width(9.dp).height(2.dp).background(colors.outline))
            }
        }
        if (sessions.size > 3) {
            Text("+${sessions.size - 3}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun SelectedDayHeader(date: LocalDate, isToday: Boolean, onAdd: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = formatLongDay(date) + if (isToday) "  ·  Today" else "",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAdd) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Spacer(Modifier.width(4.dp))
            Text("Add")
        }
    }
}

/** One session: tap the row to mark it done / not done; ⋮ for skip, plan again, remove. */
@Composable
private fun SessionRow(
    item: SessionItem,
    canMove: Boolean,
    onToggle: (Boolean) -> Unit,
    onSkip: () -> Unit,
    onPlanAgain: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = item.isDone, role = Role.Checkbox, onValueChange = onToggle)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = item.isDone, onCheckedChange = null) // the whole row handles the tap
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(item.activityName, style = MaterialTheme.typography.bodyLarge)
            val note = when {
                item.status == SessionStatus.SKIPPED -> "Skipped"
                item.session.originalDate != null -> "Moved from ${formatDay(item.session.originalDate)}"
                else -> null
            }
            note?.let { MutedText(it) }
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Options for ${item.activityName}")
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                if (item.status == SessionStatus.PLANNED) {
                    DropdownMenuItem(
                        text = { Text(if (canMove) "Skip or move…" else "Skip") },
                        onClick = { menuOpen = false; onSkip() },
                    )
                }
                if (item.status == SessionStatus.SKIPPED) {
                    DropdownMenuItem(text = { Text("Plan again") }, onClick = { menuOpen = false; onPlanAgain() })
                }
                DropdownMenuItem(text = { Text("Remove") }, onClick = { menuOpen = false; onRemove() })
            }
        }
    }
}

/** Proposes the remaining days of the week; you pick one, or just skip. */
@Composable
private fun SkipDialog(
    item: SessionItem,
    options: List<LocalDate>,
    onMove: (LocalDate) -> Unit,
    onSkip: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Skip ${item.activityName}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (options.isEmpty()) {
                    Text("No days left this week to move it to.")
                } else {
                    Text("Move it to:")
                    options.forEach { date ->
                        OutlinedButton(onClick = { onMove(date) }, modifier = Modifier.fillMaxWidth()) {
                            Text(formatLongDay(date), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onSkip) { Text("Just skip") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddSessionDialog(
    date: LocalDate,
    activities: List<Activity>,
    onPick: (Activity) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${formatDay(date)}") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (activities.isEmpty()) {
                    Text("No activities yet. Create one in Activities.")
                }
                activities.forEach { activity ->
                    TextButton(onClick = { onPick(activity) }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            activity.name,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
