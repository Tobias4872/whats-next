# Whats Next

A native Android app for a person living with dementia. One full-screen clock,
date and time of day, and one big tap target; tapping speaks a short paragraph
in the chosen language (German or English) with the next relevant appointment.
Appointments can repeat daily or weekly, and individual dates can be skipped. No
browser, no web server, no `INTERNET` permission. Appointments stay on the
device; Android backup is disabled. The patient screen works in both
orientations: landscape places the clock left and the picture right; portrait
places the clock above the picture. The picture follows the next relevant
appointment; without one it shows the default calendar picture. From 18:00
until midnight, when nothing is left today, the evening calendar is shown
instead.

## Languages

The first launch asks for **Deutsch** or **English**. The choice is stored and
drives the caregiver UI, the default spoken sentences, the placeholder words,
and the offline TTS voice. It can be changed later on the caregiver screen; the
app warns that sentences already written by the caregiver stay in the old
language.

Spoken announcements are caregiver-editable templates. The default German and
English sentences can be replaced with sentences that use placeholders such as
`$date`, `$time`, `$when`, `$appointmentTime`, `$title`, and `$hour`. This keeps
grammar and word order in the hands of the caregiver instead of forcing one
language's sentence structure onto another.

## Build

Requires JDK 17 and Android SDK 35 (platform 35, build-tools 35.0.0).
Full toolchain setup is in `AGENTS.md`.

```bash
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Install on the tablet

1. Install the **offline voice for your language** (German or English) in
   Android's text-to-speech settings.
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
   Each caregiver page starts with a breadcrumb (“← Hauptbildschirm /
   Einstellungen …”); “Hauptbildschirm” returns to the clock, an ancestor crumb
   returns to that page, and the current page is the bold last segment.
   Appointments have a short title, a spoken sentence, date, time and duration
   (15–120 min). They can be one-time, daily, or weekly on the weekday of the
   first occurrence. The pencil edits a whole appointment or series, the
   calendar icon manages skipped dates for recurring series (its badge shows how
   many), and the bin deletes.
   “Stimme” selects an offline voice for the chosen language and sets the
   speaking rate. “Gesprochener Text” edits the greeting, date, time,
   appointment, no-appointment, and unreadable-appointment sentences; each
   sentence has a plus icon to insert values such as `$when` or `$date` and a
   speaker icon to preview that sentence. “Sprache” changes the language.
   “Standardbild” picks the picture shown when no appointment has its own; each
   appointment can pick a different picture from a dropdown in its editor, and
   both the default and an appointment can also use a photo from the device
   through the add-image icon next to the picture dropdown. Imported photos are
   copied into the app's private storage and normalised to a square; they are
   never linked to the original.

## Development

```bash
./gradlew test
./gradlew testCoverage
```

The core coverage report is written to
`app/build/reports/jacoco/testCoverage/html/index.html`. Coverage is for local
JVM tests only. Activity tests also run on the JVM through Robolectric:
`MainActivityUiTest` covers the caregiver long-press entry into the admin screen,
`LanguagePickerUiTest` and `LanguageChangeUiTest` cover the first-run language
choice and changing it later (clock text, spoken paragraph, TTS language),
`SystemLanguageTest` covers the system fallback before a choice,
`AdminAppointmentsUiTest` covers adding and cancelling an appointment, and
`TtsControllerTest` covers the speech controller against a fake engine. The rest
of the caregiver screen is checked manually.

Emulator setup (KVM, AVD, keyboard input): `AGENTS.md` → Emulator (host only).
Architecture, tests, gotchas and known gaps: `AGENTS.md`.
Device-only checks: `MANUAL_TESTS.md`.
