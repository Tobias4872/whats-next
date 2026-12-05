package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val TAG = "WhatsNext"

class AdminActivity : Activity() {

    private lateinit var store: AppointmentStore
    private lateinit var list: LinearLayout
    private lateinit var newAppointmentButton: Button
    private lateinit var settingsScreen: View
    private lateinit var appointmentsScreen: View
    private lateinit var appointmentsScroll: ScrollView
    private var displaySummary: TextView? = null
    private var speechSummary: TextView? = null
    private var buttonImageSummary: TextView? = null
    private var appointmentSummary: TextView? = null

    /**
     * Own engine for the caregiver screen, used only to hear a draft sentence.
     * Created for the whole session because the speaker icon lives inside a
     * dialog that can be reopened many times.
     */
    private var tts: TtsController? = null
    private var pendingSpeech: String? = null

    private val recurrenceOptions = listOf(
        Recurrence.ONCE to "Einmalig",
        Recurrence.DAILY to "Täglich",
        Recurrence.WEEKLY to "Wöchentlich"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = AppointmentStore(this)
        tts = TtsController(this) { ready ->
            runOnUiThread {
                if (ready) {
                    pendingSpeech?.let { speakNow(it) }
                    renderSpeechSummary()
                } else if (pendingSpeech != null) {
                    toast(getString(R.string.tts_missing))
                }
                pendingSpeech = null
            }
        }
        setContentView(buildUi())
        refresh()
        renderDisplaySummary()
        renderSpeechSummary()
        renderButtonImageSummary()
    }

    override fun onDestroy() {
        pendingSpeech = null
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (appointmentsScreen.visibility == View.VISIBLE) {
            showSettings()
        } else {
            finish()
        }
    }

    /**
     * Plays the draft sentence the clock would speak. Same policy as the main
     * screen, so a missing voice or muted stream is reported instead of silence.
     */
    private fun speakTest(text: String) {
        val controller = tts
        when (
            TtsTapPolicy.decideTap(
                initialized = controller != null,
                ready = controller?.isReady == true,
                setupRequired = controller?.setupRequired == true,
                audible = controller?.isOutputAudible() != false
            )
        ) {
            TapOutcome.Ignore, TapOutcome.ShowSetup -> toast(getString(R.string.tts_missing))
            TapOutcome.ShowMuted -> toast(getString(R.string.tts_silent))
            TapOutcome.WaitForReady -> {
                pendingSpeech = text
                toast(getString(R.string.one_moment))
            }

            TapOutcome.Speak -> speakNow(text)
        }
    }

    private fun speakNow(text: String) {
        tts?.speak(
            text,
            onDone = {},
            onError = { message ->
                Log.e(TAG, "Test speech failed: $message")
                runOnUiThread { toast(getString(R.string.tts_failed_message)) }
            }
        )
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun buildUi(): View {
        val container = FrameLayout(this)
        settingsScreen = buildSettingsScreen()
        appointmentsScreen = buildAppointmentsScreen()
        container.addView(
            settingsScreen,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        container.addView(
            appointmentsScreen,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        appointmentsScreen.visibility = View.GONE
        return container
    }

    private fun buildSettingsScreen(): View {
        val scroll = ScrollView(this)
        val root = screenRoot()
        scroll.addView(root)

        root.addView(header("Einstellungen"))
        root.addView(backButton("Zurück zum Hauptschirm") { finish() })

        displaySummary = TextView(this).apply {
            setTextColor(getColor(R.color.day_muted))
            textSize = 18f
            setPadding(0, dp(20), 0, 0)
            setLineSpacing(dp(4).toFloat(), 1f)
        }
        root.addView(displaySummary)
        root.addView(button("Anzeige anpassen") { showDisplayDialog() })

        speechSummary = TextView(this).apply {
            setTextColor(getColor(R.color.day_muted))
            textSize = 18f
            setPadding(0, dp(20), 0, 0)
        }
        root.addView(speechSummary)
        root.addView(button("Sprache anpassen") { showSpeechDialog() })

        buttonImageSummary = TextView(this).apply {
            setTextColor(getColor(R.color.day_muted))
            textSize = 18f
            setPadding(0, dp(20), 0, 0)
        }
        root.addView(buttonImageSummary)
        root.addView(button("Bild für die Taste") { showButtonImageDialog() })

        appointmentSummary = TextView(this).apply {
            setTextColor(getColor(R.color.day_muted))
            textSize = 18f
            setPadding(0, dp(20), 0, 0)
        }
        root.addView(appointmentSummary)
        root.addView(button("Termine bearbeiten") { showAppointments() })

        addKioskControls(root)
        return scroll
    }

    private fun buildAppointmentsScreen(): View {
        val scroll = ScrollView(this)
        appointmentsScroll = scroll
        val root = screenRoot()
        scroll.addView(root)

        root.addView(header("Einstellungen / Termine"))
        root.addView(backButton("Zurück zu Einstellungen") { showSettings() })

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)

        newAppointmentButton = button("Neuer Termin") { appointmentDialog(null) }
        root.addView(newAppointmentButton)
        return scroll
    }

    private fun screenRoot(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(32), dp(24), dp(32), dp(24))
            setBackgroundColor(getColor(R.color.day_background))
        }

    private fun header(text: String): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 30f
            setTextColor(getColor(R.color.day_foreground))
            setPadding(0, 0, 0, dp(16))
        }

