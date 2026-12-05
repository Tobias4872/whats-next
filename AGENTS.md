# AGENTS.md

Native Android app (`com.dementia.whatsnext`) for a German-speaking person with
dementia: a full-screen clock/date/time-of-day, tap-to-speak German
announcements, local appointments, optional device-owner kiosk. No browser,
WebView, web server, analytics, or `INTERNET` permission.

## Toolchain and environment

- JDK **17** is required. Gradle 8.9 fails on JDK 25; `./gradlew -version` must
  report 17. Pinned: Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21.
- `compileSdk`/`targetSdk` 35, `minSdk` 26. Needs platform 35 and build-tools
  35.0.0; set `ANDROID_HOME`. `local.properties` is gitignored.
- Do not add AndroidX/Compose by default. The app uses framework
  `Activity`/views; the UI is programmatic (no `res/layout/`).
- This Docker container has **no `/dev/kvm`** and no display: build and run JVM
  tests only; do not start the emulator here. The userspace toolchain used here
  is `/home/node/.android-toolchain` (`jdk/`, `sdk/`).
- The "SDK XML versions up to 3 but version 4 was encountered" warning is
  benign; ignore it.
- No CI, lint, formatter, or typecheck config. `./gradlew test` is the
  verification. No other instruction files (`CLAUDE.md`, Cursor, Copilot,
  `opencode.json`) exist.
- JVM tests use JUnit 4 plus the real `org.json:json` test dependency; Android's
  `org.json` is a stub in local unit tests.

## First-time host setup (Ubuntu)

```bash
sudo apt install -y openjdk-17-jdk unzip curl
# Install Android command-line tools into $HOME/Android/Sdk/cmdline-tools/latest,
# then:
export ANDROID_HOME="$HOME/Android/Sdk"
export PATH="$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools:$PATH"
sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-35" "build-tools;35.0.0"
```

## Emulator (host only)

The Docker container cannot run it (no `/dev/kvm`, no display); this section is
for the Ubuntu host. The emulator bundles its own QEMU, so the system `qemu-kvm`
package is **not** needed — and on current Ubuntu that package is virtual-only
and refuses to install. Only `/dev/kvm` matters.

```bash
sudo apt install -y cpu-checker
kvm-ok                                    # must say acceleration can be used
ls -l /dev/kvm                            # crw-rw---- 1 root kvm
sudo usermod -aG kvm "$USER"              # log out and back in

sdkmanager "emulator" "system-images;android-35;google_apis;x86_64"
avdmanager create avd -n whatsnext -k "system-images;android-35;google_apis;x86_64" -d pixel_tablet
emulator -avd whatsnext
"$ANDROID_HOME/emulator/emulator" -accel-check   # must report KVM usable
```

Use `google_apis`, not `google_apis_playstore`: the Play Store image blocks
`adb root` and writable system for no benefit here. On an ARM host, use
`arm64-v8a` instead of `x86_64`.

Flags worth knowing: `-gpu swiftshader_indirect` when the host GPU misbehaves,
`-no-snapshot-load` for a clean boot that keeps data, `-wipe-data` for a factory
reset, `-no-window` for `adb`-only runs, `adb emu kill` to shut down.

### Emulator text input

`hw.keyboard=yes` in `~/.android/avd/whatsnext.avd/config.ini` routes host keystrokes
into the guest. With `no`, typing into an `EditText` silently does nothing on
the emulator while the app is fine — `adb shell input text "..."` still works,
because that injects through the input service rather than the host keyboard.
Find the file with `avdmanager list avd` (it prints the AVD `Path:`).

`hw.keyboard=yes` hides the on-screen keyboard; run
`adb shell settings put secure show_ime_with_hard_keyboard 1` to get the soft
keyboard back when needed. `config.ini` is read at boot, so restart the AVD
after editing, and only `config.ini` is editable — `hardware-qemu.ini` in the
same directory is regenerated from it. To see whether the IME is actually
raised: `adb shell dumpsys input_method | grep -E "mInputShown|mServedView"`.

Stock `google_apis` images ship no offline German voice, so the TTS setup dialog
is expected there. Verify TTS, kiosk and boot on the tablet (`MANUAL_TESTS.md`).

