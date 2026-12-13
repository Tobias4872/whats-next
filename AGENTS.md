# AGENTS.md

Native Android app (`com.dementia.whatsnext`) for a person living with
dementia: a full-screen clock/date/time-of-day, tap-to-speak announcements in
German or English, local appointments, optional device-owner kiosk. No browser,
WebView, web server, analytics, or `INTERNET` permission.

## Toolchain and environment

- JDK **17** is required. Gradle 8.9 fails on JDK 25; `./gradlew -version` must
  report 17. Pinned: Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21.
- `compileSdk`/`targetSdk` 35, `minSdk` 26. Needs platform 35 and build-tools
  35.0.0; set `ANDROID_HOME`. `local.properties` is gitignored.
- Do not add AndroidX/Compose to the app by default. The app uses framework
  `Activity`/views; the UI is programmatic (no `res/layout/`). AndroidX is used
  by tests only (`androidx.test`, Espresso) and does not enter the APK.
- This Docker container has **no `/dev/kvm`** and no display: build and run JVM
  tests only; do not start the emulator here. The toolchain is not committed:
  in this container it lives in `/home/node/.toolchain` (`jdk/`, `sdk/`), and
  `local.properties` must point `sdk.dir` there. Export
  `JAVA_HOME=/home/node/.toolchain/jdk` before running Gradle.
- The "SDK XML versions up to 3 but version 4 was encountered" warning is
  benign; ignore it.
- No CI, lint, formatter, or typecheck config. `./gradlew test` is the
  verification. No other instruction files (`CLAUDE.md`, Cursor, Copilot,
  `opencode.json`) exist.
- JVM tests use JUnit 4 plus the real `org.json:json` test dependency; Android's
  `org.json` is a stub in local unit tests.
- Activity and UI tests also run on the JVM: Robolectric 4.14 + `androidx.test`
  + Espresso, in `src/test`. The first run downloads the `android-all` jar;
  Gradle passes the JDK 17 `--add-opens` flags Robolectric needs.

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

Stock `google_apis` images ship no offline German or English voice, so the TTS
setup dialog is expected there. Verify TTS, kiosk and boot on the tablet
(`MANUAL_TESTS.md`).

## Commands

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64  # or /home/node/.toolchain/jdk
./gradlew test
./gradlew testDebugUnitTest --tests "com.dementia.whatsnext.AnnouncementBuilderTest"
./gradlew testDebugUnitTest --tests "*UiTest"
./gradlew testCoverage
./gradlew testDebug
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s WhatsNext
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

Coverage is local-JVM coverage only. Gradle forbids `:` in task names, so the
tasks are `testCoverage` and `testDebug`. `testCoverage` covers the pure core
logic and the extracted policy/coordinator units; a unit belongs there when its
source file does not `import android.`, and `CoverageScopeTest` fails when such a
unit is missing from the allowlist, so a new pure unit cannot be forgotten. Its
HTML report is at
`app/build/reports/jacoco/testCoverage/html/index.html`. An invariant that no
test can violate must not use an inlined `checkNotNull` or `requireNotNull`: the
null test becomes a branch in the caller that can never be taken.
`AppointmentStore` uses `Objects.requireNonNull` through a small documented helper
for exactly that case, so the report stays at 100 % lines and branches. `testDebug`
covers all classes loaded by JVM tests, including the Robolectric activity tests;
services and receivers remain uncovered because there is no device test run. The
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
  portrait clock above picture), immersive, keep-screen-on; builds the view tree
  in code.
- `ClockView`: Canvas drawing of date/time/period and the square picture; text
  lives in `ClockText`, layout math in `ClockGeometry`; the picture is a bundled
  asset or a caregiver's imported photo, chosen per appointment or as a default.
- `ButtonImageCatalog` + `ButtonImageStore`: bundled pictures, the shared frame
  set for imported photos, and the persisted default; every bundled id resolves
  to an entry, and a `custom:<file>` id is validated by `PictureId`.
- `PictureId` + `PictureResolver`: picture identity (`custom:<file name>`) and
  the only place that checks whether an imported file exists; the resolver's
  fallback chain is appointment → caregiver default → bundled `calendar`.
- `PictureImporter` + `CustomPictureStore` + `PictureBitmaps`: import
  normalisation (EXIF-upright, square centre crop, `MAX_SIDE` bound, WebP),
  private storage and orphan cleanup, and bounded decoding for the view.
