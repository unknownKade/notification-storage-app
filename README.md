# Notification Storage

An Android app that records every notification posted on the device, so you can browse,
search and re-open them later. The product spec lives in the project's Google Drive
(`notification-history-app-android-spec.md`).

## Stack

Kotlin, Jetpack Compose, Room encrypted with SQLCipher, Preferences DataStore, Hilt.
minSdk 36 (Android 16), targetSdk 37. Built with AGP 9 (built-in Kotlin) and Gradle 9.8.

## Layout

- `capture/` – `NotificationCaptureService` (the `NotificationListenerService`), parsing,
  raw-extras JSON, dedupe, icon files, and `NotificationListenerHook` for features that need
  to see notifications as they arrive (such as the live PendingIntent cache).
- `data/db/` – Room entities (`notifications`, `app_rules`), DAOs, and the Keystore-wrapped
  SQLCipher passphrase.
- `data/settings/` – capture settings in DataStore.
- `ui/` – onboarding (notification access) and a placeholder home screen.

## Build

```
./gradlew assembleDebug testDebugUnitTest
```

CI runs the same on every push (`.github/workflows/android.yml`) and uploads the debug APK.

After installing a sideloaded build, Android may grey out notification access until you
open App info → ⋮ → "Allow restricted settings".
