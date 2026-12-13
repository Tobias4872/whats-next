# Manual device tests

These are only the checks that need the real Android device (or an emulator
with Android services). JVM tests cover the logic and, through Robolectric, the
caregiver long-press entry into the admin screen and the first-run language
choice; everything else in the UI is checked here.

Do **not** duplicate pure logic here. `./gradlew test` covers announcement
wording in both languages, spoken templates and placeholders, language
resolution, appointment scheduling and mutations, exceptions, JSON parsing and
migration rules, clock text, geometry, palette contrast, touch policy, TTS
selection, speech settings, kiosk coordination, boot policy, and the picture
catalog. Add new logic checks there instead.

Record for each run:

- Date:
- Tester:
- Device / Android version:
- Build: `git rev-parse --short HEAD`
- APK: `app/build/outputs/apk/debug/app-debug.apk`

Install and watch the app log:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb logcat -s WhatsNext
```

## 1. Offline TTS

### TTS-1 — Normal speech in the chosen language
- [ ] Install a German or English offline voice in Android's text-to-speech
      settings, matching the language chosen at first launch.
- [ ] Launch the app and tap the picture.
- [ ] The full announcement is spoken in that language.
- [ ] There is a short pause of about 500 ms between sentences.
- [ ] `adb logcat -s WhatsNext` shows the selected voice with `network=false`.
- [ ] No `ERROR_NETWORK` or network fallback is logged.

### TTS-2 — Airplane mode
- [ ] Enable airplane mode; disable Wi-Fi and mobile data.
- [ ] Tap the circle.
- [ ] Speech still works with the installed offline voice.

### TTS-3 — Init failure / missing voice
- [ ] Remove the offline voice for the chosen language or disable the TTS engine.
- [ ] Launch and tap immediately, before initialization finishes.
- [ ] “Einen Moment …” disappears.
- [ ] The setup dialog appears; the loading text does not remain stuck.
- [ ] Dismiss it with “Abbrechen”; tap again; the dialog returns.
- [ ] Install/enable the voice, choose “Erneut prüfen”, and confirm speech.
- [ ] Repeat with an immediate tap on a cold launch; no stuck state.

### TTS-4 — Init timeout
This needs a TTS engine that never calls back; it is not always reproducible.
- [ ] If a hanging engine is available, launch and wait.
- [ ] After about 8 seconds the setup dialog appears and the subtitle is gone.
- [ ] The log contains `TextToSpeech init timed out`.

### TTS-5 — Repeated taps
- [ ] Tap several times quickly.
- [ ] Speech is replaced/flushed rather than overlapping.
- [ ] The subtitle matches the latest announcement.
- [ ] A flushed utterance must not raise a false error dialog.

### TTS-6 — Muted stream and runtime failure
- [ ] Set media volume to 0; tap the picture.
- [ ] A “Kein Ton” dialog appears; nothing is spoken.
- [ ] Raise the volume, choose “Erneut prüfen”; the announcement is spoken.
- [ ] With volume up, if the TTS engine can be stopped or disabled at runtime,
      tap the picture; a “Sprachausgabe fehlgeschlagen” dialog appears.
- [ ] Choose “Erneut prüfen”; the activity recreates and speech works again.

### TTS-7 — Voice and rate settings
- [ ] Wait for TTS to initialize, then open the caregiver screen and tap the
      “Stimme” / “Voice” row.
- [ ] The voice list contains “Automatisch” plus only installed offline voices
      for the chosen language.
- [ ] The speed slider has the same thicker track and large thumb as the
      display sliders.
- [ ] Select a voice and 70 % rate; tap the speaker icon to the right of the
      speed slider. The preview uses that voice and slower rate.
- [ ] Save; return to the clock and tap. The announcement uses the selected voice
      and rate; `adb logcat -s WhatsNext` reports `network=false`.
- [ ] Force-stop and relaunch; reopen the settings. The voice and rate are still
      selected.
- [ ] Select 115 % and another voice; preview and save; confirm both changes.
- [ ] Select “Automatisch”; save; speech falls back to the ranked offline voice.
- [ ] Remove or disable the selected offline voice, reopen the dialog, and save.
      A warning explains the voice is unavailable; speech falls back automatically
      and never uses a network voice.
- [ ] Preview a different rate, then cancel. The clock keeps the previously saved
      profile, not the preview.

## 2. Device-owner kiosk

Prerequisite: factory reset with no accounts, then:

```bash
adb shell dpm set-device-owner com.dementia.whatsnext/.AdminReceiver
```

### KIOSK-1 — Enable
- [ ] Launch the app; it enters lock task.
- [ ] Home does not leave the app.
- [ ] Kiosk controls appear only when the app is device owner.

### KIOSK-2 — Durable exit
- [ ] Hold the top-left corner for 3 seconds; the caregiver screen opens.
- [ ] Choose “Kiosk beenden”.
- [ ] If Whats Next is the user-selected default HOME, first change the default
      home to the stock launcher; otherwise Home will still open Whats Next,
      even though lock task is off. Record which setup was used.
- [ ] Press Home; the normal launcher appears.
- [ ] `adb shell am force-stop com.dementia.whatsnext`, then relaunch.
- [ ] Kiosk stays off; Home still shows the normal launcher.
- [ ] Reboot; the app does not auto-lock or come to the foreground via
      `BootReceiver`; Home shows the normal launcher.

### KIOSK-3 — Re-enable
- [ ] Launch the app; hold the top-left corner for 3 seconds; the caregiver
      screen opens.
- [ ] Choose “Kiosk wieder aktivieren”.
- [ ] The app returns to the main screen and lock task is active again.
- [ ] Home does not leave the app.
- [ ] Reboot; the app comes back as HOME/locked.

### KIOSK-4 — TTS retry interaction
- [ ] With kiosk disabled, trigger the TTS setup dialog and choose
      “Erneut prüfen”.
- [ ] The activity recreates; kiosk stays off.
- [ ] With kiosk enabled, the same retry keeps lock task active.

### KIOSK-5 — Non-device-owner
- [ ] On a normal install, the caregiver screen shows no kiosk controls.

## 3. Touch and caregiver access

### TOUCH-1 — Tap and swipe integration
- [ ] Quick tap outside the caregiver corner; speaks.
- [ ] Swipe horizontally and vertically outside the corner; no speech starts.
- [ ] Swipe starting in the top-left caregiver corner; no speech and no
      caregiver screen.
- [ ] Move the finger only slightly and release; it still speaks.
- [ ] After a swipe, a normal tap still speaks.

### TOUCH-2 — Caregiver long press
- [ ] Hold the top-left corner for 3 seconds; release; the caregiver screen
      opens and no speech is started.
- [ ] Hold for 2.9 seconds; release; it speaks instead.

### TOUCH-3 — Multi-touch
- [ ] Put one finger in the top-left corner and tap elsewhere with a second
      finger; it speaks and does **not** open the caregiver screen.
- [ ] Hold the first finger in the corner for 3+ seconds while tapping elsewhere
      with a second finger; release; it speaks, never opens admin.
- [ ] Lift both fingers; no unexpected caregiver screen.
- [ ] After the multi-touch gesture, a fresh single-finger 3-second hold in the
      corner still opens the caregiver screen.

## 4. Screen and lifecycle

### SCREEN-1 — Full screen and orientation
- [ ] Auto rotate is enabled; rotating the tablet switches orientation.
- [ ] Landscape: date/time on the left, picture on the right.
- [ ] Portrait: date/time at the top, picture at the bottom.
- [ ] Rotate between the two; nothing overlaps and the spoken announcement
      stays below the picture.
- [ ] The caregiver screen opens in both orientations and its dialogs fit.
- [ ] No status/navigation bars; a swipe reveals transient bars.
- [ ] Clock updates every second.
- [ ] The screen stays on while the app is open.

### SCREEN-2 — Day/night palette
- [ ] By day the picture frame is its day colour and stands out from the page.
- [ ] Set the device time to 22:00; colors and brightness switch to night.
- [ ] The picture frame switches to its night colour; the picture stays readable.
- [ ] Set it to 07:00; colors and brightness switch back.
- If changing time is restricted on the test device, note that instead.

### SCREEN-3 — HOME role
- [ ] With kiosk off and the persistent HOME role cleared, Home shows the
      normal launcher **unless** Whats Next is the user-selected default HOME.
- [ ] If Whats Next is the user-selected default HOME, Home still opens it, but
      lock task is off. Change the default home in system settings to test the
      launcher case.
- [ ] Launching Whats Next works normally.
- [ ] With kiosk on, Home returns to Whats Next.

### SCREEN-4 — Picture frame and press
- [ ] The frame reads as the picture's edge, one continuous band with no gap;
      it must not look like a glow or a halo.
- [ ] Step back or squint until the clock text stops being readable; the frame
      is still distinguishable from the background.
- [ ] Hold a finger down anywhere on the screen: the picture and frame shrink
      slightly, and the frame turns a lighter shade, by day and at night.
- [ ] Let go: the picture returns to rest and the announcement starts.
- [ ] With no relevant appointment the default calendar picture is shown, with
      no text under it.
- [ ] With a relevant appointment that has its own picture, that picture is
      shown, with no text under it.
- [ ] Let the appointment window pass; the picture returns to the default
      without a relaunch.
- [ ] After 18:00 with nothing left today, the evening calendar is shown, even
      when tomorrow has an appointment.
- [ ] After 18:00 with only a daily appointment tomorrow (e.g. breakfast), the
      tap says only “Heute ist kein weiterer Termin.”, with no tomorrow sentence.
- [ ] After 18:00 with a daily breakfast at 8:00 and a weekly or one-time
      appointment at 14:00 tomorrow, the tap announces the 14:00 one and skips
      breakfast.
- [ ] At 19:00, add an appointment later that evening; its picture is shown
      instead of the evening calendar.
- [ ] Wait past midnight: the evening calendar is replaced by the default
      picture, or by the next appointment's picture when the new day has one.

## 5. Caregiver UI

### ADMIN-1 — Caregiver settings page
- [ ] Long-press the top-left corner for 3 seconds; the caregiver screen opens
      directly on “Einstellungen”.
- [ ] No unlock dialog appears.
- [ ] The header is the breadcrumb “← Hauptbildschirm / Einstellungen”.
      “Hauptbildschirm” is an underlined link; “Einstellungen” is bold, not
      underlined, and not clickable.
- [ ] The breadcrumb is 48 dp high and scrolls with the page; it is not sticky.
- [ ] The page is a list of tappable rows, each with a bold label, a muted
      current value and a “›” chevron: “Anzeige”, “Stimme”, “Sprache”,
      “Gesprochener Text”, “Standardbild”, “Termine”.
- [ ] Each row is at least 72 dp high; the whole row is the touch target and
      TalkBack reads the label plus the current value.
- [ ] Opening a dialog shows a thin divider between its title and content.
- [ ] The “Anzeige” row summarises the night window, the day brightness and the
      night brightness on one line.
- [ ] The “Termine” row summary counts one-time, daily, and weekly appointments;
      with no appointments it says “Keine Termine”.
- [ ] With device-owner kiosk enabled, the kiosk controls appear after the
      settings rows.
- [ ] Tapping “← Hauptbildschirm” returns to the main screen without changes.

### ADMIN-2 — Appointments subpage
- [ ] Tap the “Termine” row; the breadcrumb reads “← Hauptbildschirm /
      Einstellungen / Termine”. “Termine” is bold and not underlined; the first
      two segments are underlined links.
- [ ] “Neuer Termin” is above the appointment list, directly below the
      breadcrumb; the list is below it.
- [ ] Add a one-time appointment with a short title, spoken sentence, picture,
      date, time, and duration; it appears in the list.
- [ ] An empty title is refused; the dialog stays open.
- [ ] The spoken-sentence field is prefilled with `$when $title.`; the plus icon
      to the left of the speaker inserts a token at the cursor; the speaker
      previews the draft sentence.
- [ ] Date and time are single rows: “Datum” and “Uhrzeit” on the left, the
      selected value on the right; tapping each opens the platform picker.
- [ ] The picture row shows the effective thumbnail; the “Bild” dropdown lists
      “Standardbild” plus the bundled pictures and updates the thumbnail when
      picked; the add-image icon next to the dropdown picks a device photo (see
      ADMIN-10).
- [ ] All duration choices work: 15, 30, 45, 60, 90, 120 minutes.
- [ ] Create a daily and a weekly series; both save and show the expected
      schedule label.
- [ ] Edit a one-time appointment and a series; the dialog is prefilled and the
      list updates after saving.
- [ ] Delete an appointment and a series after confirming; both disappear.
- [ ] The “Einstellungen” crumb and the hardware Back button return to settings;
      the “Termine” row summary reflects the change.
- [ ] The “Hauptbildschirm” crumb returns to the main screen from Termine.

### ADMIN-3 — Exceptions UI
- [ ] A daily/weekly row shows the active calendar icon; a one-time row shows
      the same icon in the lighter gray, disabled.
- [ ] Tapping the disabled one-time icon does nothing.
- [ ] Open an active calendar icon; an empty series shows “Keine Ausnahmen.” and
      no badge.
- [ ] Choose “Ausnahme hinzufügen”; the date picker defaults to the next
      occurrence.
- [ ] Save a valid occurrence date; the calendar icon shows the exception count
      and the date appears in the list.
- [ ] Remove the exception; the row updates.
- [ ] Choose a date that is not an occurrence; a toast explains that the
      appointment does not take place, and no exception is added.

### ADMIN-4 — Past appointment warning
- [ ] Add a one-time appointment with a past year; a warning appears.
- [ ] Cancel the warning; the add dialog remains open with the input intact.
- [ ] Correct the appointment to a future date/time; it saves without warning.
- [ ] Add a 60-minute appointment that started 5 minutes ago; no warning.
- [ ] Add a 60-minute appointment that started 20 minutes ago; warning appears.
- [ ] Choose “Trotzdem speichern”; the appointment is saved explicitly.

### ADMIN-5 — Configuration change
- [ ] Open the add dialog, type a title, change date/time/duration and recurrence.
- [ ] Change font size or display size.
- [ ] The draft survives and the caregiver screen is not recreated.
- [ ] Repeat with dark mode and, if available, a multi-window resize.

### ADMIN-6 — Night schedule and brightness
- [ ] The “Anzeige” row reads `Nachtruhe 22:00–07:00 · Tag automatisch wie das
      Gerät · Nacht 15 %`.
- [ ] Open the “Anzeige” dialog, set “Nachtruhe von” to the current quarter hour, save,
      “Zurück”: the clock switches to the night palette and dims within a
      second.
- [ ] In the dialog, “Automatisch” sits on the “Helligkeit am Tag” line, uses
      the same colour as the labels, and the day slider is disabled and visibly
      dimmed while it is ticked.
- [ ] The sliders span the full content width with no side margin, have a
      thicker track and a larger thumb, and their value text below is smaller
      than the labels.
- [ ] Reopen the screen and set the same hour for “bis”; the hint appears and
      “Speichern” is disabled.
- [ ] Set a night brightness of 40 % while it is night; the screen brightens
      immediately, without waiting for the next day.
- [ ] Untick “Automatisch”, set the day brightness to 40 %, save,
      and confirm the change after “Zurück”.
- [ ] Force-stop and relaunch; both values and the window survive.
- [ ] Clear app data; a tablet that never opened the screen still flips to night
      at 22:00 at 15 % and uses the device brightness by day.
- [ ] `adb logcat -s WhatsNext` shows `display settings DisplaySettings(…)`.

### ADMIN-7 — Default picture and per-appointment picture
- [ ] The “Standardbild” row shows `Kalender`.
- [ ] Tap the “Standardbild” row; the dialog lists the bundled pictures (“Kalender”,
      “Frühstück”, “Mittagessen”, “Abendessen”, “Kaffee und Kuchen”, “Lesen”,
      “Singen”, “Fußpflege”, “Friseur”), shows a preview for the selected
      picture, and has the add-image icon next to the dropdown.
- [ ] Save “Lesen”; return to the clock. With no relevant appointment the
      right-hand square shows the reading picture, with no text under it.
- [ ] Transparent areas of the image show the page background in both day and
      night.
- [ ] At night, the frame uses its lighter night colour.
- [ ] Press and hold the picture; the frame changes to its pressed colour, the
      picture shrinks, and releasing still speaks.
- [ ] Save “Singen”; by day the frame is dark violet `#4B3B7A` and pressed is
      `#6D57A8`. At night the frame is light violet `#A291D6` and pressed is
      `#D3C8F2`.