- `ScreenVisualPolicy`: pure decision which picture the patient screen shows,
  built from the same `AnnouncementPlanner` plan as the speech.
- `TouchGesture`: pure tap policy; `TouchGestureTest` guards it.
- `TouchTracker`: pure MotionEvent state machine behind `TouchGesture`.
- `AnnouncementPlanner`: pure, language-free decision of what is relevant
  (now/soon/later/tomorrow, no-more/no-today); the evening preview picks
  tomorrow's first non-daily occurrence only.
- `AnnouncementRenderer`: fills caregiver templates with language-pack values.
- `AnnouncementBuilder`: compatibility facade over planner + renderer; keeps the
  old German defaults and tests.
- `AnnouncementComposer`: pure load-result → spoken paragraph decision.
- `LanguagePack` + `GermanLanguagePack`/`EnglishLanguagePack`: words, ordinals,
  date/time phrases, and caregiver-list labels.
- `SpokenTemplates` + `SpokenTemplateStore` + `SpokenTemplateEngine`: editable
  spoken sentences, durable storage, `$placeholder` substitution and validation.
- `AppLanguage` + `AppLanguageResolver`: first-run language choice, system
  fallback before the choice, and locale-wrapped activity contexts.
- `NightMode`, `TtsTapPolicy`/`AudioAudibility`, `AppointmentPresentation`
  (ordering, labels, duration choices, defaults, past warning), `AdminScreenState`,
  `KioskUiState`, and `BootPolicy`: pure decisions shared by activities/receivers.
- `Appointment`: template with start, title, optional `spokenTemplate`, duration,
  `Recurrence`, and `excludedDates`.
- `AppointmentSchedule`: pure expansion of templates into concrete occurrences;
  daily/weekly recurrence and skipped dates.
- `AppointmentMutations`: pure add/update/delete/exception validation.
- `AppointmentStore`: JSON codec + orchestration; storage goes through
  `AppointmentPersistence`, with `SharedPreferencesAppointmentPersistence` as the
  Android adapter.
- `TtsController`: the offline-only voice policy, ranking fallback, init race,
  sentence pauses and utterance state; the Android engine sits behind
  `TtsEngine`.
- `TtsEngine` + `AndroidTtsEngine`: the engine boundary. The interface is the
  slice of `TextToSpeech` the controller needs (language, voices, rate, progress
  callbacks, speak/pause/stop); `AndroidTtsEngine` is the only production
  implementation. `TtsController` takes an engine factory so a test can pass a
  fake; the activities always use the Android engine.
- `AppTime` + `TimeProvider`: the screens' single clock. `ClockView`,
  `MainActivity` and `AdminActivity` read `AppTime.now()`; production always
  uses the system clock, a test can pin it with `AppTime.override`.
- `res/values/ids.xml`: the stable id UI tests use to address the patient
  screen's root. The screens stay programmatic; an id is not a layout.
- `SpeechSettings` + `SpeechSettingsStore`: caregiver rate and preferred offline
  voice; `AdminActivity` edits and previews, `TtsController` applies.
- `AdminActivity`: caregiver settings page with separate `Termine` and
  `Gesprochener Text` subpages; 3 s top-left long-press; handles common
  configuration changes without recreating. It is a navigator and adapter; the
  view code lives in `AdminWidgets` (shared styling and dialog scaffolding),
  `AdminSettingsDialogs` (language, voice, display, night-window picker),
  `AppointmentEditor` (add/edit, validation, past warning),
  `ButtonImageDialog` + `PicturePicker` + `PicturePickerLauncher` (default
  picture, shared spinner, document-picker round trip), and
  `PlaceholderPickerDialog` + `SpokenPreview` (shared by the spoken-text page and
  the editor). `PictureChoices` is the pure entry/selection rule both picture
  pickers use.
- `KioskCoordinator` + `KioskPolicy`: pure enable/disable ordering and durability;
  `AndroidKioskPolicy` is the DevicePolicyManager/Activity adapter.
- `KioskController`: facade for device-owner kiosk state.
- `BootReceiver` / `AdminReceiver`: boot launch and device-owner kiosk.
- Android classes stay thin adapters. Put new decisions in the pure units above
  and cover them with JVM tests; only view/dialog/policy wiring belongs in the
  activities and receivers.