## Commands

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64  # or /home/node/.android-toolchain/jdk
./gradlew test
./gradlew test --tests "com.dementia.whatsnext.AnnouncementBuilderTest"
./gradlew testCoverage
./gradlew testDebug
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s WhatsNext
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Coverage is local-JVM coverage only. Gradle forbids `:` in task names, so the
tasks are `testCoverage` and `testDebug`. `testCoverage` covers the pure core
logic and the extracted policy/coordinator units; its HTML report is at
`app/build/reports/jacoco/testCoverage/html/index.html`. `testDebug` covers all
classes loaded by JVM tests; Activities, services, and other Android glue show as
uncovered because there are no instrumentation tests in this project. The
all-classes HTML report is at
`app/build/reports/jacoco/testDebug/html/index.html`.

Device-only checks (TTS voice, kiosk, boot, touch, display) live in
`MANUAL_TESTS.md`; they cannot run in this container.

Kiosk (optional, only after a factory reset with no accounts):

```bash
adb shell dpm set-device-owner com.dementia.whatsnext/.AdminReceiver
```

## Architecture

- `MainActivity`: HOME + LAUNCHER, orientation-aware (landscape side-by-side,
  portrait clock above button), immersive, keep-screen-on; builds the view tree
  in code.
- `ClockView`: Canvas drawing of date/time/period/circle; text lives in
  `ClockText`, layout math in `ClockGeometry`; optional bundled image inside the
  tap circle.
- `ButtonImageCatalog` + `ButtonImageStore`: fixed bundled button images and the
  persisted selection; no image means the default text circle.
- `TouchGesture`: pure tap policy; `TouchGestureTest` guards it.
- `TouchTracker`: pure MotionEvent state machine behind `TouchGesture`.
- `AnnouncementBuilder`: pure German wording.
- `AnnouncementComposer`: pure load-result → spoken paragraph decision.
- `NightMode`, `TtsTapPolicy`/`AudioAudibility`, `AppointmentPresentation`
  (ordering, labels, duration choices, defaults, past warning), `AdminScreenState`,
  `KioskUiState`, and `BootPolicy`: pure decisions shared by activities/receivers.
- `Appointment`: template with start, title, duration, `Recurrence`, and
  `excludedDates`.
- `AppointmentSchedule`: pure expansion of templates into concrete occurrences;
  daily/weekly recurrence and skipped dates.
- `AppointmentMutations`: pure add/update/delete/exception validation.
- `AppointmentStore`: JSON codec + orchestration; storage goes through
  `AppointmentPersistence`, with `SharedPreferencesAppointmentPersistence` as the
  Android adapter.
- `TtsController`: native `TextToSpeech`, offline German voices only; ranking,
  init-race, and utterance-state logic live in `TtsSelection`.
- `SpeechSettings` + `SpeechSettingsStore`: caregiver rate and preferred offline
  voice; `AdminActivity` edits and previews, `TtsController` applies.
- `AdminActivity`: caregiver settings page with a separate `Termine` subpage for
  the variable appointment list; 3 s top-left long-press; handles common
  configuration changes without recreating.
- `KioskCoordinator` + `KioskPolicy`: pure enable/disable ordering and durability;
  `AndroidKioskPolicy` is the DevicePolicyManager/Activity adapter.
- `KioskController`: facade for device-owner kiosk state.
- `BootReceiver` / `AdminReceiver`: boot launch and device-owner kiosk.
- Android classes stay thin adapters. Put new decisions in the pure units above
  and cover them with JVM tests; only view/dialog/policy wiring belongs in the
  activities and receivers.

## Invariants

- **Offline TTS only.** Never select `isNetworkConnectionRequired` voices or
  fall back to the network. If no offline German voice exists, keep
  `setupRequired` true, log why, and show the setup dialog / retry.
- **Speech profile is caregiver-controlled but safe.** The caregiver may choose
  a rate from 70–115% in 5% steps and a preferred offline German voice. The
  voice list must never include network voices. If the preferred voice is
  missing, fall back to the automatic ranking; persist with `commit()` and
  restore the previous profile on failure. `MainActivity` picks up changes on
  resume; the caregiver preview is temporary until saved.
- **TTS init failure is visible.** `TtsController` times out after 8 s; on
  failure, hide the "Einen Moment" subtitle and show the setup dialog.
- **TTS runtime failure is visible.** A muted media stream or a
  `speak`/`onError` failure must show a dialog with a retry (`recreate()` for
  engine errors, a volume re-check for a muted stream). Never fail silently.
  Ignore callbacks from stale utterances so a replaced announcement cannot
  raise a false error.