- [ ] Force-stop and relaunch; the selected default picture remains selected.
- [ ] Edit an appointment, choose a picture other than the default, and save.
      When that appointment is relevant, the clock shows its picture.
- [ ] Choose “Standardbild” in the appointment editor: the global default is
      used again while the appointment is relevant.
- [ ] Tap the picture anywhere: the whole-screen tap target still speaks.
- [ ] `adb logcat -s WhatsNext` shows `button image 'reading'` or
      `button image 'sing'` after the respective default save.

### ADMIN-8 — Spoken text editor
- [ ] Tap the “Gesprochener Text” row; the seven fields show the language
      defaults.
- [ ] The breadcrumb reads “← Hauptbildschirm / Einstellungen / Gesprochener
      Text”; “Einstellungen” returns to the settings page.
- [ ] The save button is at the top, directly below the intro; there is no
      global placeholder, listen, or reset button.
- [ ] Change the greeting to Hi.”; save; return to the clock and tap. The
      new greeting is spoken first.
- [ ] Edit the appointment fallback to a different sentence using `$when` and
      `$title`; tap the speaker icon next to that line. It speaks only that line
      with example values.
- [ ] Tap the plus icon next to a line; choose a placeholder; it appears at the
      cursor in that line.
- [ ] The placeholder modal shows each placeholder’s example right-aligned in
      a lighter colour, e.g. “weekday” with “(z.B. …)”.
