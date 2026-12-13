# Code Review — Whats Next

## Scope and verification

Reviewed the whole project since the first commit (`git diff 0b01315`), re-verified
against `e114820` ("allow to select images from device", the head of `master`).
There is no `docs/agents/issue-tracker.md` or formal spec, so the Spec axis uses
`AGENTS.md`, `README.md`, and `MANUAL_TESTS.md` as the requirements source.

I could not run the tests at first: `java` was not on `PATH`, and the
documented `/home/node/.toolchain` contains only `sdk/`. A JDK 17 does exist at
`/home/node/jdk17` (not the path `AGENTS.md:19-21` documents), so this pass **did**
run the suite: all 341 JVM tests, plus `testCoverage`. Findings below are
therefore reproduced, not inferred — except where an item is explicitly marked as
read-only (the device-only checks in `MANUAL_TESTS.md` still need the tablet).

Because `AGENTS.md` and `AdminActivity.kt` both changed since the first pass,
line numbers in the first revision had drifted. All anchors here are against
`e114820`.

Status legend:

- **OPEN** — reproduced in the current tree, fix still needed.
- **RESOLVED** — verified fixed; kept for the record with the evidence.
- **NARROWED** — the finding is real but smaller than first reported.
- **NEW** — added in this re-verification.

## Standards

### MUST FIX

- **RESOLVED** — **`testCoverage` omitted several documented pure units.**
  `app/build.gradle.kts` is a hand-maintained allowlist, and it omitted
  `ScreenVisualPolicy` (named as pure in `AGENTS.md`, 17 tests in
  `ScreenVisualPolicyTest`) plus `AppointmentStore` itself (only
  `AppointmentStoreKt*` was listed, though `AppointmentStoreTest` exercises the
  store against the `AppointmentPersistence` fake), `AdminBreadcrumb`/`AdminPage`/
  `AdminCrumb`, `AppointmentSummary` (both tested in `AdminPresentationTest`),
  `NightWindow`, `DisplaySettings` (tested in `NightModeTest`, missed because
  `NightMode*.class` does not match those names), and `mergeEdit`
  (`AppointmentKt`). The allowlist hid all of them, so the report read
  **100 % of 1,213 lines**.

  Fixed with nine patterns, deliberately scoped: `DisplaySettings.class` is exact,
  because the `*` form would also pull in the `DisplaySettingsStore` adapter.
  Rather than invert the whole filter — which would drag in activities, synthetic
  lambdas, and the Robolectric-only adapters — the rule is now enforced by a new
  `CoverageScopeTest`: a source file that does not `import android.` must have
  every type it declares (plus its `Kt` class for top-level functions) in the
  allowlist, with two reasons attached for `AnalogClock.kt` and `AppTime.kt`. The
  guard fails on the pre-fix tree for 5 files / 7 types and passes now; it skips
  `AppointmentStore.kt`, which imports `Context`, so that entry stays by hand.

  Running it surfaced two real test gaps that the old allowlist had hidden, both
  now closed: `NightWindow.contains` had never been exercised for a non-wrapping
  window (e.g. 01:00–05:00, which a caregiver can pick), and
  `AppointmentStore.restore(null)` never ran because every write-failure test
  started from stored data.

  The two remaining uncoverable branches — the defensive `checkNotNull`
  assertions in `AppointmentStore.add`/`update`, which no test can fail because a
  successful `AppointmentMutations` change always carries the stored appointment —
  are **excluded by removing the branch, not by filtering**: JaCoCo has no
  line-level exclusion, and `checkNotNull`/`requireNotNull` are inlined, so the
  null test lands in the caller. They now go through a documented
  `storedAppointment` helper that calls `Objects.requireNonNull`, which keeps the
  message and produces no branch. `AGENTS.md` records the rule so the pattern is
  not "simplified" back. Report: **100 % — 1,347 lines, 699 branches, 0 missed**.

### MEDIUM

- **OPEN** — **`AdminActivity` is a 2,391-line god activity.** It owns three
  screens, breadcrumbs, styling, all dialogs, persistence orchestration, picture
  import, and a 372-line appointment editor
  (`AdminActivity.kt:1930-2302`). Five copies of
  `setPadding(dp(24), dp(8), dp(24), dp(8))` remain at `:1032, 1184, 1321, 1833,
  1941`; two near-identical local `row()` helpers remain at `:1324` and `:1961`.
  It grew by 154 lines since the first pass, and the image-import commit added a
  new ~70-line duplicated block (see the picture-picker NIT below). This is
  Divergent Change plus Duplicated Code. `AGENTS.md:192-194` asks activities to
  stay thin adapters; extract the dialog scaffolding, the picture picker, and the
  appointment editor.
