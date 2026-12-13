package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.content.res.ColorStateList
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import java.util.Locale

/**
 * The caregiver settings dialogs, extracted from `AdminActivity`: language,
 * voice/rate, and the night window/brightness. Each one writes only on
 * "Speichern" and keeps itself open when the durable write fails.
 */

/** Quarter hours only; the night window cannot hold any other minute. */
fun quarterHourLabel(minutes: Int): String =
    String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)

fun voiceLabel(pack: LanguagePack, voice: VoiceInfo): String {
    val country = pack.voiceCountryName(voice.country, voice.language)
    return "${voice.name} — $country"
}

fun Activity.openLanguageDialog() {
    val current = AppLanguageResolver.effective(this)
    var selected = if (current == AppLanguage.GERMAN) 0 else 1
    val options = arrayOf(
        getString(R.string.language_german),
        getString(R.string.language_english)
    )
    DividerAlertDialogBuilder(this)
        .setTitle(R.string.language_title)
        .setSingleChoiceItems(options, selected) { _, which -> selected = which }
        .setPositiveButton(R.string.save) { _, _ ->
            val next = if (selected == 0) AppLanguage.GERMAN else AppLanguage.ENGLISH
            if (next != current) confirmLanguageChange(next)
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

private fun Activity.confirmLanguageChange(next: AppLanguage) {
    DividerAlertDialogBuilder(this)
        .setTitle(R.string.language_change_title)
        .setMessage(R.string.language_change_message)
        .setPositiveButton(R.string.language_change_confirm) { _, _ ->
            if (AppLanguageStore.write(this, next)) {
                recreate()
            } else {
                toast(getString(R.string.language_save_error))
            }
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

/**
 * Voice and rate settings. The preview applies the draft settings to the local
 * controller without persisting; dismissing the dialog restores the stored
 * profile.
 */
fun Activity.openSpeechDialog(
    controller: TtsController?,
    templates: () -> SpokenTemplates,
    pack: LanguagePack,
    onSpeak: (String) -> Unit,
    onSummary: () -> Unit
) {
    if (controller == null || !controller.isReady) {
        toast(
            if (controller?.setupRequired == true) {
                getString(R.string.tts_missing)
            } else {
                getString(R.string.one_moment)
            }
        )
        return
    }

    val stored = SpeechSettingsStore.read(this)
    val voices = controller.availableVoices
    val voiceNames = mutableListOf<String?>(null)
    val voiceLabels = mutableListOf(getString(R.string.automatic_recommended))
    voices.forEach { voice ->
        voiceNames.add(voice.name)
        voiceLabels.add(voiceLabel(pack, voice))
    }
    val storedIndex = voiceNames.indexOf(stored.voiceName).let { if (it >= 0) it else 0 }
    val storedVoiceMissing = stored.voiceName != null && storedIndex == 0

    val content = dialogContent()

    content.addView(dialogLabel(R.string.voice))
    val voiceSpinner = Spinner(this).apply {
        adapter = ArrayAdapter(
            this@openSpeechDialog,
            android.R.layout.simple_spinner_item,
            voiceLabels
        ).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        setSelection(storedIndex)
    }
    content.addView(voiceSpinner)

    if (storedVoiceMissing) {
        content.addView(TextView(this).apply {
            text = getString(R.string.voice_missing)
            textSize = 16f
            setTextColor(getColor(R.color.warning))
            setPadding(0, dimen(R.dimen.space_xs), 0, 0)
        })
    } else if (voices.isEmpty()) {
        content.addView(TextView(this).apply {
            text = getString(R.string.voice_none)
            textSize = 16f
            setTextColor(getColor(R.color.warning))
            setPadding(0, dimen(R.dimen.space_xs), 0, 0)
        })
    }

    content.addView(dialogLabel(R.string.speed, dimen(R.dimen.space_m)))
    val rateRow = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        clipChildren = false
    }
    val rateBar = styledSeekBar().apply {
        max = SpeechSettings.MAX_PROGRESS
        layoutParams = LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ).apply { marginStart = -dimen(R.dimen.space_m) }
        progress = SpeechSettings.progressForRate(stored.ratePercent)
    }
    rateRow.addView(rateBar)
    rateRow.addView(
        iconAction(
            icon = R.drawable.ic_speaker,
            tint = getColor(R.color.accent),
            description = getString(R.string.listen)
        ) {
            val candidate = SpeechSettings(
                ratePercent = SpeechSettings.rateForProgress(rateBar.progress),
                voiceName = voiceNames[voiceSpinner.selectedItemPosition]
            )
            controller.updateSettings(candidate)
            onSpeak(speechPreview(pack, templates()))
        }
    )
    content.addView(rateRow)
    val rateValue = TextView(this).apply {
        text = "${stored.ratePercent} %"
        textSize = 16f
        setTextColor(getColor(R.color.day_muted))
    }
    content.addView(rateValue)
    rateBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
            rateValue.text = "${SpeechSettings.rateForProgress(value)} %"
        }

        override fun onStartTrackingTouch(bar: SeekBar) = Unit

        override fun onStopTrackingTouch(bar: SeekBar) = Unit
    })

    val dialog = DividerAlertDialogBuilder(this)
        .setTitle(R.string.voice_title)
        .setView(ScrollView(this).apply { addView(content) })
        .setPositiveButton(R.string.save, null)
        .setNegativeButton(R.string.cancel, null)
        .create()
    var saved = false

    dialog.setOnDismissListener {
        if (!saved) {
            // A preview is temporary; do not leave the controller on an
            // unsaved profile.
            controller.updateSettings(SpeechSettingsStore.read(this))
            onSummary()
        }
    }

    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val next = SpeechSettings(
                ratePercent = SpeechSettings.rateForProgress(rateBar.progress),
                voiceName = voiceNames[voiceSpinner.selectedItemPosition]
            ).sanitized()
            if (SpeechSettingsStore.write(this, next)) {
                saved = true
                controller.updateSettings(next)
                onSummary()
                dialog.dismiss()
            } else {
                toast(getString(R.string.voice_save_error))
            }
        }
    }
    dialog.show()
}