- [ ] Enter an unknown placeholder such as `$foo`; saving is refused with a
      visible message and the screen stays open.
- [ ] Tap the speaker icon on a line with an unknown placeholder; a warning is
      shown instead of speech.
- [ ] Enter a sentence longer than the cap; saving is refused.
- [ ] Save, force-stop, relaunch; the edited sentences survive.
- [ ] Change the language; uncustomized fields follow the new language, while
      customized fields remain in the old language.

### ADMIN-9 — Custom appointment sentence
- [ ] Edit an appointment’s spoken sentence to `$when gibt es Abendessen.`
      (German) or `$when dinner is served.` (English); save.
- [ ] Tap the clock when that appointment is relevant; the custom sentence is
      spoken, not the default wrapper.
- [ ] Write a complete sentence without `$when`; the time is omitted as written.
- [ ] Leave the spoken sentence at the default `$when $title.`; the appointment
      keeps following the global default after a global template change.

### ADMIN-10 — Caregiver photos from the device
- [ ] In the “Standardbild” dialog, tap the add-image icon next to the dropdown;
      the system document picker opens (no storage permission prompt).
- [ ] Pick a portrait photo. The preview shows the centre-cropped square, the
      dropdown gains “Eigenes Bild”, and saving shows that photo on the clock.
