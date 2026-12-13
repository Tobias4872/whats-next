# Code Review — Whats Next

## Scope and verification

Reviewed `git diff 0b01315` (whole project since the first commit) plus the staged `.vscode/settings.json`. There is no `docs/agents/issue-tracker.md` or formal spec, so the Spec axis uses `AGENTS.md`, `README.md`, and `MANUAL_TESTS.md` as the requirements source.

I could not run the tests in this container: `java` is absent, `/home/node/.toolchain/jdk` does not exist, and `local.properties` points at `/home/twolff/Android/Sdk`. The review is therefore static.

## Standards

### MUST FIX

- **`testCoverage` omits a documented pure policy.** `app/build.gradle.kts:112-170` includes `AdminScreenState`, `Clock*`, and similar units, but not `ScreenVisualPolicy`. `AGENTS.md:107-110` says `testCoverage` covers the extracted policy units. Add `com/dementia/whatsnext/ScreenVisualPolicy*.class`; `AppointmentStore.class` also looks like an omission despite `AppointmentStoreTest`.

### MEDIUM

- **`AdminActivity` is a 2,237-line god activity.** It owns three screens, breadcrumbs, styling, all dialogs, persistence orchestration, and a ~340-line appointment editor. Five copies of `setPadding(dp(24), dp(8), dp(24), dp(8))` appear at `AdminActivity.kt:951, 1104, 1201, 1712, 1820`, and there are two near-identical local `row()` helpers at `:1204` and `:1840`. This is Divergent Change plus Duplicated Code; extract the dialog scaffolding and appointment editor. `AGENTS.md:185` asks activities to stay thin adapters.
- **The caregiver spacing grid is bypassed.** `AGENTS.md:303` says to use the `space_*` dimens, but dialog spacing uses raw `dp(...)` in many places (e.g. `AdminActivity.kt:951, 1201, 1436, 2175`). The five repeated `24/8` paddings should be `space_l`/`space_s`.
- **`PaletteContrastTest` keeps a hardcoded picture list.** `PaletteContrastTest.kt:48-59` lists the pictures instead of deriving them from `ButtonImageCatalog`, so a new picture is not checked unless someone adds it there. The press-cue half of this is resolved: the test now asserts that day-pressed lightens and night-pressed brightens. Deriving the list from the catalog is still open.

### NIT

- **Dead code:** `AdminActivity.kt:815` defines `outlineButton` but never calls it, while `AGENTS.md:305` expects secondary actions to use the outlined style. `AnalogClock.kt:9` is used only by its own test.
- **Unused permission:** `AndroidManifest.xml:5` requests `MODIFY_AUDIO_SETTINGS`; nothing in `src/main` modifies audio settings. Confirm and remove if unnecessary.
- **Hardcoded UI strings:** `AdminActivity.kt:903` (`"${voice.name} — $country"`), `:1023` (`"${stored.ratePercent} %"`), and the `"›"` chevron.
- **Duplicated storage scaffolding:** the stores repeat `PREFS = "whatsnext"` and the read/commit/restore-on-failure shape (`DisplaySettingsStore.kt:21-73`, `SpeechSettingsStore.kt:17-52`, `ButtonImageStore.kt:15-44`, `SpokenTemplates.kt:92-175`, `AppLanguage.kt:29-45`). A shared durable-write helper would make the invariant easier to keep.
- **Stale test inventory:** `README.md:90` says the rest of the caregiver screen is manual, and `AGENTS.md:191-209` lists only three Robolectric tests, but `LanguageChangeUiTest` is a fourth.

## Spec

### Resolved

- **Day press cue is now uniform (was MUST FIX).** Decision: “lighter on press”. `AGENTS.md`, `MANUAL_TESTS.md` and the `colors.xml` comment now state that the pressed frame is a lighter shade in both day and night, `calendar` was corrected so it is no longer the only picture that darkens, the new `cake_and_coffee` picture follows the same rule, and `PaletteContrastTest` asserts the direction for every picture.

### MUST FIX

- **A failed save can discard the caregiver’s draft.** `AdminActivity.kt:2069-2079`: `AppointmentWriteException` keeps the editor open, but `IllegalStateException` (unreadable stored data) dismisses the dialog and refreshes. `AGENTS.md:248-252` says to keep the edit dialog open on failure. Remove `dialog.dismiss()`/`refresh()` from that branch and offer the reset path separately.

### MEDIUM

- **Caregiver TTS failure is only a toast.** `AdminActivity.kt:141-142` maps `ShowSetup` to a toast, and the init callback at `:96-100` is silent when `pendingSpeech == null`; there is no setup dialog or retry. `AGENTS.md:228-233` requires a visible setup/retry path and says never to fail silently. Reuse the `MainActivity` dialog path or extract a shared helper.
- **Staged editor config is machine-specific scope creep.** `.vscode/settings.json:30` hardcodes `/usr/lib/jvm/java-17-openjdk-amd64`, contradicts the `/home/node/.toolchain` setup in `AGENTS.md`, and `.vscode/settings.json` is already listed in `.gitignore`. Unstage it, or commit a portable default and update `.gitignore`.

### NIT

- **Length validation is unreachable.** `AdminActivity.kt:565-567, 1913` apply `InputFilter.LengthFilter`, so the “too long” branches at `:636-645, 2108-2118` cannot run, and the `MANUAL_TESTS` ADMIN-8 step “enter longer than the cap” is impossible. Either rely on the filter and delete the branches, or remove the filter and keep the message.
- **Language-free codec falls back to German.** `AppointmentStore.kt:51` uses `"Termin"` for a missing title, so an English install can show/speak German. Default to `""` and let `LanguagePack.titleFallback()`/`cleanTitle()` choose the language.
- **`night_calendar` is accepted through stored ids.** `ButtonImageCatalog.choiceFor` includes it, so a hand-edited default or appointment `imageId` can show the evening picture; only the pickers exclude it. Use a selectable-only normalisation for caregiver-chosen ids.
- **Stale manual step:** `MANUAL_TESTS.md:43` says “Tap the circle”; the patient screen has a square picture (`AGENTS.md:338`).

## Summary

**Standards:** 9 findings, 1 MUST FIX — the `testCoverage` gap for `ScreenVisualPolicy`.

**Spec:** 8 findings, 1 open MUST FIX — the caregiver draft lost on an unreadable-data save. The inverted day press cue is resolved.