## UI tests (JVM, Robolectric)

`MainActivityUiTest`, `LanguagePickerUiTest`, `LanguageChangeUiTest`,
`SystemLanguageTest`, `AdminAppointmentsUiTest` and `TtsControllerTest` run
under Robolectric as part of `./gradlew test`; no emulator is involved.
`PatientScreenUiTest` is their abstract fixture and is not a test itself.

- Activity/UI tests are named `*UiTest` so they stay distinguishable from the
  pure JVM tests without a separate package. `./gradlew testDebugUnitTest
  --tests "*UiTest"` runs only those.
- `MainActivityUiTest` covers the 3 s top-left press that opens `AdminActivity`.
- `LanguagePickerUiTest` covers LANG-1 on the JVM: first launch shows only the
  picker, the choice is stored, the patient and caregiver activities are wrapped
  with that locale, the clock's date/time/period text, the full default spoken
  paragraph, and the requested TTS locale follow that choice, and a restart does
  not show the picker again. The English branch runs with a German device
  language so the assertion can only pass if the stored choice drove the wrap.
- `LanguageChangeUiTest` covers LANG-2: changing the stored choice later keeps
  custom sentences, switches untouched defaults, and recreates the caregiver
  activity in the new language.
- `AdminAppointmentsUiTest` covers the extracted editor's wiring: opening it
  from the `Termine` page, the required title, saving, and cancelling back to the
  stored list.
- `installTouchHandler` timestamps with `SystemClock.elapsedRealtime()`, not
  `MotionEvent.eventTime`. Advance `ShadowSystemClock` between DOWN and UP; a
  fabricated event time does nothing.
- Seed and clear state through `TestState` (`whatsnext` prefs). If a test pins
  `AppTime`, reset it in teardown.
- `TtsControllerTest` runs the real controller against `FakeTtsEngine`
  (constructor injection, no global override).
- The Canvas is not asserted: `ClockView` exposes the date/time/period strings
  it draws so `LanguagePickerUiTest` can assert them, while `ClockText` and the
  language-pack tests cover their wording. Real speech and voice data stay in
  `MANUAL_TESTS.md`.

## Invariants

- **Offline TTS only.** Never select `isNetworkConnectionRequired` voices or
  fall back to the network. If no offline voice exists for the chosen language,
  keep `setupRequired` true, log why, and show the setup dialog / retry.
- **Speech profile is caregiver-controlled but safe.** The caregiver may choose
  a rate from 70–115% in 5% steps and a preferred offline voice for the chosen
  language. The voice list must never include network voices or voices for a
  different language. If the preferred voice is missing, fall back to the
  automatic ranking; persist with `commit()` and restore the previous profile on
  failure. `MainActivity` picks up changes on resume; the caregiver preview is
  temporary until saved.
- **TTS init failure is visible.** `TtsController` times out after 8 s; on
  failure, hide the loading subtitle (“Einen Moment …” / “One moment …”) and show
  the setup dialog.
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
  migration. `recurrence`, `excludedDates`, and `spokenTemplate` are optional on
  read so old data loads as one-time with no exceptions and the default spoken
  sentence. Parse failures return `AppointmentLoadResult.Failed`;
  `add`/`delete`/exception changes must not overwrite unreadable data. The admin
  screen offers an explicit reset. An unreadable load must never be announced as
  “Heute ist kein Termin”; speak the date/time and ask for a caregiver instead
  (`AnnouncementBuilder.buildUnavailable`).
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
- **Announcement window:** "Gleich"/"Soon" within 30 min before start;
  "Jetzt"/"Now" from start until `min(duration / 3, 15 min)`; afterwards ignore
  it. An ongoing appointment inside the window beats a later upcoming one. Say
  the no-more sentence if one existed today, else the no-today sentence. From
  `AnnouncementPlanner.EVENING_HOUR` (18:00), when nothing is left today,
  announce tomorrow's earliest one-time or weekly occurrence; a daily series
  (breakfast, lunch) is routine and is skipped, so a next day with only daily
  series is announced as no-more/no-today alone.
