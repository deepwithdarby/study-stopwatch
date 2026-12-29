# Study Stopwatch

A lightweight native Android app that provides a **floating study stopwatch** overlay on top of other apps (PDFs, lectures, notes, browsers, etc.).

## Features
- **Floating overlay pill** (`SYSTEM_ALERT_WINDOW`) — drag it anywhere on screen
- **Start / Pause / Close** right from the floating pill or persistent notification
- **Synced main screen** with full `HH:MM:SS` timer, Start/Pause, and Reset
- **Daily study total** saved automatically per calendar day
- **Android 8–14+ compatible** (Foreground Service `specialUse`, adaptive vector icons, Material 3 dark theme)

## Building the APK with GitHub Actions
Every push to `main` (or manual trigger in the **Actions** tab) automatically builds the debug APK and uploads it as an artifact named **`StudyStopwatch-debug-apk`**.

1. Open the **Actions** tab in this GitHub repository.
2. Click the latest **Build Android APK** workflow run.
3. Download **`StudyStopwatch-debug-apk`** under **Artifacts**.
4. Unzip and install `app-debug.apk` on your Android device.
5. Open the app, grant **"Display over other apps"**, and tap **Show Floating Timer**.