    private fun showSettings() {
        appointmentsScreen.visibility = View.GONE
        settingsScreen.visibility = View.VISIBLE
    }

    private fun showAppointments() {
        settingsScreen.visibility = View.GONE
        appointmentsScreen.visibility = View.VISIBLE
        appointmentsScroll.post { appointmentsScroll.scrollTo(0, 0) }
    }

    private fun addKioskControls(root: LinearLayout) {
        when (
            KioskUiState.from(
                KioskController.isDeviceOwner(this),
                KioskController.isDisabled(this)
            )
        ) {
            KioskUiMode.HIDDEN -> Unit

            KioskUiMode.SHOW_REENABLE -> root.addView(button("Kiosk wieder aktivieren") {
                if (!KioskController.setDisabled(this, false)) {
                    Toast.makeText(
                        this,
                        "Kiosk konnte nicht aktiviert werden",
                        Toast.LENGTH_LONG
                    ).show()
                } else if (KioskController.enable(this)) {
                    Toast.makeText(this, "Kiosk aktiviert", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    KioskController.disable(this)
                    Toast.makeText(
                        this,
                        "Kiosk konnte nicht aktiviert werden",
                        Toast.LENGTH_LONG
                    ).show()
                }
            })

            KioskUiMode.SHOW_END -> root.addView(button("Kiosk beenden") {
                if (KioskController.disable(this)) {
                    Toast.makeText(this, "Kiosk beendet", Toast.LENGTH_SHORT).show()
                    finishAffinity()
                } else {
                    Toast.makeText(
                        this,
                        "Kiosk konnte nicht beendet werden. Bitte erneut versuchen.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            })
        }
    }

    private fun button(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
            setOnClickListener { onClick() }
        }

    /**
     * Outlined, left-aligned navigation control. It must not look like the
     * filled action buttons that open dialogs or switch pages.
     */
    private fun backButton(label: String, onClick: () -> Unit): Button =
        Button(this).apply {
            text = label
            textSize = 18f
            setAllCaps(false)
            setTextColor(getColor(R.color.accent))
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(20), dp(8))
            compoundDrawablePadding = dp(8)
            setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_back, 0, 0, 0)
            setBackgroundResource(R.drawable.back_button_background)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
            setOnClickListener { onClick() }
        }

    private fun renderDisplaySummary() {
        val settings = DisplaySettingsStore.read(this)
        val day = settings.dayBrightnessPercent
            ?.let { "$it % — ${NightMode.brightnessWord(it)}" }
            ?: "automatisch wie das Gerät"
        displaySummary?.text = buildString {
            append("Nachtruhe: ")
            append(quarterHourLabel(settings.night.startMinutes))
            append(" bis ")
            append(quarterHourLabel(settings.night.endMinutes))
            append('\n')
            append("Helligkeit: Tag ")
            append(day)
            append(", Nacht ")
            append(settings.nightBrightnessPercent)
            append(" % — ")
            append(NightMode.brightnessWord(settings.nightBrightnessPercent))
        }
    }

    private fun renderSpeechSummary() {
        val settings = SpeechSettingsStore.read(this)
        val voice = tts?.activeVoice ?: settings.voiceName?.let { name ->
            tts?.availableVoices?.firstOrNull { it.name == name }
        }
        val voiceText = voice?.let { voiceLabel(it) } ?: "Automatisch"
        speechSummary?.text = "Sprache: $voiceText, ${settings.ratePercent} %"
    }

    private fun voiceLabel(voice: VoiceInfo): String {
        val country = when (voice.country.uppercase()) {
            "DE" -> "Deutschland"
            "AT" -> "Österreich"
            "CH" -> "Schweiz"
            else -> voice.language
        }
        return "${voice.name} — $country"
    }

    private fun speechPreview(): String =
        "${AnnouncementBuilder.salutation()}. " +
            "Um ${AnnouncementBuilder.appointmentTime(LocalTime.of(18, 0))} " +
            "gibt es Abendessen."

    /**
     * Voice and rate settings. The preview applies the draft settings to the
     * local controller without persisting; dismissing the dialog restores the
     * stored profile.
     */
    private fun showSpeechDialog() {
        val controller = tts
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
        val voiceLabels = mutableListOf("Automatisch (empfohlen)")
        voices.forEach { voice ->
            voiceNames.add(voice.name)
            voiceLabels.add(voiceLabel(voice))
        }
        val storedIndex = voiceNames.indexOf(stored.voiceName).let { if (it >= 0) it else 0 }
        val storedVoiceMissing = stored.voiceName != null && storedIndex == 0

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        content.addView(TextView(this).apply {
            text = "Stimme"
            textSize = 18f
            setPadding(0, 0, 0, dp(4))
        })
        val voiceSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@AdminActivity,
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
                text = "Die gespeicherte Stimme ist nicht verfügbar. " +
                    "Es wird automatisch gewählt."
                textSize = 16f
                setTextColor(getColor(R.color.warning))
                setPadding(0, dp(4), 0, 0)
            })
        } else if (voices.isEmpty()) {
            content.addView(TextView(this).apply {
                text = "Noch keine Offline-Stimme gefunden. " +
                    "Bitte zuerst die Sprachausgabe einrichten."
                textSize = 16f
                setTextColor(getColor(R.color.warning))
                setPadding(0, dp(4), 0, 0)
            })
        }

        content.addView(TextView(this).apply {
            text = "Geschwindigkeit"
            textSize = 18f
            setPadding(0, dp(16), 0, dp(4))
        })
        val rateBar = SeekBar(this).apply {
            max = SpeechSettings.MAX_PROGRESS
            progress = SpeechSettings.progressForRate(stored.ratePercent)
        }
        content.addView(rateBar)
        val rateValue = TextView(this).apply {
            text = "${stored.ratePercent} %"
            textSize = 18f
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

        val preview = Button(this).apply {
            text = "Anhören"
            setOnClickListener {
                val candidate = SpeechSettings(
                    ratePercent = SpeechSettings.rateForProgress(rateBar.progress),
                    voiceName = voiceNames[voiceSpinner.selectedItemPosition]
                )
                controller.updateSettings(candidate)
                speakTest(speechPreview())
            }
        }
        content.addView(preview)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Sprache")
            .setView(ScrollView(this).apply { addView(content) })
            .setPositiveButton("Speichern", null)
            .setNegativeButton("Abbrechen", null)
            .create()
        var saved = false

        dialog.setOnDismissListener {
            if (!saved) {
                // A preview is temporary; do not leave the controller on an
                // unsaved profile.
                controller.updateSettings(SpeechSettingsStore.read(this))
                renderSpeechSummary()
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
                    renderSpeechSummary()
                    dialog.dismiss()
                } else {
                    toast("Die Spracheinstellung konnte nicht gespeichert werden. " +
                        "Bitte erneut versuchen.")
                }
            }
        }
        dialog.show()
    }

