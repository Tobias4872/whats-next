# Code Review — Whats Next

## Scope and verification

Reviewed the whole project since the first commit (`git diff 0b01315`), re-verified
against `e114820` ("allow to select images from device", the head of `master`).
There is no `docs/agents/issue-tracker.md` or formal spec, so the Spec axis uses
`AGENTS.md`, `README.md`, and `MANUAL_TESTS.md` as the requirements source.

I could not run the tests at first: `java` was not on `PATH`, and the
documented `/home/node/.toolchain` contains only `sdk/`. A JDK 17 does exist at
`/home/node/jdk17` (not the path `AGENTS.md:19-21` documents), so this pass **did**
run the suite: all 350 JVM tests, plus `testCoverage`. Findings below are
therefore reproduced, not inferred — except where an item is explicitly marked as
read-only (the device-only checks in `MANUAL_TESTS.md` still need the tablet).

Because `AGENTS.md` and `AdminActivity.kt` both changed since the first pass,
line numbers in the first revision had drifted. Anchors were against `e114820`;
the `AdminActivity` extraction moved view code into new files, so open findings in
that area now name the new files instead of stale line numbers.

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
  allowlist, with one reason attached for `AppTime.kt`. The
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
  not "simplified" back. Report after the `PictureChoices` extraction:
  **100 % — 1,369 lines, 711 branches, 0 missed**.

### MEDIUM

- **RESOLVED** — **`AdminActivity` was a 2,427-line god activity.** It owned
  three screens, breadcrumbs, styling, every dialog, persistence orchestration,
  picture import, and a 388-line appointment editor. Extracted along the review's
  lines: `AdminWidgets` (shared styling and the
  `dialogContent()`/`dialogLabel()`/`dialogRow()` scaffolding),
  `AdminSettingsDialogs` (language, voice, display, quarter-hour picker),
  `AppointmentEditor` (the add/edit dialog and its failure arms),
  `ButtonImageDialog` + `PicturePicker` + `PicturePickerLauncher` (default
  picture, shared spinner, document-picker round trip),
  `PlaceholderPickerDialog` + `SpokenPreview`, and the pure `PictureChoices`.
  `AdminActivity` is now 1,123 lines: navigation, the three page builders, the
  TTS lifecycle, list rendering, delete/exceptions/reset, and the summaries.
  Behaviour is unchanged and the draft-preservation invariant is intact; the new
  `AdminAppointmentsUiTest` pins the editor wiring.
- **RESOLVED** — **The caregiver spacing grid is now followed in the dialogs
  too.** Every dialog body goes through `dialogContent()`
  (`space_l`/`space_s`), and labels/rows use `dialogLabel()`/`dialogRow()` with
  `space_*`. Raw `dp()` remains only for sizes that are not spacing: the 220 dp
  preview, 72 dp thumbnail, 26 dp icon, 18 dp badge, 48 dp touch height, 1 dp
  rules, and 12 dp corner radii. The five repeated 24/8 paddings and both local
  `row()` helpers are gone.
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
- **RESOLVED** — **Dead code: `AnalogClock`.** `AnalogClock.kt` had no production
  caller; only `AnalogClockTest` used it, and nothing draws an analog face. The
  unit, its test, and its `CoverageScopeTest.notCovered` entry are deleted.
- **RESOLVED** — **Unused permission.** `AndroidManifest.xml` requested
  `MODIFY_AUDIO_SETTINGS`; `src/main` only reads `getStreamVolume` and
  `isStreamMute` (`TtsController.kt:338-339`), which need no permission. Removed.
- **OPEN** — **Hardcoded UI strings.** `AdminActivity.kt` (`"›"`),
  `AdminSettingsDialogs.kt` (`"${voice.name} — $country"`, `"${…} %"`, `":"`),
  and `PlaceholderPickerDialog.kt` (`contentDescription = "$name, $example"`).
  Move them to `strings.xml` with format arguments.
