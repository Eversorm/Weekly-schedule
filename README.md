# Weekly Schedule

A small personal Android app to plan and track a weekly routine (German, climbing, running, …).
Free, offline, no account, no ads. All data stays on the phone; backups are JSON files you export yourself.

All four phases are in: weekly goals and tracking, notifications, home screen widget, skip & move.

---

## How to use it

- **Main screen (week):** goals at the top (`done / target` for each activity), then a 7-day calendar.
  - Each day shows a mark per session: ● done, ○ planned, – skipped. Tap a day to see its sessions below.
  - Tap a session to mark it done (tap again to undo).
  - `+1` next to a goal = "I did this today": marks today's planned session done, or records an extra one.
  - `Add` adds a session of any activity to the selected day.
  - `⋮` on a session: **Skip or move…** proposes the remaining days of the week; pick one, or "Just skip"
    (stays on its day as skipped). No rules: every remaining day is offered. **Plan again** undoes a skip.
  - Arrows at the top move between weeks.
  - When all goals of the week are reached, a congratulations popup appears (once per week).
- **Activities** (list icon, top right): name, weekly target, reminder time, *typical days*.
  Every new week is pre-filled once from the typical days, the first time it is opened (or the widget/a reminder needs it).
  Archiving an activity hides it but keeps its history.
- **Settings** (gear icon): "still missing this week" notification (Friday and Saturday times), backup export/import.
- **Notifications:**
  - Session reminder: at the activity's reminder time, only on days when it is planned and not yet done.
  - "Still missing this week": Friday and Saturday at the chosen times, listing what is left. Not sent if everything is done.
- **Widget:** long-press the home screen → Widgets → Weekly Schedule. Shows goals and today's sessions;
  tap a session to mark it done / not done, tap "This week" to open the app.

---

## Build and install (no computer needed)

GitHub builds the app on its own servers every time new code is pushed to `main`
(see `.github/workflows/build.yml`). Each build becomes a **Release** with the APK attached.

### Install or update the app (on the phone)
1. Open https://github.com/Eversorm/weekly-schedule/releases in the phone's browser (logged in to GitHub),
   or in the GitHub app: repository → **Releases**.
2. Open the newest **Build N** → under *Assets* tap `weekly-schedule-N.apk` to download it.
3. Open the downloaded file. The first time, Android asks to allow installing apps from your browser:
   allow it, go back, tap **Install** (or **Update**). Play Protect may warn about an unknown app: choose
   **More details → Install anyway**.

Updates install over the old version and keep your data, because every build is signed with the same key.

### Check a build
Repository → **Actions** tab: a green ✓ means the build worked, a red ✗ that it failed (tap it to see why).
To build again by hand: Actions → **Build APK** → **Run workflow**.

### ⚠️ The signing key
The key is stored in the repository's secrets (Settings → Secrets and variables → Actions):
`SIGNING_KEYSTORE_BASE64`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`.
GitHub never shows secrets again after saving them, so **keep your own copy** of the key file
(`weekly-schedule-release.jks`) and its password somewhere safe (e.g. Google Drive / a password manager).
If the key is lost, the next version cannot update the installed app: you would have to export a backup,
uninstall, install, and import.

**Before any uninstall: export a backup in the app (Settings → Export).**

### Optional: Android Studio on a computer
Useful only for debugging crashes (the *Logcat* panel shows the exact error).
**File → New → Project from Version Control** → `https://github.com/Eversorm/weekly-schedule`.
Builds made there are signed with a different (debug) key, so they cannot update the GitHub version:
uninstall first (after exporting a backup).

### Run the unit tests
They run automatically in every GitHub build. In Android Studio: right-click `app/src/test/.../domain` → **Run**.

---

## Permissions

| Permission | Why | Asked? |
|---|---|---|
| `POST_NOTIFICATIONS` | Show reminders | Yes, once when the app opens (Android 13+) |
| `USE_EXACT_ALARM` | Reminders at the exact minute | No, granted automatically on Android 13+ |
| `SCHEDULE_EXACT_ALARM` | The same, Android 12 only | No; if denied, reminders may come a few minutes late |
| `RECEIVE_BOOT_COMPLETED` | Set the reminders again after a restart | No |

The app has no internet permission: nothing ever leaves the phone. Backup uses the system file picker (no storage permission).

---

## Project structure (for reference)

```
app/src/main/java/com/eversorm/weeklyschedule/
├── RoutineApp.kt        app start: creates the shared objects, connects widget and reminders to data changes
├── MainActivity.kt      the single window; shows the Compose UI
├── data/                storage (Room / SQLite)
│   ├── Entities.kt        tables: Activity, TemplateSlot (typical week), Session, InitializedWeek
│   ├── RoutineDatabase.kt database definition, date conversion, migrations
│   ├── RoutineDao.kt      all database queries
│   ├── DefaultData.kt     activities created on first launch
│   ├── AppSettings.kt     small settings (notification times)
│   └── RoutineRepository.kt  the API the rest of the app uses
├── domain/              pure logic, unit-tested (week dates, progress, reminder times, move options)
├── notify/              alarms (ReminderScheduler), notifications (Notifier), receivers
├── widget/              home screen widget (Jetpack Glance)
├── backup/              JSON export/import
└── ui/                  screens (Week, Activities, Settings), their ViewModels, confetti popup, theme
app/src/main/AndroidManifest.xml   app components and permissions
app/src/main/res/                  icon, app name, window theme
app/schemas/                       database structure history (needed for future migrations — keep it)
gradle/libs.versions.toml          all library versions in one place
.github/workflows/build.yml        GitHub build: tests, signed APK, Release
```