    private fun renderButtonImageSummary() {
        val id = ButtonImageStore.read(this)
        buttonImageSummary?.text = "Bild: ${ButtonImageCatalog.labelFor(id)}"
    }

    private fun renderAppointmentSummary(result: AppointmentLoadResult) {
        val summary = when (result) {
            is AppointmentLoadResult.Success ->
                AppointmentSummary.text(result.appointments)
            AppointmentLoadResult.Empty ->
                AppointmentSummary.text(emptyList())
            is AppointmentLoadResult.Failed ->
                "Termine konnten nicht gelesen werden."
        }
        appointmentSummary?.text = summary
    }

    /**
     * Select one of the bundled images or return to the default text circle.
     * The image itself is never copied or processed here; it is a fixed
     * drawable resource.
     */
    private fun showButtonImageDialog() {
        val stored = ButtonImageStore.read(this)
        val ids = mutableListOf(ButtonImageCatalog.DEFAULT_ID)
        val labels = mutableListOf(ButtonImageCatalog.DEFAULT_LABEL)
        val resIds = mutableListOf<Int?>(null)
        ButtonImageCatalog.choices.forEach { choice ->
            ids.add(choice.id)
            labels.add(choice.label)
            resIds.add(choice.resId)
        }
        val selectedIndex = ids.indexOf(stored).let { if (it >= 0) it else 0 }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        val preview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(dp(220), dp(220)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        content.addView(preview)

        val previewLabel = TextView(this).apply {
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, dp(12))
            setTextColor(getColor(R.color.day_muted))
        }
        content.addView(previewLabel)

        content.addView(TextView(this).apply {
            text = "Auswahl"
            textSize = 18f
            setPadding(0, dp(8), 0, dp(4))
        })
        val imageSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@AdminActivity,
                android.R.layout.simple_spinner_item,
                labels
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(selectedIndex)
        }
        content.addView(imageSpinner)

