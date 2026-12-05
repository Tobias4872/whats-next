# Whats Next

A native Android app for a person living with dementia. One full-screen clock,
date and time of day, and one big tap target; tapping speaks a short German
paragraph with the next relevant appointment. Appointments can repeat daily or
weekly, and individual dates can be skipped. No browser, no web server, no
`INTERNET` permission. Appointments stay on the device; Android backup is
disabled. The patient screen works in both orientations: landscape places the
clock left and the button right; portrait places the clock above the button.

## Build

Requires JDK 17 and Android SDK 35 (platform 35, build-tools 35.0.0).
Full toolchain setup is in `AGENTS.md`.

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Install on the tablet

1. Install the **German offline voice** in Android's text-to-speech settings.
2. Make Whats Next the **home app**: Home → Whats Next → Always.
3. Optional kiosk, after a factory reset with no accounts:

   ```bash
   adb shell dpm set-device-owner com.dementia.whatsnext/.AdminReceiver
   ```

   The caregiver screen can turn kiosk off; it stays off until “Kiosk wieder
   aktivieren”. If Whats Next is also the manually selected default home, Home
   will still open it after kiosk is off; change the default home in system
   settings.

4. Caregiver screen: long-press the **top-left corner for 3 seconds**. It opens
   on “Einstellungen”; appointments are managed on the separate “Termine” page.
   Appointments have a title, date, time and duration (15–120 min). They can be
   one-time, daily, or weekly on the weekday of the first occurrence. The pencil
   edits a whole appointment or series, the calendar icon manages skipped dates
   for recurring series (its badge shows how many), and the bin deletes.
   “Sprache anpassen” selects an
   offline German voice and sets the speaking rate. “Bild für die Taste” replaces
   the right-hand circle with one of the bundled pictures or restores the default
   “Tippen um zu hören” circle.

## Development

```bash
./gradlew test
./gradlew testCoverage
```

The core coverage report is written to
`app/build/reports/jacoco/testCoverage/html/index.html`. Coverage is for local
JVM tests only; the Android UI and services are checked manually.

Emulator setup (KVM, AVD, keyboard input): `AGENTS.md` → Emulator (host only).
Architecture, tests, gotchas and known gaps: `AGENTS.md`.
Device-only checks: `MANUAL_TESTS.md`.