- **Spoken sentences are separated by a short pause.** `TtsController` splits
  the paragraph with `SpeechText` and queues a 500 ms silent utterance between
  sentences. Do not split ordinal dates such as “4. Dezember”. Only the final
  sentence completes the announcement callback.
- **Appointment loads are fail-safe.** `duration` is required; no `optInt`, no
  migration. `recurrence` and `excludedDates` are optional on read so old data
  loads as one-time with no exceptions. Parse failures return
  `AppointmentLoadResult.Failed`; `add`/`delete`/exception changes must not
  overwrite unreadable data. The admin screen offers an explicit reset. An
  unreadable load must never be announced as “Heute ist kein Termin”; speak the
  date/time and ask for a caregiver instead (`AnnouncementBuilder.buildUnavailable`).
- **Appointment and kiosk writes are durable.** Appointment mutations and the
  `kiosk_disabled` flag use `commit()` and check the result; never `apply()`.
  On failure, restore the previous in-memory value, tell the caregiver, and do
  not report success (keep the edit dialog open for appointments; keep kiosk
  active if the flag could not be written).
- **Recurring appointments:** only daily and weekly series exist. A weekly series
  recurs on the weekday of `Appointment.start`; `start` is the first occurrence.
  There is no end date: delete the series to stop it. `excludedDates` skips
  individual occurrences; per-occurrence editing is not supported. A series can
  be edited as a whole through `AppointmentStore.update` (`mergeEdit`): the id
  and `excludedDates` survive, and exceptions are cleared only when the edit
  turns the series into a one-time appointment. The exceptions control stays
  visible on every appointment row; for a one-time appointment it is disabled
  and drawn in the lighter `day_disabled` gray. `MainActivity` expands templates
  with `AppointmentSchedule` for today and tomorrow before `AnnouncementBuilder`
  runs. A recurring series may start in the past as long as an occurrence is
  still upcoming.
- **Announcement window:** "Gleich" within 30 min before start; "Jetzt" from
  start until `min(duration / 3, 15 min)`; afterwards ignore it. An ongoing
  appointment inside the window beats a later upcoming one. Say "Heute ist kein
  weiterer Termin" if one existed today, else "Heute ist kein Termin".
- **The appointment title is spoken verbatim.** The app never inserts a
  predicate of its own: the sentence is "Um 6 Uhr abends" followed by the
  caregiver's text, e.g. "Um 6 Uhr abends gibt es Abendessen". The caregiver
  completes the sentence; do not reintroduce "ist ein Termin:" or splice the
  title after "ist". The caregiver screen caps the text at
  `AnnouncementBuilder.MAX_TITLE_CHARS` and refuses an empty one, because the
  title is the whole continuation.
- **Past one-time appointments warn, not silently disappear.** Use
  `AnnouncementBuilder.isPastAndUnannounceable`; warn only after the now window,
  keep the add dialog open on cancel, and allow "Trotzdem speichern". Recurring
  series save without this warning, because their first occurrence may be in the
  past while later occurrences remain.
- **Touch:** every release speaks unless it is a swipe beyond
  `TouchGesture.SWIPE_SLOP_DP` or a >=3 s single-pointer press in the 220 dp
  top-left corner, which opens the caregiver screen. A swipe must do neither.
  Multi-touch must never open admin. Do not reintroduce a duration dead zone;
  `TouchGestureTest` covers the boundary.
- **Admin state survives common config changes.** `AdminActivity` handles
  orientation, screen size, keyboard, UI mode, font scale, and density changes
  without recreating, preserving an open draft. Do not remove those
  `configChanges` without an `onSaveInstanceState` replacement.
- **Caregiver navigation:** `Einstellungen` is the entry screen. The variable
  appointment list lives on its own `Termine` subpage, not on the settings page.
  Keep the settings order and the two back buttons (“Zurück zum Hauptschirm” and
  “Zurück zu Einstellungen”); hardware Back follows the same path. Back buttons
  use the outlined `backButton` style with an arrow, not the filled action
  button style, so they read as navigation rather than another setting.
- **Palette:** all colours live in `res/values/colors.xml`; use `R.color.*`.
  Do not hardcode hex in Kotlin. `PaletteContrastTest` enforces the floors:
  3:1 between the button, its rim and the clock text and what is behind them,
  4.5:1 for every label, and a visible step between resting and pressed. The
  button fill is the page background in both modes, so the rim marks the
  button. Pressing darkens the day fill; at night the rim brightens.