        fun renderPreview() {
            val index = imageSpinner.selectedItemPosition
            val resId = resIds[index]
            if (resId == null) {
                preview.visibility = View.GONE
            } else {
                preview.visibility = View.VISIBLE
                preview.setImageResource(resId)
            }
            previewLabel.text = labels[index]
        }
        imageSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                renderPreview()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        renderPreview()

        val dialog = AlertDialog.Builder(this)
            .setTitle("Bild für die Taste")
            .setView(ScrollView(this).apply { addView(content) })
            .setPositiveButton("Speichern", null)
            .setNegativeButton("Abbrechen", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val imageId = ids[imageSpinner.selectedItemPosition]
                if (ButtonImageStore.write(this, imageId)) {
                    renderButtonImageSummary()
                    dialog.dismiss()
                } else {
                    toast("Das Bild konnte nicht gespeichert werden. " +
                        "Bitte erneut versuchen.")
                }
            }
        }
        dialog.show()
    }

    private fun quarterHourLabel(minutes: Int): String =
        "%02d:%02d".format(minutes / 60, minutes % 60)

    /**
     * Edits the night window and both brightness values. Nothing is written
     * until "Speichern"; a failed commit keeps the dialog open and says so,
     * because a caregiver who believes a bedtime was saved will not check again.
     */
    private fun showDisplayDialog() {
        val stored = DisplaySettingsStore.read(this)
        var startMinutes = stored.night.startMinutes
        var endMinutes = stored.night.endMinutes
        var nightBrightness = stored.nightBrightnessPercent
        var dayAutomatic = stored.dayBrightnessPercent == null
        var dayBrightness = stored.dayBrightnessPercent ?: NightMode.MAX_BRIGHTNESS_PERCENT

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        fun row(label: String, action: View): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(this@AdminActivity).apply {
                    text = label
                    textSize = 18f
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                })
                addView(action)
            }

        val startButton = Button(this).apply { text = quarterHourLabel(startMinutes) }
        val endButton = Button(this).apply { text = quarterHourLabel(endMinutes) }
        content.addView(row("Nachtruhe von", startButton))
        content.addView(row("bis", endButton))

        val hint = TextView(this).apply {
            text = "Beginn und Ende müssen verschieden sein"
            setTextColor(getColor(R.color.warning))
            textSize = 16f
            visibility = View.GONE
        }
        content.addView(hint)

        content.addView(TextView(this).apply {
            textSize = 18f
            text = "Helligkeit am Tag"
            setPadding(0, dp(16), 0, 0)
        })
        val automatic = CheckBox(this).apply {
            text = "Automatisch wie das Gerät"
            isChecked = dayAutomatic
            textSize = 18f
        }
        content.addView(automatic)

        val dayBar = seekBar(dayBrightness)
        content.addView(dayBar)
        val dayValue = TextView(this).apply {
            textSize = 18f
            setTextColor(getColor(R.color.day_muted))
        }
        content.addView(dayValue)

        val dayWarning = TextView(this).apply {
            text = "Sehr dunkel für den Tag"
            setTextColor(getColor(R.color.warning))
            textSize = 16f
        }
        content.addView(dayWarning)

        content.addView(TextView(this).apply {
            text = "Helligkeit in der Nacht"
            textSize = 18f
            setPadding(0, dp(16), 0, 0)
        })
        val nightBar = seekBar(nightBrightness)
        content.addView(nightBar)
        val nightValue = TextView(this).apply {
            textSize = 18f
            setTextColor(getColor(R.color.day_muted))
        }
        content.addView(nightValue)

        fun renderBrightness() {
            dayBar.isEnabled = !dayAutomatic
            dayValue.text = if (dayAutomatic) {
                "Automatisch wie das Gerät"
            } else {
                "$dayBrightness % — ${NightMode.brightnessWord(dayBrightness)}"
            }
            dayWarning.visibility =
                if (!dayAutomatic && dayBrightness <= 20) View.VISIBLE else View.GONE
            nightValue.text =
                "$nightBrightness % — ${NightMode.brightnessWord(nightBrightness)}"
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("Anzeige")
            .setView(content)
            .setPositiveButton("Speichern", null)
            .setNegativeButton("Abbrechen", null)
            .create()

        startButton.setOnClickListener {
            pickQuarterHour("Nachtruhe von", startMinutes) { picked ->
                startMinutes = picked
                startButton.text = quarterHourLabel(picked)
                hint.visibility = if (startMinutes == endMinutes) View.VISIBLE else View.GONE
                dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled =
                    startMinutes != endMinutes
            }
        }
        endButton.setOnClickListener {
            pickQuarterHour("Nachtruhe bis", endMinutes) { picked ->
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
                    renderDisplaySummary()
                    dialog.dismiss()
                } else {
                    toast("Einstellungen konnten nicht gespeichert werden. Bitte erneut versuchen.")
                }
            }
        }
        dialog.show()
    }

    /** 10–100 % in 5 % steps; the bar itself counts steps, not percent. */
    private fun seekBar(percent: Int): SeekBar =
        SeekBar(this).apply {
            max = (NightMode.MAX_BRIGHTNESS_PERCENT - NightMode.MIN_BRIGHTNESS_PERCENT) / 5
            progress = (NightMode.clampBrightness(percent) - NightMode.MIN_BRIGHTNESS_PERCENT) / 5
        }

    private fun onSeek(bar: SeekBar, onChange: (Int) -> Unit) {
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                onChange(NightMode.MIN_BRIGHTNESS_PERCENT + value * 5)
            }

            override fun onStartTrackingTouch(bar: SeekBar) = Unit

            override fun onStopTrackingTouch(bar: SeekBar) = Unit
        })
    }

    /**
     * Quarter hours only. A [TimePickerDialog] offers all sixty minutes, and
     * snapping a chosen 21:28 to 21:30 behind the caregiver's back is worse than
     * showing the four values the schedule can actually hold.
     */
    private fun pickQuarterHour(title: String, minutes: Int, onPicked: (Int) -> Unit) {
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
            setPadding(0, dp(16), 0, dp(16))
            addView(hours)
            addView(TextView(this@AdminActivity).apply {
                text = ":"
                textSize = 28f
                setPadding(dp(8), 0, dp(8), 0)
            })
            addView(minutesPicker)
        }
        AlertDialog.Builder(this)
            .setTitle(title)
            .setView(row)
            .setPositiveButton("Übernehmen") { _, _ ->
                onPicked(hours.value * 60 + minutesPicker.value * NightWindow.QUARTER_MINUTES)
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun showAppointmentWriteError(e: Exception) {
        Log.e(TAG, "Could not persist appointment change", e)
        Toast.makeText(
            this,
            "Die Änderung konnte nicht gespeichert werden. Bitte erneut versuchen.",
            Toast.LENGTH_LONG
        ).show()
    }

    /**
     * Square, icon-only action for an appointment row. The FrameLayout itself is
     * the touch target so a tap on the [attachCountBadge] bubble still counts.
     * A disabled action keeps its space and icon but loses the ripple and touch
     * handling.
     */
    private fun iconAction(
        icon: Int,
        tint: Int,
        description: String,
        enabled: Boolean = true,
        onClick: () -> Unit
    ): FrameLayout {
        val size = dp(56)
        val container = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginStart = dp(4)
            }
            background = if (enabled) selectableBackground() else null
            contentDescription = description
            isEnabled = enabled
            isClickable = enabled
            isFocusable = enabled
            if (enabled) setOnClickListener { onClick() }
        }
        container.addView(ImageView(this).apply {
            setImageResource(icon)
            imageTintList = ColorStateList.valueOf(tint)
            layoutParams = FrameLayout.LayoutParams(dp(26), dp(26)).apply {
                gravity = Gravity.CENTER
            }
            isClickable = false
            isFocusable = false
        })
        return container
    }

    /**
     * Count bubble in the top-right corner of an [iconAction]. Sized to stay
     * inside the 56 dp container so rows never need clipChildren=false.
     */
    private fun attachCountBadge(container: FrameLayout, badgeText: String?) {
        if (badgeText == null) return
        val badgeSize = dp(18)
        container.addView(TextView(this).apply {
            text = badgeText
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(getColor(R.color.button_label))
            includeFontPadding = false
            gravity = Gravity.CENTER
            setPadding(dp(2), 0, dp(2), 0)
            minWidth = badgeSize
            minHeight = badgeSize
            background = getDrawable(R.drawable.badge_background)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            isClickable = false
            isFocusable = false
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                badgeSize
            ).apply {
                gravity = Gravity.TOP or Gravity.END
            }
        })
    }

    private fun selectableBackground(): Drawable? {
        val value = TypedValue()
        val resolved = theme.resolveAttribute(
            android.R.attr.selectableItemBackgroundBorderless,
            value,
            true
        )
        return if (resolved) getDrawable(value.resourceId) else null
    }

    private fun refresh() {
        list.removeAllViews()
        val result = store.load()
        val state = AdminScreenState.from(result)
        newAppointmentButton.isEnabled = state.canAdd
        renderAppointmentSummary(result)
        if (state.error != null) {
            showLoadError(state.error)
            return
        }
        val appointments = when (result) {
            is AppointmentLoadResult.Success -> result.appointments
            AppointmentLoadResult.Empty -> emptyList()
            is AppointmentLoadResult.Failed -> emptyList()
        }
        showAppointments(AppointmentListOrder.forDisplay(appointments))
    }

    private fun showAppointments(items: List<Appointment>) {
        if (items.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Noch keine Termine."
                textSize = 20f
                setTextColor(getColor(R.color.day_muted))
                setPadding(0, dp(8), 0, dp(16))
            })
            return
        }

        items.forEach { appointment ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(8), 0, dp(8))
            }

            row.addView(TextView(this).apply {
                text = AppointmentLabels.scheduleLabel(appointment)
                textSize = 20f
                setTextColor(getColor(R.color.day_foreground))
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
                )
            })

            row.addView(iconAction(
                icon = R.drawable.ic_edit,
                tint = getColor(R.color.accent),
                description = "Termin bearbeiten"
            ) {
                appointmentDialog(appointment)
            })

            val exceptionsAvailable = appointment.recurrence != Recurrence.ONCE
            val exceptionCount = appointment.excludedDates.size
            val exceptions = iconAction(
                icon = R.drawable.ic_calendar,
                tint = getColor(
                    if (exceptionsAvailable) R.color.day_muted else R.color.day_disabled
                ),
                description = AppointmentLabels.exceptionDescription(appointment),
                enabled = exceptionsAvailable
            ) {
                showExceptions(appointment.id)
            }
            if (exceptionsAvailable) {
                attachCountBadge(exceptions, AppointmentLabels.exceptionBadge(exceptionCount))
            }
            row.addView(exceptions)

            row.addView(iconAction(
                icon = R.drawable.ic_delete,
                tint = getColor(R.color.delete),
                description = "Termin löschen"
            ) {
                confirmDelete(appointment)
            })

            list.addView(row)
        }
    }

    private fun showLoadError(reason: String) {
        Log.e(TAG, "Could not load appointments: $reason")
        list.addView(TextView(this).apply {
            text = "Termine konnten nicht gelesen werden. " +
                "Die gespeicherten Daten wurden nicht verändert."
            textSize = 20f
            setTextColor(getColor(R.color.day_foreground))
            setPadding(0, dp(8), 0, dp(16))
        })
        list.addView(button("Termine zurücksetzen") { confirmResetCorrupt() })
    }

    private fun confirmResetCorrupt() {
        AlertDialog.Builder(this)
            .setTitle("Termine zurücksetzen?")
            .setMessage("Die unlesbaren gespeicherten Termine werden dauerhaft gelöscht.")
            .setPositiveButton("Löschen") { _, _ ->
                try {
                    store.clear()
                    Toast.makeText(this, "Termine zurückgesetzt", Toast.LENGTH_SHORT).show()
                } catch (e: AppointmentWriteException) {
                    Log.e(TAG, "Could not clear stored appointments", e)
                    Toast.makeText(
                        this,
                        "Die Termine konnten nicht zurückgesetzt werden. " +
                            "Bitte erneut versuchen.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                refresh()
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun confirmDelete(appointment: Appointment) {
        AlertDialog.Builder(this)
            .setTitle(AppointmentLabels.deleteTitle(appointment))
            .setMessage(AppointmentLabels.deleteMessage(appointment))
            .setPositiveButton("Löschen") { _, _ ->
                try {
                    store.delete(appointment.id)
                    refresh()
                    Toast.makeText(this, "Termin gelöscht", Toast.LENGTH_SHORT).show()
                } catch (e: AppointmentWriteException) {
                    showAppointmentWriteError(e)
                    refresh()
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Could not delete appointment", e)
                    Toast.makeText(
                        this,
                        "Termine konnten nicht gelesen werden; nichts wurde gelöscht.",
                        Toast.LENGTH_LONG
                    ).show()
                    refresh()
                }
            }
            .setNegativeButton("Abbrechen", null)
            .show()
    }

    private fun showExceptions(id: Long) {
        val appointment = store.find(id)
        if (appointment == null || appointment.recurrence == Recurrence.ONCE) {
            refresh()
            return
        }

        var exceptionsDialog: AlertDialog? = null
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        if (appointment.excludedDates.isEmpty()) {
            layout.addView(TextView(this).apply {
                text = "Keine Ausnahmen."
                textSize = 18f
                setTextColor(getColor(R.color.day_muted))
                setPadding(0, dp(8), 0, dp(16))
            })
        } else {
            appointment.excludedDates.sorted().forEach { date ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(8), 0, dp(8))
                }
                row.addView(TextView(this).apply {
                    text = AppointmentLabels.dateLabel(date)
                    textSize = 18f
                    setTextColor(getColor(R.color.day_foreground))
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                })
                row.addView(Button(this).apply {
                    text = "Entfernen"
                    setOnClickListener {
                        try {
                            store.removeException(id, date)
                            exceptionsDialog?.dismiss()
                            refresh()
                            showExceptions(id)
                        } catch (e: AppointmentWriteException) {
                            showAppointmentWriteError(e)
                        } catch (e: IllegalStateException) {
                            Log.e(TAG, "Could not remove exception", e)
                            Toast.makeText(
                                this@AdminActivity,
                                "Ausnahme konnte nicht entfernt werden.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                })
                layout.addView(row)
            }
        }

        exceptionsDialog = AlertDialog.Builder(this)
            .setTitle("Ausnahmen — ${appointment.title}")
            .setView(layout)
            .setPositiveButton("Ausnahme hinzufügen") { _, _ ->
                addExceptionDialog(id)
            }
            .setNegativeButton("Schließen", null)
            .create()
        exceptionsDialog?.show()
    }

    private fun addExceptionDialog(id: Long) {
        val appointment = store.find(id)
        if (appointment == null || appointment.recurrence == Recurrence.ONCE) {
            refresh()
            return
        }

        val defaultDate = AppointmentSchedule.nextOccurrence(appointment, LocalDate.now())
            ?: appointment.start.toLocalDate()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                val date = LocalDate.of(year, month + 1, day)
                try {
                    store.addException(id, date)
                    Toast.makeText(this, "Ausnahme gespeichert", Toast.LENGTH_SHORT).show()
                } catch (e: AppointmentWriteException) {
                    showAppointmentWriteError(e)
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Could not add exception", e)
                    Toast.makeText(
                        this,
                        "An diesem Tag findet der Termin nicht statt.",
                        Toast.LENGTH_LONG
                    ).show()
                }
                refresh()
                showExceptions(id)
            },
            defaultDate.year,
            defaultDate.monthValue - 1,
            defaultDate.dayOfMonth
        ).show()
    }

    private fun appointmentDialog(existing: Appointment?) {
        val default = existing?.start
            ?: AppointmentDefaults.newAppointmentStart(LocalDateTime.now())

        var date: LocalDate = default.toLocalDate()
        var time: LocalTime = default.toLocalTime()

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        val titleRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleInput = EditText(this).apply {
            // Spoken verbatim after the time phrase, e.g.
            // "Um 6 Uhr abends gibt es Abendessen."
            hint = "Was wird gesagt? z. B. gibt es Abendessen"
            inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(InputFilter.LengthFilter(AnnouncementBuilder.MAX_TITLE_CHARS))
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
            if (existing != null) setText(existing.title)
        }
        titleRow.addView(titleInput)
        layout.addView(titleRow)

        val dateButton = Button(this).apply { text = AppointmentLabels.dateLabel(date) }
        layout.addView(
            dateButton,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        )

        val timeButton = Button(this).apply { text = AppointmentLabels.timeLabel(time) }
        layout.addView(timeButton)

        layout.addView(TextView(this).apply {
            text = "Dauer"
            setPadding(0, dp(12), 0, dp(4))
        })
        val durations = DurationChoices.forExisting(existing)
        val durationSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@AdminActivity,
                android.R.layout.simple_spinner_item,
                durations.map { "$it Minuten" }
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(DurationChoices.selectedIndex(existing))
        }
        layout.addView(durationSpinner)

        layout.addView(TextView(this).apply {
            text = "Wiederholung"
            setPadding(0, dp(12), 0, dp(4))
        })
        val recurrenceSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@AdminActivity,
                android.R.layout.simple_spinner_item,
                recurrenceOptions.map { it.second }
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(
                recurrenceOptions.indexOfFirst { it.first == existing?.recurrence }
                    .coerceAtLeast(0)
            )
        }
        layout.addView(recurrenceSpinner)

        // Added last because the spoken preview needs the duration spinner;
        // visually it sits at the end of the title row.
        titleRow.addView(
            iconAction(
                icon = R.drawable.ic_speaker,
                tint = getColor(R.color.accent),
                description = "Anhören"
            ) {
                speakTest(
                    AnnouncementBuilder.previewSentence(
                        start = LocalDateTime.of(date, time),
                        durationMinutes = durations[durationSpinner.selectedItemPosition],
                        title = titleInput.text.toString(),
                        now = LocalDateTime.now()
                    )
                )
            }
        )

        dateButton.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    date = LocalDate.of(year, month + 1, day)
                    dateButton.text = AppointmentLabels.dateLabel(date)
                },
                date.year,
                date.monthValue - 1,
                date.dayOfMonth
            ).show()
        }

        timeButton.setOnClickListener {
            TimePickerDialog(
                this,
                { _, hour, minute ->
                    time = LocalTime.of(hour, minute)
                    timeButton.text = AppointmentLabels.timeLabel(time)
                },
                time.hour,
                time.minute,
                true
            ).show()
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Neuer Termin" else "Termin bearbeiten")
            // Scrollable: the form has eight rows, and a short screen would push
            // the buttons out of reach.
            .setView(ScrollView(this).apply { addView(layout) })
            .setPositiveButton("Speichern", null)
            .setNegativeButton("Abbrechen", null)
            .create()

        fun saveAndDismiss(
            name: String,
            start: LocalDateTime,
            duration: Int,
            recurrence: Recurrence
        ) {
            try {
                val appointment = Appointment(
                    id = existing?.id ?: 0L,
                    start = start,
                    title = name,
                    durationMinutes = duration,
                    recurrence = recurrence
                )
                if (existing == null) {
                    store.add(appointment)
                } else {
                    store.update(appointment)
                }
                dialog.dismiss()
                refresh()
            } catch (e: AppointmentWriteException) {
                // Keep the dialog open so the caregiver can retry without
                // re-entering the appointment.
                showAppointmentWriteError(e)
            } catch (e: IllegalStateException) {
                Log.e(TAG, "Could not save appointment", e)
                Toast.makeText(
                    this,
                    "Termine konnten nicht gelesen werden; nichts wurde gespeichert.",
                    Toast.LENGTH_LONG
                ).show()
                dialog.dismiss()
                refresh()
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = titleInput.text.toString().trim()
                if (name.isEmpty()) {
                    // The title is the spoken continuation, so an empty one would
                    // leave the sentence hanging. Keep the dialog open.
                    Toast.makeText(
                        this,
                        "Bitte eintragen, was gesagt werden soll.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                val duration = durations[durationSpinner.selectedItemPosition]
                val recurrence =
                    recurrenceOptions[recurrenceSpinner.selectedItemPosition].first
                val start = LocalDateTime.of(date, time)

                val isPastAndUnannounceable = AppointmentValidation.needsPastWarning(
                    recurrence,
                    start,
                    duration,
                    LocalDateTime.now()
                )
                if (isPastAndUnannounceable) {
                    AlertDialog.Builder(this)
                        .setTitle("Termin liegt in der Vergangenheit")
                        .setMessage("Der Termin wird nicht angesagt. Trotzdem speichern?")
                        .setPositiveButton("Trotzdem speichern") { _, _ ->
                            saveAndDismiss(name, start, duration, recurrence)
                        }
                        .setNegativeButton("Abbrechen", null)
                        .show()
                } else {
                    saveAndDismiss(name, start, duration, recurrence)
                }
            }
        }

        dialog.show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