/**
 * Edits the night window and both brightness values. Nothing is written until
 * "Speichern"; a failed commit keeps the dialog open and says so, because a
 * caregiver who believes a bedtime was saved will not check again.
 */
fun Activity.openDisplayDialog(pack: LanguagePack, onSaved: () -> Unit) {
    val stored = DisplaySettingsStore.read(this)
    var startMinutes = stored.night.startMinutes
    var endMinutes = stored.night.endMinutes
    var nightBrightness = stored.nightBrightnessPercent
    var dayAutomatic = stored.dayBrightnessPercent == null
    var dayBrightness = stored.dayBrightnessPercent ?: NightMode.MAX_BRIGHTNESS_PERCENT

    val content = dialogContent()

    val startButton = Button(this).apply {
        text = quarterHourLabel(startMinutes)
    }
    val endButton = Button(this).apply {
        text = quarterHourLabel(endMinutes)
    }
    content.addView(dialogRow(R.string.night_from, startButton))
    content.addView(dialogRow(R.string.night_until, endButton))

    val hint = TextView(this).apply {
        text = getString(R.string.night_same_hint)
        setTextColor(getColor(R.color.warning))
        textSize = 16f
        visibility = View.GONE
    }
    content.addView(hint)

    val automatic = CheckBox(this).apply {
        text = getString(R.string.automatic)
        isChecked = dayAutomatic
        textSize = 18f
        setTextColor(getColor(R.color.day_foreground))
        buttonTintList = ColorStateList(
            arrayOf(
                intArrayOf(android.R.attr.state_checked),
                intArrayOf()
            ),
            intArrayOf(
                getColor(R.color.day_foreground),
                getColor(R.color.day_muted)
            )
        )
    }
    content.addView(
        dialogRow(R.string.day_brightness, automatic).apply {
            setPadding(0, dimen(R.dimen.space_m), 0, 0)
        }
    )

    val dayBar = brightnessSeekBar(dayBrightness)
    content.addView(dayBar)
    val dayValue = TextView(this).apply {
        textSize = 16f
        setTextColor(getColor(R.color.day_muted))
    }
    content.addView(dayValue)

    val dayWarning = TextView(this).apply {
        text = getString(R.string.day_too_dark)
        setTextColor(getColor(R.color.warning))
        textSize = 16f
    }
    content.addView(dayWarning)

    content.addView(dialogLabel(R.string.night_brightness, dimen(R.dimen.space_m)))
    val nightBar = brightnessSeekBar(nightBrightness)
    content.addView(nightBar)
    val nightValue = TextView(this).apply {
        textSize = 16f
        setTextColor(getColor(R.color.day_muted))
    }
    content.addView(nightValue)

    fun renderBrightness() {
        dayBar.isEnabled = !dayAutomatic
        dayBar.alpha = if (dayAutomatic) 0.4f else 1f
        dayValue.text = if (dayAutomatic) {
            getString(R.string.automatic_device_value)
        } else {
            getString(
                R.string.brightness_value,
                dayBrightness,
                NightMode.brightnessWord(dayBrightness, pack)
            )
        }
        dayWarning.visibility =
            if (!dayAutomatic && dayBrightness <= 20) View.VISIBLE else View.GONE
        nightValue.text = getString(
            R.string.brightness_value,
            nightBrightness,
            NightMode.brightnessWord(nightBrightness, pack)
        )
    }

    val dialog = DividerAlertDialogBuilder(this)
        .setTitle(R.string.display_title)
        .setView(content)
        .setPositiveButton(R.string.save, null)
        .setNegativeButton(R.string.cancel, null)
        .create()

    startButton.setOnClickListener {
        pickQuarterHour(getString(R.string.night_from), startMinutes) { picked ->
            startMinutes = picked
            startButton.text = quarterHourLabel(picked)
            hint.visibility = if (startMinutes == endMinutes) View.VISIBLE else View.GONE
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled =
                startMinutes != endMinutes
        }
    }
    endButton.setOnClickListener {
        pickQuarterHour(getString(R.string.night_until), endMinutes) { picked ->
            endMinutes = picked
            endButton.text = quarterHourLabel(picked)
            hint.visibility = if (startMinutes == endMinutes) View.VISIBLE else View.GONE
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled =
                startMinutes != endMinutes
        }
    }
    automatic.setOnCheckedChangeListener { _, checked ->
        dayAutomatic = checked
        renderBrightness()
    }
    onSeek(dayBar) {
        dayBrightness = it
        renderBrightness()
    }
    onSeek(nightBar) {
        nightBrightness = it
        renderBrightness()
    }
    renderBrightness()

    dialog.setOnShowListener {
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val window = NightWindow.of(startMinutes, endMinutes)
            if (window == null) return@setOnClickListener
            val next = DisplaySettings(
                night = window,
                nightBrightnessPercent = nightBrightness,
                dayBrightnessPercent = if (dayAutomatic) null else dayBrightness
            )
            if (DisplaySettingsStore.write(this, next)) {
                onSaved()
                dialog.dismiss()
            } else {
                toast(getString(R.string.display_save_error))
            }
        }
    }
    dialog.show()
}