- **The button is a signpost, not the hit area.** The whole screen stays the tap
  target, so nothing in the touch path may consult the button geometry. Rim and
  pressed scale are drawn from `ClockLayout`, and the rim stroke width comes
  from there too, because it scales with `PATIENT_UI_SCALE`; a paint created
  once at the unscaled width leaves a gap between disc and rim.
- **Orientation is not locked.** Do not set `screenOrientation` on the main or
  caregiver activity. `ClockGeometry` detects portrait from the view
  dimensions: landscape keeps the clock left and the button right; portrait
  stacks the clock above the button. Rotation follows the tablet's auto-rotate
  setting. Test both orientations on the tablet.
- **The subtitle area stays free.** `ClockGeometry` reserves the bottom
  `SUBTITLE_RESERVE_FRACTION` in landscape and the taller
  `PORTRAIT_SUBTITLE_RESERVE_FRACTION` in portrait for the spoken paragraph,
  then centres the clock block and button in the area above it. Do not centre
  them against the full screen height; a multi-line announcement must not cover
  either one.
- **Button images are fixed offline assets.** Put them in
  `res/drawable-nodpi/`, keep them square, and list them in
  `ButtonImageCatalog`. A selected image is clipped inside the existing rim;
  transparent areas show the button fill. Hide the text and hint, but keep the
  press animation, full-screen tap target, and accessibility description. Each
  choice may supply day/night and pressed rim colours; otherwise the global ring
  palette is used. The fill is the page background in both modes, so the rim
  carries the night press cue. Keep colours in `colors.xml` and preserve the
  contrast floors.
  Unknown or missing selections fall back to the default “Tippen um zu hören”
  circle; persist the id with `commit()`.
- **Night schedule and brightness are caregiver settings.** `NightMode` derives
  day/night from `DisplaySettings` — a quarter-hour window, default 22:00–07:00,
  night brightness default 15 %, day following the device unless the caregiver
  opts in. They persist through `DisplaySettingsStore` with `commit()` and the
  appointment failure rule: no success report on a failed write, previous values
  restored. An unreadable window or brightness falls back to the default instead
  of breaking the clock. The main screen compares the whole
  `NightMode.Presentation`, so a brightness-only edit applies immediately rather
  than at the next day/night switch.
- German wording changes must update `AnnouncementBuilderTest`. `spokenTime`
  uses "ein Uhr" before "Uhr" and "eins" after "nach/vor"; `appointmentTime`
  uses the 12-hour hour plus a time-of-day word.
- **Salutation:** every announcement starts with "Hallo Mama, hallo Papa." at
  all hours. Do not reintroduce time-of-day greetings ("Guten Morgen", "Guten
  Tag", "Guten Abend"). Store the salutation without the final period; the
  preamble adds exactly one.
- **Patient-facing time is 12-hour.** `ClockView` displays `h:mm` ("6:05"); the
  period label below disambiguates morning and evening. Appointment speech is
  12-hour plus a time-of-day word ("6 Uhr abends", "9 Uhr vormittags"). The
  caregiver screen keeps 24-hour labels and pickers.
- **No backup of local data.** Keep `android:allowBackup="false"`; the
  `sharedpref/whatsnext.xml` file (appointments, display, speech, button-image
  settings, and kiosk flag) is excluded from cloud backup and device transfer.
  Update both XML rule files if prefs change.
- **Kiosk exit is durable.** "Kiosk beenden" persists `kiosk_disabled` first and
  refuses to change the live kiosk state if that write fails; then it clears the
  persistent HOME role and removes lock-task packages. `MainActivity` and
  `BootReceiver` must not re-enable while the flag is set; "Kiosk wieder
  aktivieren" clears it.
- Stay local/offline: no `INTERNET`, analytics, or remote calls.

## Known gaps

- "Kiosk beenden" clears the device-owner persistent HOME, but if Whats Next is
  the user-selected default HOME, Home still opens it until the default is
  changed in system settings.

## Non-issues

- The caregiver screen has no PIN gate. This is intentional: the 3 s top-left
  long-press is the caregiver access control, and multi-touch never opens it.
  Do not reintroduce a PIN without a product decision.
- DST transition at 02:00–03:00 is accepted as unimportant. Appointments use
  `LocalDateTime`; a 02:xx appointment can be skipped or announced twice on the
  clock change. Do not redesign the appointment schema for this.