- [ ] The photo is upright, not sideways; its frame uses the shared slate
      day/night colours and the pressed frame is visibly lighter.
- [ ] Replace the default with a bundled picture; the old file is gone:
      `adb shell ls /data/data/com.dementia.whatsnext/files/pictures` lists only
      files still referenced by the default or an appointment.
- [ ] Pick a photo in the appointment editor; “Eigenes Bild” appears in the
      “Bild” dropdown. The appointment shows it while relevant.
- [ ] Delete that appointment; its file disappears from `files/pictures`.
- [ ] Cancel the appointment dialog after picking a photo; the file is collected
      on the next “Termine” refresh.
- [ ] Pick a photo that is larger than 40 MB: “Das Bild ist zu groß …”, nothing is
      saved, the dialog stays open.
- [ ] Pick a HEIC photo on Android 8.0/8.1 (API 26/27): “Das Bild konnte nicht
      gelesen werden …”. On Android 9+ the same file imports.
- [ ] With kiosk active (device owner), tapping the add-image icon shows the
      “Kiosk aktiv” dialog and does not leave the app.
- [ ] Tap the picture on the clock: the whole-screen tap target still speaks.
- [ ] Force-stop and relaunch; the imported default is still shown.
- [ ] `adb logcat -s WhatsNext` has no decode errors for the imported photo.
- [ ] Clear app data; the imported photos are gone with the appointments, and the
      clock falls back to the bundled calendar.