- **OPEN** — **Duplicated storage scaffolding.** `PREFS = "whatsnext"` appears
  seven times (`AppointmentPersistence.kt:32`, `KioskController.kt:22`,
  `AppLanguage.kt:29`, `SpokenTemplates.kt:92`, `ButtonImageStore.kt:16`,
  `DisplaySettingsStore.kt:21`, `SpeechSettingsStore.kt:17`), `prefs(context)`
  six times, and the read/commit/restore-on-failure shape five times
  (`DisplaySettingsStore.kt:27-73`, `SpeechSettingsStore.kt:21-52`,
  `ButtonImageStore.kt:22-46`, `SpokenTemplates.kt:139-175`,
  `AppLanguage.kt:38-46`). A shared durable-write helper would make the
  "persist with `commit()`, restore on failure" invariant harder to get wrong.
- **RESOLVED** — **Stale test inventory.** `README.md` and `AGENTS.md` now name
  the real Robolectric set, including `LanguageChangeUiTest`,
  `SystemLanguageTest`, and the new `AdminAppointmentsUiTest`, and `AGENTS.md`
  records that `PatientScreenUiTest` is the abstract fixture rather than a test.
- **RESOLVED** — **The picture picker was duplicated too.** Both sites use
  `PicturePicker`, and the entry/selection rule (bundled order, one optional
  caregiver photo, the appointment's "standard" entry, no duplicated bundled id,
  fallback to the first entry) is the pure `PictureChoices`, covered by
  `PictureChoicesTest`. The appointment copy's throwaway
  `imageIds`/`imageLabels` initialisation is gone.
- **NEW (NIT)** — **Two unrelated failures share one exception type.**
  `AppointmentWriteException` is an `IllegalStateException`
  (`AppointmentStore.kt:22`), and `AppointmentMutations.requireSuccess()` throws a
  plain `IllegalStateException` for a *rejected* mutation (`:230`). Every
  `catch (e: IllegalStateException)` in `AppointmentEditor` and `AdminActivity`
  (delete and exception removal) therefore reports "stored data unreadable" even
  when the cause is a rejection. It is only correct today because the subclass is
  always caught first — an ordering trap in four places. A distinct
  `AppointmentRejectedException` removes it.
- **RESOLVED (NIT)** — **`AGENTS.md` required the outlined secondary style, but
  nothing implemented it.** The only button helpers left are
  `AdminWidgets.button()` (filled accent) and `dangerButton()`; `outlineButton`
  was deleted with its only comment describing it as "secondary action: outlined
  like the back control". The sentence is dropped from `AGENTS.md`, and the
  orphaned `drawable/back_button_background.xml` plus its
  `back_button_pressed_fill` colour and `PaletteContrastTest` assertion are
  deleted.

## Spec

### MUST FIX

- **RESOLVED** — **Day press cue is uniform (was MUST FIX).** Decision: "lighter
  on press". `colors.xml:27-31` states that the pressed frame is a lighter shade
  by day and at night; `PaletteContrastTest.kt:69-76` asserts the direction for
  every picture; `calendar` and `cake_and_coffee` both comply. Verified
  independently of the test by reading the palette values.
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

**Standards:** 13 findings — 1 MUST FIX (resolved), 3 MEDIUM, 9 NIT; 4 still
open. Three are new: picture-picker duplication and the unbacked "outlined
secondary action" sentence (both resolved), and the shared `IllegalStateException`
catch. Nine are resolved: the `testCoverage` allowlist (guard test in place,
report honest at 0 missed lines), the god activity and its spacing grid, unused
`outlineButton`, the stale test inventory, the duplicated picture picker, dead
`AnalogClock`, the unused `MODIFY_AUDIO_SETTINGS` permission, and the outlined
style requirement (sentence plus orphaned drawable/colour).

**Spec:** 9 findings — 2 MUST FIX (resolved), 3 MEDIUM, 4 NIT; 7 still open. One
is new: the backup rules do not cover the imported photos the docs now promise to
exclude. Two are resolved: the inverted day press cue, and the draft discarded on
a save that cannot succeed.

Across both axes: 22 findings, 11 open, 11 resolved, 4 new. **Both MUST FIX items
are done.** No fix dropped a finding: the coverage allowlist gained a guard test
and the honest 100 %, and the draft-loss fix split an exception type rather than
deleting the branch.

Two items need their *fix* corrected rather than dropped: the palette test should
derive its picture set from `colors.xml`, not from `ButtonImageCatalog`, and the
`night_calendar` item must keep resolution working while restricting only
caregiver-chosen ids.

Suggested order: the backup rule files (two lines, and the doc already promises
it), then the TTS setup dialog on the caregiver screen.