- **The appointment title is a short list label.** The spoken sentence is a
  separate, optional template. Without one, the global `appointment` template
  wraps the title (`$when $title.`), which preserves the old behaviour. With one,
  the caregiver owns the full sentence and may reorder words or omit the time by
  not using `$when`. The title is still spoken verbatim through `$title`; do not
  splice it into a predicate of the app's own. The title field is capped at
  `AnnouncementBuilder.MAX_TITLE_CHARS` and refuses to be empty; the spoken
  template is capped at `AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS`.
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
  appointment list lives on its own `Termine` subpage and the spoken sentences on
  their own `Gesprochener Text` subpage, not on the settings page. Keep the
  settings order. Every page starts with a breadcrumb:
  “← Hauptbildschirm / Einstellungen [/ Termine | / Gesprochener Text]”.
  “Hauptbildschirm” finishes the caregiver activity and returns to the clock;
  “Einstellungen” returns to the settings page; clickable ancestors are
  underlined, and the current page is the bold, non-clickable, plain last crumb.
  The breadcrumb scrolls with the page content (it is not sticky). Hardware Back
  still goes up one level (subpage → Einstellungen, Einstellungen → main screen).
- **Settings are rows, not buttons.** The settings page is a list of tappable
  rows (bold label, muted current value, chevron), at least 72 dp high, not a
  column of filled buttons. Use the `space_*` dimens for the caregiver screen
  and keep the filled accent style for actions that open a dialog or switch
  page.
- **Dialogs share a header.** Build app dialogs with
  `DividerAlertDialogBuilder`, not `AlertDialog.Builder`, so every title is
  followed by a 1 dp `day_divider` before the content. Platform date and time
  pickers keep their native header.
- **Palette:** all colours live in `res/values/colors.xml`; use `R.color.*`.
  Do not hardcode hex in Kotlin. `PaletteContrastTest` enforces the floors:
  3:1 between the picture frame and the clock text and what is behind them,
  4.5:1 for every label, and a visible step between resting and pressed. Each
  picture's frame has day and night colours; the pressed frame is a visibly
  lighter shade, by day and at night, and `PaletteContrastTest` asserts that
  direction.
- **The picture is a signpost, not the hit area.** The whole screen stays the tap
  target, so nothing in the touch path may consult the picture geometry. Frame
  and pressed scale are drawn from `ClockLayout`, and the frame stroke width
  comes from there too, because it scales with `PATIENT_UI_SCALE`; a paint
  created once at the unscaled width leaves a gap between picture and frame.
- **Orientation is not locked.** Do not set `screenOrientation` on the main or
  caregiver activity. `ClockGeometry` detects portrait from the view
  dimensions: landscape keeps the clock left and the picture right; portrait
  stacks the clock above the picture. Rotation follows the tablet's auto-rotate
  setting. Test both orientations on the tablet.
- **The subtitle area stays free.** `ClockGeometry` reserves the bottom
  `SUBTITLE_RESERVE_FRACTION` in landscape and the taller
  `PORTRAIT_SUBTITLE_RESERVE_FRACTION` in portrait for the spoken paragraph,
  then centres the picture in the area above it and centres the clock block on
  the picture itself (portrait centres it in the upper pane). On a tall pane the
  picture's side gap is raised to its vertical gap, capped at a quarter of the
  pane width, so it does not hug the right edge; the picture shrinks slightly
  and stays centred. Do not centre them against the full screen height; a
  multi-line announcement must not cover either one.
- **Pictures are bundled offline assets plus caregiver imports.** Bundled
  pictures live in `res/drawable-nodpi/`, stay square, and are listed in
  `ButtonImageCatalog` with day/night and pressed frame colours. `calendar` is
  the bundled default. The caregiver may also import a photo from the device for
  the default picture or for one appointment: the system document picker
  (`ACTION_OPEN_DOCUMENT`, no persistable permission, no `INTERNET`) returns a
  file that is copied into `filesDir/pictures/<uuid>.webp` at pick time, never
  linked. An import is normalised first — EXIF-upright, centre-cropped square,
  scaled to `PictureBitmaps.MAX_SIDE`, re-encoded as WebP — so the view never
  decodes full-resolution camera output. Only the file name is stored, as a
  `custom:<name>` id; `PictureId` validates it and must reject anything that
  could leave that directory. A missing or invalid file falls back to the
  caregiver default and then to `calendar`. Unreferenced photos are collected on
  the caregiver list refresh and after a successful write, never while the
  appointment list is unreadable. Imported photos share the
  `custom_picture_frame_*` colours; never derive frame colours from the photo.
  Kiosk lock task blocks the picker, so the caregiver screen refuses with a
  message instead of launching it. The picture is never clipped to a circle: it
  is drawn as a square with a frame, and the screen shows no text under it.
  Transparent areas show the page background. Keep the press animation,
  full-screen tap target, and accessibility description. Keep colours in
  `colors.xml` and preserve the contrast floors.
