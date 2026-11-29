package com.eversorm.weeklyschedule.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.core.content.ContextCompat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.eversorm.weeklyschedule.RoutineApp

/** The three screens of the app. */
enum class Screen { Week, Activities, Settings }

/**
 * Decides which screen is shown. With only three screens a simple variable is enough;
 * no navigation library needed. The phone's Back button returns to the week screen.
 */
@Composable
fun AppRoot() {
    RequestNotificationPermission()
    var screen by rememberSaveable { mutableStateOf(Screen.Week) }
    BackHandler(enabled = screen != Screen.Week) { screen = Screen.Week }

    when (screen) {
        Screen.Week -> WeekScreen(
            onOpenActivities = { screen = Screen.Activities },
            onOpenSettings = { screen = Screen.Settings },
        )
        Screen.Activities -> ActivitiesScreen(onBack = { screen = Screen.Week })
        Screen.Settings -> SettingsScreen(onBack = { screen = Screen.Week })
    }
}

/** Shortcut to reach the shared objects in RoutineApp from any screen. */
@Composable
fun routineApp(): RoutineApp = LocalContext.current.applicationContext as RoutineApp

/**
 * Android 13+: notifications need your permission. Asks when the app opens, until you answer
 * (Android itself stops asking after you decline twice; then use Settings in the app).
 */
@Composable
private fun RequestNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