- **OPEN (narrowed)** — **The caregiver spacing grid is only partly followed.**
  `AGENTS.md:314` asks for the `space_*` dimens. The settings page and the
  breadcrumb do use them (`:315, 362, 379-380, 476-499, 556-559`). The dialogs do
  not: the five repeated `24/8` paddings above, plus the label and row spacing
  inside them (`:1057, 1071, 1199, 1207, 1372, 1395, 1551, 1692, 1948, 2329`)
  and the thumbnail margin at `:2092`, are all raw `dp(...)`. A
  `dialogContent()` helper that returns a `space_l`/`space_s`-padded
  `LinearLayout`, and a `space_*` pass over the dialog bodies, fixes this
  consistently.
- **OPEN (latent)** — **`PaletteContrastTest` keeps a hardcoded picture list.**
  `PaletteContrastTest.kt:49-61` lists 11 pictures by hand. The list is
  *currently complete* (nine bundled plus `night_calendar` and `custom_picture`),
  so nothing is unchecked today; the risk is the next picture. The press-cue half
  is resolved: `:69-76` assert that day-pressed lightens and night-pressed
  brightens. Do **not** derive the list from `ButtonImageCatalog`: this is a plain
  JVM test and `R.color` ids cannot be turned back into names there. Derive it
  from `colors.xml` instead — every name ending in `_frame_day` must have a
  `_frame_day_pressed`, `_frame_night`, and `_frame_night_pressed` sibling. That
  covers a new bundled picture, the evening picture, and the shared
  `custom_picture` set without anyone editing the test.

### NIT

- **RESOLVED** — **Dead `outlineButton`,** deleted in `e114820`. See the new item
  below, because the doc sentence it served is still there.
- **OPEN** — **Dead code: `AnalogClock`.** `AnalogClock.kt` has no production
  caller; only `AnalogClockTest` uses it, and it is absent from the `testCoverage`
  allowlist. Nothing in `ClockView` draws an analog face. Delete the unit and its
  test, or wire it into the screen.
- **OPEN** — **Unused permission.** `AndroidManifest.xml:5` requests
  `MODIFY_AUDIO_SETTINGS`; `src/main` only reads `getStreamVolume` and
  `isStreamMute` (`TtsController.kt:338-339`), which need no permission. Remove
  it.
- **OPEN (three more)** — **Hardcoded UI strings.** `AdminActivity.kt:388`
  (`"›"`), `:984` (`"${voice.name} — $country"`), `:1104` and `:1111`
  (`"${…} %"`), `:1554` (`":"`), `:2330`
  (`contentDescription = "$name, $example"`). Move them to `strings.xml` with
  format arguments.
- **OPEN** — **Duplicated storage scaffolding.** `PREFS = "whatsnext"` appears
  seven times (`AppointmentPersistence.kt:32`, `KioskController.kt:22`,
  `AppLanguage.kt:29`, `SpokenTemplates.kt:92`, `ButtonImageStore.kt:16`,
  `DisplaySettingsStore.kt:21`, `SpeechSettingsStore.kt:17`), `prefs(context)`
  six times, and the read/commit/restore-on-failure shape five times
  (`DisplaySettingsStore.kt:27-73`, `SpeechSettingsStore.kt:21-52`,
  `ButtonImageStore.kt:22-46`, `SpokenTemplates.kt:139-175`,
  `AppLanguage.kt:38-46`). A shared durable-write helper would make the
  "persist with `commit()`, restore on failure" invariant harder to get wrong.
- **OPEN (worse)** — **Stale test inventory.** `README.md:88-93` and
  `AGENTS.md:198` name three Robolectric tests. The real set is
  `MainActivityUiTest`, `LanguagePickerUiTest`, `LanguageChangeUiTest`,
  `TtsControllerTest`, plus `SystemLanguageTest`. Note also that
  `PatientScreenUiTest` is only an abstract fixture that happens to carry the
  `*UiTest` name, so a `--tests "*UiTest"` run reports it as an empty class.
  Update both documents together.
- **NEW (NIT)** — **The picture picker is now duplicated too.** The spinner,
  thumbnail, and add-photo wiring exists twice — `showButtonImageDialog`
  (`AdminActivity.kt:1216-1277`) and the appointment editor (`:2085-2157`) — with
  the same rebuild/preview/pick logic. The appointment copy also initialises
  `imageIds`/`imageLabels` at `:2080-2082` only to overwrite them at
  `:2107-2110`. This is the strongest case yet for extracting one
  `picturePicker(...)` component (see the god-activity item).