- **The picture follows the announcement plan.** `ScreenVisualPolicy` uses the
  same `AnnouncementPlanner` plan as the speech: an upcoming appointment shows
  its own picture (or the default picture when it has none); no relevant
  appointment shows the default picture; unreadable appointments also keep the
  default picture, because the screen has no caption at all and the spoken
  paragraph carries the explanation. From `AnnouncementPlanner.EVENING_HOUR`
  (18:00) until midnight, when nothing is ongoing or upcoming today, the bundled
  `night_calendar` picture is shown; it deliberately replaces tomorrow's preview
  until the day rolls over, while the spoken paragraph may still announce
  tomorrow's first non-daily appointment. The evening picture is not selectable
  by a caregiver. The appointment picture is per series (`Appointment.imageId`,
  optional in JSON); the default picture is the global `button_image_id`, and
  unknown ids fall back to `calendar`. Persist ids with `commit()`.
- **Night schedule and brightness are caregiver settings.** `NightMode` derives
  day/night from `DisplaySettings` — a quarter-hour window, default 22:00–07:00,
  night brightness default 15 %, day following the device unless the caregiver
  opts in. They persist through `DisplaySettingsStore` with `commit()` and the
  appointment failure rule: no success report on a failed write, previous values
  restored. An unreadable window or brightness falls back to the default instead
  of breaking the clock. The main screen compares the whole
  `NightMode.Presentation`, so a brightness-only edit applies immediately rather
  than at the next day/night switch.
- **Language is chosen once and stored.** The first launch shows a bilingual
  picker; the choice drives UI resources, spoken defaults, placeholder words, and
  the offline TTS language. Before the choice, the system language selects the
  setup translation. Changing it later keeps customized templates and warns that
  they remain in the old language; default templates follow the new language.
  Never depend on the system language after setup.
- **UI text lives in resources.** Keep German defaults in `values/strings.xml`
  and English in `values-en/strings.xml`; keep the key/format-argument sets in
  sync (`ResourceParityTest`). Do not hardcode user-facing text in activities.
- **Spoken text is caregiver-editable.** `SpokenTemplates` holds salutation,
  date, time, appointment fallback, no-more, no-today, and unavailable
  sentences. `SpokenTemplateEngine` supports `$placeholder`, `$$` for a literal
  dollar sign, rejects unknown placeholders in the editor, and never speaks a
  raw `$name`. Stored invalid templates fall back to the language default.
- **Placeholders separate grammar from vocabulary.** The caregiver owns word
  order and sentence structure; `LanguagePack` supplies `$date`, `$time`,
  `$when`, `$appointmentTime`, `$hour`, `$minute`, `$title`, and the raw
  weekday/month/day values. Do not reintroduce per-language sentence builders.
- **Salutation is a template.** The default is `Hallo.` / `Hello.`; the caregiver
  may edit it. Do not reintroduce time-of-day greetings ("Guten Morgen", "Guten
  Tag", "Guten Abend").
- **Patient-facing time is 12-hour in both languages.** `ClockView` displays
  `h:mm` ("6:05"); the period label disambiguates morning and evening. German
  appointment speech uses "6 Uhr abends", English uses "6 in the evening"; the
  caregiver screen keeps 24-hour labels and pickers. The clock speaks the real
  minute ("drei Uhr 7", "seven past three"); only the first and last five
  minutes use "kurz nach" / "kurz vor", and quarter/half keep their phrases.
- **Language and template tests.** German and English full-paragraph tests are
  `AnnouncementBuilderTest` and `EnglishAnnouncementTest`; placeholder behaviour
  is `SpokenTemplateEngineTest`; picture selection is
  `ScreenVisualPolicyTest`. Update them when wording or defaults change.
- **No backup of local data.** Keep `android:allowBackup="false"`; the
  `sharedpref/whatsnext.xml` file (appointments, display, speech, spoken
  templates, language choice, picture settings, and kiosk flag) and the
  caregiver's imported photos in `filesDir/pictures` are excluded from cloud
  backup and device transfer. Update both XML rule files if prefs change.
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