## 6. Upgrade / data-loss check

### DATA-1 — Pre-duration schema
Only if an old pre-`duration` APK is available:
- [ ] Install the old APK and add an appointment.
- [ ] Install the new APK with `adb install -r`.
- [ ] Open “Einstellungen” → “Termine”.

Expected:
- [ ] The app reports unreadable stored appointments and does not overwrite
      them.
- [ ] “Neuer Termin” is disabled while the data is unreadable.
- [ ] Tapping the clock speaks the date/time and says the appointments cannot be
      read; it must not say “Heute ist kein Termin.”
- [ ] “Termine zurücksetzen” asks for confirmation before clearing.
- [ ] After a confirmed reset, new appointments can be added again.

### DATA-2 — Pre-recurrence schema
Only if an APK with required `duration` but without recurrence is available:
- [ ] Install the older APK and add a one-time appointment.
- [ ] Install the new APK with `adb install -r`.
- [ ] Open “Einstellungen” → “Termine”; the appointment is readable
      with its original date and time.
- [ ] Add a daily and a weekly series; both save and appear in the list.
- [ ] No existing appointment was changed or lost.

### DATA-3 — Pre-template schema
Only if an APK before spoken templates is available:
- [ ] Install the older APK and add an appointment titled `gibt es Abendessen`.
- [ ] Install the new APK with `adb install -r`.
- [ ] The title is unchanged and the appointment is readable.
- [ ] Tapping the clock still speaks the old-style sentence
      “Um … gibt es Abendessen.”
- [ ] Editing the appointment prefills the spoken sentence with `$when $title.`;
      saving without changes keeps the default behaviour.
- [ ] No existing appointment was lost or rewritten.

### DATA-4 — Write failure (emulator with adb root)
Needs a `google_apis` image so `adb root` works. Restore permissions afterwards.
- [ ] Add an appointment so `shared_prefs/whatsnext.xml` exists.
- [ ] `adb root`
- [ ] Make the prefs directory read-only, e.g.
      `adb shell chmod 500 /data/data/com.dementia.whatsnext/shared_prefs`
- [ ] Add, edit, and delete an appointment.
- [ ] Each change shows the “Die Änderung konnte nicht gespeichert werden”
      toast; the edit dialog stays open; the stored list does not change.
- [ ] Force-stop and relaunch; the failed change is not present.
- [ ] (Device owner) With kiosk enabled and the prefs directory read-only,
      choose “Kiosk beenden”; it reports failure and kiosk stays active.
- [ ] `adb shell chmod 700 /data/data/com.dementia.whatsnext/shared_prefs`
- [ ] Repeat the changes; they now save.

## Result log

| ID | Pass/fail | Notes |
|---|---|---|
|  |  |  |
|  |  |  |
|  |  |  |