- **NEW (NIT)** — **Two unrelated failures share one exception type.**
  `AppointmentWriteException` is an `IllegalStateException`
  (`AppointmentStore.kt:22`), and `AppointmentMutations.requireSuccess()` throws a
  plain `IllegalStateException` for a *rejected* mutation (`:230`). Every
  `catch (e: IllegalStateException)` in `AdminActivity` (`:1809, 1870, 1913,
  2225`) therefore reports "stored data unreadable" even when the cause is a
  rejection. It is only correct today because the subclass is always caught
  first — an ordering trap in four places. A distinct `AppointmentRejectedException`
  removes it.
- **NEW (NIT)** — **`AGENTS.md:316` still requires the outlined secondary style,
  but nothing implements it.** The only button helpers left are `button()`
  (filled accent, `:881`) and `dangerButton()` (`:885`); `outlineButton` was
  deleted with its only comment describing it as "secondary action: outlined like
  the back control". Either restore the style for a real secondary action or drop
  the sentence.

## Spec

### Resolved

- **RESOLVED** — **Day press cue is uniform (was MUST FIX).** Decision: "lighter
  on press". `colors.xml:27-31` states that the pressed frame is a lighter shade
  by day and at night; `PaletteContrastTest.kt:69-76` asserts the direction for
  every picture; `calendar` and `cake_and_coffee` both comply. Verified
  independently of the test by reading the palette values.

### MUST FIX

- **RESOLVED** — **A failed save discarded the caregiver's draft.**
  `AdminActivity` had `AppointmentWriteException` keeping the editor open, but a
  plain `IllegalStateException` called `dialog.dismiss()` and `refresh()`, which
  `AGENTS.md:255-259` forbids ("keep the edit dialog open for appointments"). It
  also conflated two failures: `loadForWrite()` throwing because the stored data
  is unreadable, and `requireSuccess()` throwing because a mutation was rejected.

  Fixed by naming the first case: `AppointmentUnreadableException` is thrown from
  `loadForWrite()` and still subclasses `IllegalStateException`, so the delete and
  exception handlers are untouched. The editor now keeps the draft in every
  failure arm — the reset offer for the unreadable case, `appointment_write_error`
  for a rejection, and the existing retry toast for a failed write. `refresh()`
  stayed explicit and now also runs on cancel, so the page cannot keep showing a
  list that no longer matches storage and a photo imported into an abandoned
  draft is collected.

  Reachability, corrected from the earlier note in this review: the branch is
  **defensive, not user-reachable**. `SharedPreferencesAppointmentPersistence`
  holds the cached `SharedPreferences` instance, so an external edit of the XML is
  invisible to a running process, and the only in-process writer always writes
  valid JSON. When the stored list *is* unreadable at launch, `AdminScreenState`
  disables "Neuer Termin" and the page shows the error plus the reset, so no
  editor can be opened. There is therefore no manual test for this path; the
  guard is the unit test that pins the new exception type. The fix is still worth
  having — the invariant is explicit, and the same catch was also reporting
  rejected mutations as "data unreadable".

### MEDIUM

- **OPEN** — **Caregiver TTS failure is only a toast.**
  `AdminActivity.kt:103-105` is silent when `pendingSpeech == null`, and
  `:246-247` maps `ShowSetup`/`ShowMuted` to a toast with no retry.
  `AGENTS.md:235-242` requires a visible setup/retry path and says never to fail
  silently. `MainActivity.kt:401-459` already has the dialog, the
  `TTS_SETTINGS` intent, and the retry; extract it into a shared helper both
  screens call.
- **OPEN** — **Committed editor config is machine-specific.** `.vscode/settings.json`
  is tracked (`git ls-files` lists it) and `:30` hardcodes
  `"kotlin.java.home": "/usr/lib/jvm/java-17-openjdk-amd64"`, a path that does
  not exist in the documented container setup. Correction to the first pass: the
  file is **not** in `.gitignore`; `.gitignore` does not mention `.vscode` at all.
  Either untrack it (and ignore it) or commit it without the absolute path.
