package com.eversorm.weeklyschedule.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import com.eversorm.weeklyschedule.MainActivity
import com.eversorm.weeklyschedule.RoutineApp
import com.eversorm.weeklyschedule.data.SessionStatus
import com.eversorm.weeklyschedule.data.TodaySnapshot
import com.eversorm.weeklyschedule.ui.theme.AppDarkColors
import com.eversorm.weeklyschedule.ui.theme.AppLightColors
import java.time.LocalDate

/*
 * Home screen widget, built with Jetpack Glance (Compose-like code that Android turns
 * into a home screen widget). Shows "done / target" for each goal and today's sessions.
 * Tap a session: done / not done. Tap the title: opens the app.
 */

/** Same accent color as the app, light and dark. */
private val WidgetColors = ColorProviders(light = AppLightColors, dark = AppDarkColors)

class WeeklyWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = (context.applicationContext as RoutineApp).repository
        val today = LocalDate.now()
        provideContent {
            // Live data: the widget redraws by itself when something changes.
            val flow = remember { repository.observeToday(today) }
            val snapshot by flow.collectAsState(initial = null)
            GlanceTheme(colors = WidgetColors) {
                WidgetContent(snapshot)
            }
        }
    }
}

@Composable
private fun WidgetContent(snapshot: TodaySnapshot?) {
    val titleStyle = TextStyle(color = GlanceTheme.colors.primary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    val textStyle = TextStyle(color = GlanceTheme.colors.onSurface, fontSize = 16.sp)
    val mutedStyle = TextStyle(color = GlanceTheme.colors.onSurfaceVariant, fontSize = 14.sp)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(GlanceTheme.colors.surface)
            .cornerRadius(16.dp)
            .padding(12.dp),
    ) {
        Text(
            "This week",
            style = titleStyle,
            modifier = GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>()),
        )
        if (snapshot == null) return@Column

        LazyColumn(modifier = GlanceModifier.fillMaxWidth()) {
            items(snapshot.progress.size) { index ->
                val p = snapshot.progress[index]
                Row(modifier = GlanceModifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(p.activity.name, style = textStyle, modifier = GlanceModifier.defaultWeight())
                    Text(
                        if (p.target > 0) "${p.done} / ${p.target}" else "${p.done}",
                        style = if (p.reached) titleStyle else textStyle,
                    )
                }
            }
            item {
                Column {
                    Spacer(GlanceModifier.height(8.dp))
                    Text("Today", style = titleStyle)
                    if (snapshot.todaySessions.isEmpty()) {
                        Text("Nothing planned", style = mutedStyle)
                    }
                }
            }
            items(snapshot.todaySessions.size) { index ->
                val (session, name) = snapshot.todaySessions[index]
                val done = session.status == SessionStatus.DONE
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp)
                        .clickable(actionRunCallback<ToggleSessionAction>(actionParametersOf(SessionIdKey to session.id))),
                ) {
                    Text(if (done) "✓" else "○", style = titleStyle)
                    Spacer(GlanceModifier.width(8.dp))
                    Text(
                        name + if (session.status == SessionStatus.SKIPPED) " (skipped)" else "",
                        style = if (done) mutedStyle else textStyle,
                    )
                }
            }
        }
    }
}

private val SessionIdKey = ActionParameters.Key<Long>("sessionId")

/** Runs when a session in the widget is tapped. */
class ToggleSessionAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val id = parameters[SessionIdKey] ?: return
        (context.applicationContext as RoutineApp).repository.toggleDone(id)
    }
}

/** Connects the widget to Android (declared in AndroidManifest.xml). */
class WeeklyWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeeklyWidget()
}

/** Redraws all placed widgets (after a change, or at midnight for the new day). */
suspend fun updateWeeklyWidgets(context: Context) = WeeklyWidget().updateAll(context)