/**
 * Shared slider styling for the caregiver dialogs: thick track, large
 * thumb, and a 48 dp touch height. The bar is given 16 dp horizontal
 * padding so the thumb stays inside its own bounds.
 */
private fun Activity.styledSeekBar(): SeekBar =
    SeekBar(this).apply {
        val edge = dimen(R.dimen.space_m)
        progressDrawable = getDrawable(R.drawable.seekbar_track)
        thumb = getDrawable(R.drawable.seekbar_thumb)
        progressTintList = null
        progressBackgroundTintList = null
        thumbTintList = null
        splitTrack = false
        thumbOffset = 0
        minimumHeight = dp(48)
        setPadding(edge, dimen(R.dimen.space_s), edge, dimen(R.dimen.space_s))
    }

/** 10–100 % in 5 % steps; the bar itself counts steps, not percent. */
private fun Activity.brightnessSeekBar(percent: Int): SeekBar =
    styledSeekBar().apply {
        val edge = dimen(R.dimen.space_m)
        max = (NightMode.MAX_BRIGHTNESS_PERCENT - NightMode.MIN_BRIGHTNESS_PERCENT) / 5
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            marginStart = -edge
            marginEnd = -edge
        }
        progress = (NightMode.clampBrightness(percent) - NightMode.MIN_BRIGHTNESS_PERCENT) / 5
    }

private fun Activity.onSeek(bar: SeekBar, onChange: (Int) -> Unit) {
    bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
            onChange(NightMode.MIN_BRIGHTNESS_PERCENT + value * 5)
        }

        override fun onStartTrackingTouch(bar: SeekBar) = Unit

        override fun onStopTrackingTouch(bar: SeekBar) = Unit
    })
}

/**
 * Quarter hours only. A [android.app.TimePickerDialog] offers all sixty
 * minutes, and snapping a chosen 21:28 to 21:30 behind the caregiver's back is
 * worse than showing the four values the schedule can actually hold.
 */
private fun Activity.pickQuarterHour(title: String, minutes: Int, onPicked: (Int) -> Unit) {
    val hours = NumberPicker(this).apply {
        minValue = 0
        maxValue = 23
        value = minutes / 60
    }
    val minutesPicker = NumberPicker(this).apply {
        minValue = 0
        maxValue = 3
        displayedValues = arrayOf("00", "15", "30", "45")
        value = (minutes % 60) / NightWindow.QUARTER_MINUTES
    }
    val row = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER
        setPadding(0, dimen(R.dimen.space_m), 0, dimen(R.dimen.space_m))
        addView(hours)
        addView(TextView(this@pickQuarterHour).apply {
            text = ":"
            textSize = 28f
            setPadding(dimen(R.dimen.space_s), 0, dimen(R.dimen.space_s), 0)
        })
        addView(minutesPicker)
    }
    DividerAlertDialogBuilder(this)
        .setTitle(title)
        .setView(row)
        .setPositiveButton(R.string.apply) { _, _ ->
            onPicked(hours.value * 60 + minutesPicker.value * NightWindow.QUARTER_MINUTES)
        }
        .setNegativeButton(R.string.cancel, null)
        .show()
}

private fun Activity.speechPreview(pack: LanguagePack, templates: SpokenTemplates): String {
    val now = AppTime.now().toLocalDateTime()
    val start = now.toLocalDate().atTime(18, 0)
    return AnnouncementBuilder.previewSentence(
        start = start,
        durationMinutes = 60,
        title = getString(R.string.spoken_preview_title),
        now = now,
        templates = templates,
        pack = pack
    )
}