- **NEW (MEDIUM)** — **The new backup promise is unbacked.** `e114820` added to
  `AGENTS.md:422-426` that the caregiver's imported photos in `filesDir/pictures`
  "are excluded from cloud backup and device transfer". Both
  `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml` still
  exclude only `sharedpref/whatsnext.xml`. `android:allowBackup="false"` makes
  this harmless in practice, but the invariant as written is false. Either add
  `<exclude domain="file" path="pictures/"/>` to both files or soften the
  sentence to say the photos are protected by `allowBackup="false"`.

### NIT

- **OPEN (narrowed)** — **Spoken-template length validation is unreachable.**
  `AdminActivity.kt:741` and `:2262` can never fire: the fields already carry
  `InputFilter.LengthFilter(MAX_SPOKEN_TEMPLATE_CHARS)` at `:671` and `:2034`.
  Keep one or the other. Two parts of the original finding are gone: the *title*
  "too long" branch no longer exists (only the filter at `:1956`), and the
  `MANUAL_TESTS` ADMIN-8 step that asked for the impossible input was removed.
- **OPEN** — **The language-free codec falls back to German.**
  `AppointmentStore.kt:51` uses `optString("title", "Termin")`. An English install
  that loads a title-less record shows and speaks "Termin", because
  `AppointmentSummary` and the list use `title` directly. Default to `""` and let
  `LanguagePack.titleFallback()`/`cleanTitle()` pick the language.
- **OPEN (refine the fix)** — **`night_calendar` is accepted through stored ids.**
  `ButtonImageCatalog.choiceFor` includes `nightChoice` (`ButtonImage.kt:144-145`),
  and `PictureId.displayableOrNull` (`PictureId.kt:36-40`), `ButtonImageStore`,
  and `ScreenVisualPolicy` all route through it, so a hand-edited default or
  appointment `imageId` can pin the evening picture all day. The fix must be
  narrow: `choiceFor` **has** to keep accepting the id, otherwise
  `PictureResolver` cannot draw the evening picture at all, and
  `ButtonImageCatalogTest.kt:107-121` deliberately pins that behaviour. Validate
  only *caregiver-chosen* ids (`ButtonImageStore.write`, the appointment
  `imageId`) against `ButtonImageCatalog.choices`.
- **OPEN** — **Stale manual step.** `MANUAL_TESTS.md:43` (TTS-2) says "Tap the
  circle"; the patient screen shows a square picture (`AGENTS.md:364-365`). TTS-1
  at `:36` already says "tap the picture".

## Checked and clean

Recorded so a later pass does not re-litigate them:

- No `apply()` anywhere in `src/main`; every settings, appointment, kiosk, and
  speech write uses `commit()` and restores the previous value on failure.
- No `INTERNET` permission, no analytics, no remote calls.
- Every app dialog goes through `DividerAlertDialogBuilder`; no bare
  `AlertDialog.Builder` outside `DialogChrome.kt`.
- No hardcoded hex in Kotlin; `PaletteContrastTest` reads the real `colors.xml`.
- Patient-screen picture resolution, the evening rule, the TTS init timeout and
  runtime-failure dialogs, the 500 ms sentence pause, stale-utterance handling,
  and the `AppointmentStore` fail-safe write guard all match their invariants.
- `PictureImporter`/`CustomPictureStore` have no double recycle (`square()`
  always allocates), and the orphan sweep correctly deletes nothing when the
  appointment list is unreadable.

## Summary

**Standards:** 13 findings — 1 MUST FIX (resolved), 3 MEDIUM, 9 NIT; 11 still
open. Three are new: picture-picker duplication, the shared
`IllegalStateException` catch, and the unbacked "outlined secondary action"
sentence. Two are resolved: unused `outlineButton`, and the `testCoverage`
allowlist (guard test in place, report honest at 0 missed lines).

**Spec:** 9 findings — 1 MUST FIX (resolved), 3 MEDIUM, 4 NIT; 7 still open. One
is new: the backup rules do not cover the imported photos the docs now promise to
exclude. Two are resolved: the inverted day press cue, and the draft discarded on
a save that cannot succeed.

Across both axes: 22 findings, 18 open, 4 resolved, 4 new. **Both MUST FIX items
are done.** No fix dropped a finding: the coverage allowlist gained a guard test
and the honest 100 %, and the draft-loss fix split an exception type rather than
deleting the branch.

Two items need their *fix* corrected rather than dropped: the palette test should
derive its picture set from `colors.xml`, not from `ButtonImageCatalog`, and the
`night_calendar` item must keep resolution working while restricting only
caregiver-chosen ids.

Suggested order: the backup rule files (two lines, and the doc already promises
it), then the `AdminActivity` extraction, then the TTS setup dialog on the
caregiver screen.
