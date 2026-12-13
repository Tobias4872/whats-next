package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.time.LocalDate

private const val TAG = "WhatsNext"

class AdminActivity : Activity() {

    private lateinit var store: AppointmentStore
    private lateinit var list: LinearLayout
    private lateinit var newAppointmentButton: Button
    private lateinit var settingsScreen: View
    private lateinit var appointmentsScreen: View
    private lateinit var spokenScreen: View
    private lateinit var appointmentsScroll: ScrollView
    private var displayRow: SettingsRow? = null
    private var speechRow: SettingsRow? = null
    private var languageRow: SettingsRow? = null
    private var spokenTextRow: SettingsRow? = null
    private var buttonImageRow: SettingsRow? = null
    private var appointmentRow: SettingsRow? = null
    private lateinit var pack: LanguagePack
    private lateinit var templates: SpokenTemplates
    private val templateFields = mutableMapOf<SpokenTemplateKey, EditText>()

    /**
     * Own engine for the caregiver screen, used only to hear a draft sentence.
     * Created for the whole session because the speaker icon lives inside a
     * dialog that can be reopened many times.
     */
    private var tts: TtsController? = null
    private var pendingSpeech: String? = null

    /** The system picture picker round trip; the dialog it came from owns the rest. */
    private lateinit var picturePicker: PicturePickerLauncher

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageResolver.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pack = AppLanguageResolver.pack(this)
        templates = SpokenTemplateStore.sanitized(this, pack.language)
        store = AppointmentStore(this)
        picturePicker = PicturePickerLauncher(this) { toast(it) }
        tts = TtsController(this, pack) { ready ->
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
        renderLanguageSummary()
        renderSpokenTextSummary()
    }

    override fun onDestroy() {
        pendingSpeech = null
        if (this::picturePicker.isInitialized) picturePicker.clear()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (appointmentsScreen.visibility == View.VISIBLE) {
            showSettings()
        } else if (spokenScreen.visibility == View.VISIBLE) {
            showSettings()
        } else {
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (this::picturePicker.isInitialized) {
            picturePicker.onActivityResult(requestCode, resultCode, data)
        }
    }

    /** Hands a dialog's "add photo" action to the shared picker round trip. */
    private fun requestPicture(onPicked: (String) -> Unit) {
        picturePicker.launch(onPicked)
    }

    /**
     * Collects photos that neither an appointment nor the default setting
     * references. Called after every successful write and on the list refresh;
     * an unreadable appointment list deletes nothing.
     */
    private fun cleanupPictures() {
        cleanupPictures(store.load())
    }

    private fun cleanupPictures(result: AppointmentLoadResult) {
        val appointments = when (result) {
            is AppointmentLoadResult.Success -> result.appointments
            AppointmentLoadResult.Empty -> emptyList()
            is AppointmentLoadResult.Failed -> null
        }
        CustomPictureStore.deleteUnreferenced(this, appointments, ButtonImageStore.read(this))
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

    private fun buildUi(): View {
        val container = FrameLayout(this)
        settingsScreen = buildSettingsScreen()
        appointmentsScreen = buildAppointmentsScreen()
        spokenScreen = buildSpokenTextScreen()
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
        container.addView(
            spokenScreen,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )
        appointmentsScreen.visibility = View.GONE
        spokenScreen.visibility = View.GONE
        return container
    }

    private fun buildSettingsScreen(): View {
        val scroll = ScrollView(this)
        val root = screenRoot()
        scroll.addView(root)

        root.addView(adminBreadcrumb(AdminPage.SETTINGS))

        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dimen(R.dimen.space_s) }
        }
        root.addView(list)

        displayRow = addSettingsRow(list, getString(R.string.settings_display)) {
            showDisplayDialog()
        }
        speechRow = addSettingsRow(list, getString(R.string.voice_title)) {
            showSpeechDialog()
        }
        languageRow = addSettingsRow(list, getString(R.string.settings_language)) {
            openLanguageDialog()
        }
        spokenTextRow = addSettingsRow(list, getString(R.string.spoken_text_title)) {
            showSpokenText()
        }
        buttonImageRow = addSettingsRow(list, getString(R.string.button_image)) {
            showButtonImageDialog()
        }
        appointmentRow = addSettingsRow(list, getString(R.string.settings_appointments)) {
            showAppointments()
        }

        addKioskControls(root)
        return scroll
    }

    /**
     * One tappable settings entry: a bold label, a muted current value and a
     * chevron. The whole row is the touch target and the accessibility node, so
     * the summary is repeated in its content description.
     */
    private fun addSettingsRow(
        parent: LinearLayout,
        label: CharSequence,
        onClick: () -> Unit
    ): SettingsRow {
        if (parent.childCount > 0) parent.addView(divider())
        val row = settingsRow(label, onClick)
        parent.addView(row.root)
        return row
    }

    private fun settingsRow(label: CharSequence, onClick: () -> Unit): SettingsRow {
        val summary = TextView(this).apply {
            textSize = 16f
            setTextColor(getColor(R.color.day_muted))
            setPadding(0, dimen(R.dimen.space_xs), 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val texts = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@AdminActivity).apply {
                text = label
                textSize = 20f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(getColor(R.color.day_foreground))
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })
            addView(summary)
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dimen(R.dimen.settings_row_min_height)
            setPadding(0, dimen(R.dimen.space_m), 0, dimen(R.dimen.space_m))
            isClickable = true
            isFocusable = true
            background = rowBackground()
            contentDescription = label
        }
        row.addView(texts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(TextView(this).apply {
            text = "›"
            textSize = 28f
            setTextColor(getColor(R.color.day_muted))
            setPadding(dimen(R.dimen.space_s), 0, 0, 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        row.setOnClickListener { onClick() }
        return SettingsRow(row, summary, label)
    }

    private data class BreadcrumbItem(
        val label: String,
        val description: String?,
        val current: Boolean,
        val onClick: (() -> Unit)?
    )

    /**
     * Breadcrumb header for one caregiver page. Ancestors are links, the last
     * crumb is the current page, and "Hauptbildschirm" leaves the caregiver
     * activity entirely.
     */
    private fun adminBreadcrumb(page: AdminPage): View {
        val trail = AdminBreadcrumb.trail(page)
        val goHome: () -> Unit = { finish() }
        val goSettings: () -> Unit = { showSettings() }
        val items = trail.mapIndexed { index, crumb ->
            val current = index == trail.lastIndex
            val onClick: (() -> Unit)? = if (current) {
                null
            } else {
                when (crumb) {
                    AdminCrumb.HOME -> goHome
                    AdminCrumb.SETTINGS -> goSettings
                    AdminCrumb.APPOINTMENTS, AdminCrumb.SPOKEN_TEXT -> null
                }
            }
            BreadcrumbItem(
                label = when (crumb) {
                    AdminCrumb.HOME -> getString(R.string.breadcrumb_home)
                    AdminCrumb.SETTINGS -> getString(R.string.settings_title)
                    AdminCrumb.APPOINTMENTS -> getString(R.string.settings_appointments)
                    AdminCrumb.SPOKEN_TEXT -> getString(R.string.spoken_text_title)
                },
                description = if (crumb == AdminCrumb.HOME) {
                    getString(R.string.breadcrumb_home_description)
                } else {
                    null
                },
                current = current,
                onClick = onClick
            )
        }
        return breadcrumb(items)
    }

    private fun breadcrumb(items: List<BreadcrumbItem>): View {
        require(items.isNotEmpty()) { "A breadcrumb needs at least one item" }
        require(items.last().current) { "The last crumb must be the current page" }
        require(items.last().onClick == null) { "The current crumb is not clickable" }
        require(items.dropLast(1).all { it.onClick != null }) {
            "Breadcrumb ancestors must be clickable"
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isBaselineAligned = false
        }

        items.forEachIndexed { index, item ->
            if (index > 0) row.addView(breadcrumbSeparator())

            val crumbView = TextView(this).apply {
                text = item.label
                textSize = 18f
                setTextColor(
                    getColor(
                        if (item.current) R.color.day_foreground else R.color.accent
                    )
                )
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dimen(R.dimen.breadcrumb_min_height)
                setPadding(
                    dimen(R.dimen.space_s),
                    0,
                    dimen(R.dimen.space_s),
                    0
                )
                if (item.current) {
                    setTypeface(typeface, Typeface.BOLD)
                    isClickable = false
                    isFocusable = false
                } else {
                    // Underline ancestors so links read apart from the bold current page.
                    paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                    isClickable = true
                    isFocusable = true
                    background = selectableBackground()
                    item.description?.let { contentDescription = it }
                    setOnClickListener { item.onClick?.invoke() }
                }
                if (index == 0) {
                    setCompoundDrawablesWithIntrinsicBounds(R.drawable.ic_back, 0, 0, 0)
                    compoundDrawablePadding = dimen(R.dimen.space_s)
                    setPadding(0, 0, dimen(R.dimen.space_s), 0)
                }
            }
            row.addView(crumbView)
        }

        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dimen(R.dimen.space_s) }
            addView(
                row,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun breadcrumbSeparator(): TextView =
        TextView(this).apply {
            text = getString(R.string.breadcrumb_separator)
            textSize = 18f
            setTextColor(getColor(R.color.day_muted))
            gravity = Gravity.CENTER
            minimumHeight = dimen(R.dimen.breadcrumb_min_height)
            setPadding(dimen(R.dimen.space_xs), 0, dimen(R.dimen.space_xs), 0)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }

    private fun buildAppointmentsScreen(): View {
        val scroll = ScrollView(this)
        appointmentsScroll = scroll
        val root = screenRoot()
        scroll.addView(root)

        root.addView(adminBreadcrumb(AdminPage.APPOINTMENTS))

        newAppointmentButton = button(getString(R.string.new_appointment)) {
            appointmentDialog(null)
        }
        root.addView(newAppointmentButton)

        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)
        return scroll
    }

    private fun screenRoot(): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dimen(R.dimen.space_xl),
                dimen(R.dimen.space_l),
                dimen(R.dimen.space_xl),
                dimen(R.dimen.space_l)
            )
            setBackgroundColor(getColor(R.color.day_background))
        }

    private fun showSettings() {
        appointmentsScreen.visibility = View.GONE
        spokenScreen.visibility = View.GONE
        settingsScreen.visibility = View.VISIBLE
    }

    private fun showAppointments() {
        settingsScreen.visibility = View.GONE
        spokenScreen.visibility = View.GONE
        appointmentsScreen.visibility = View.VISIBLE
        appointmentsScroll.post { appointmentsScroll.scrollTo(0, 0) }
    }

    private fun showSpokenText() {
        settingsScreen.visibility = View.GONE
        appointmentsScreen.visibility = View.GONE
        spokenScreen.visibility = View.VISIBLE
        renderSpokenTextFields()
    }

    private fun renderLanguageSummary() {
        languageRow?.setSummary(languageLabel(AppLanguageResolver.effective(this)))
    }

    private fun languageLabel(language: AppLanguage): String = when (language) {
        AppLanguage.GERMAN -> getString(R.string.language_german)
        AppLanguage.ENGLISH -> getString(R.string.language_english)
    }

    private fun renderSpokenTextSummary() {
        val customized = SpokenTemplateKey.entries.count {
            SpokenTemplateStore.isCustomized(this, it)
        }
        val text = if (customized == 0) {
            getString(R.string.spoken_text_default)
        } else {
            getString(
                R.string.spoken_text_customized_count,
                customized,
                SpokenTemplateKey.entries.size
            )
        }
        spokenTextRow?.setSummary(text)
    }

    private fun buildSpokenTextScreen(): View {
        val scroll = ScrollView(this)
        val root = screenRoot()
        scroll.addView(root)

        root.addView(adminBreadcrumb(AdminPage.SPOKEN_TEXT))

        root.addView(TextView(this).apply {
            text = getString(R.string.spoken_text_intro)
            textSize = 18f
            setTextColor(getColor(R.color.day_muted))
            setPadding(0, dimen(R.dimen.space_s), 0, dimen(R.dimen.space_s))
        })

        root.addView(button(getString(R.string.spoken_text_save)) { saveSpokenText() })

        templateFields.clear()
        SpokenTemplateKey.entries.forEach { key ->
            root.addView(TextView(this).apply {
                text = getString(templateLabel(key))
                textSize = 18f
                setPadding(0, dimen(R.dimen.space_m), 0, dimen(R.dimen.space_xs))
            })
            val field = EditText(this).apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                minLines = 2
                gravity = Gravity.TOP
                textSize = 18f
                filters = arrayOf(
                    InputFilter.LengthFilter(AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS)
                )
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    1f
                )
            }
            templateFields[key] = field

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(field)
            row.addView(
                iconAction(
                    icon = R.drawable.ic_insert,
                    tint = getColor(R.color.accent),
                    description = getString(R.string.insert_placeholder)
                ) {
                    PlaceholderPickerDialog.show(this@AdminActivity, pack, field)
                }
            )
            row.addView(
                iconAction(
                    icon = R.drawable.ic_speaker,
                    tint = getColor(R.color.accent),
                    description = getString(R.string.listen)
                ) {
                    speakSpokenTextLine(field)
                }
            )
            root.addView(row)
        }
        return scroll
    }

    private fun templateLabel(key: SpokenTemplateKey): Int = when (key) {
        SpokenTemplateKey.SALUTATION -> R.string.template_salutation_label
        SpokenTemplateKey.DATE -> R.string.template_date_label
        SpokenTemplateKey.TIME -> R.string.template_time_label
        SpokenTemplateKey.APPOINTMENT -> R.string.template_appointment_label
        SpokenTemplateKey.NO_MORE_TODAY -> R.string.template_no_more_today_label
        SpokenTemplateKey.NO_TODAY -> R.string.template_no_today_label
        SpokenTemplateKey.UNAVAILABLE -> R.string.template_unavailable_label
    }

    private fun renderSpokenTextFields() {
        templates = SpokenTemplateStore.sanitized(this, pack.language)
        SpokenTemplateKey.entries.forEach { key ->
            templateFields[key]?.setText(templates.value(key))
        }
    }

    private fun templatesFromFields(): SpokenTemplates? {
        var next = templates
        for ((key, field) in templateFields) {
            val value = field.text.toString().trim()
            val unknown = SpokenTemplateEngine.unknownPlaceholders(value)
            if (unknown.isNotEmpty()) {
                toast(
                    getString(
                        R.string.template_invalid_placeholder,
                        unknown.joinToString(", ")
                    )
                )
                field.requestFocus()
                return null
            }
            if (value.length > AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS) {
                toast(
                    getString(
                        R.string.template_too_long,
                        AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS
                    )
                )
                field.requestFocus()
                return null
            }
            next = next.with(key, value)
        }
        if (SpokenTemplateKey.entries.all { next.value(it).isBlank() }) {
            toast(getString(R.string.template_all_empty))
            return null
        }
        return next
    }

    private fun saveSpokenText() {
        val next = templatesFromFields() ?: return
        if (SpokenTemplateStore.write(this, pack.language, next)) {
            templates = next
            renderSpokenTextSummary()
            toast(getString(R.string.template_saved))
        } else {
            toast(getString(R.string.template_save_error))
        }
    }

    /**
     * Speaks the current text of one template field, with the same example
     * values used by the caregiver preview.
     */
    private fun speakSpokenTextLine(field: EditText) {
        val text = field.text.toString().trim()
        if (text.isBlank()) {
            toast(getString(R.string.template_empty_line))
            field.requestFocus()
            return
        }
        val unknown = SpokenTemplateEngine.unknownPlaceholders(text)
        if (unknown.isNotEmpty()) {
            toast(
                getString(
                    R.string.template_invalid_placeholder,
                    unknown.joinToString(", ")
                )
            )
            field.requestFocus()
            return
        }

        val (plan, planned) = spokenPreviewPlan(this)
        speakTest(
            SpokenTemplateEngine.render(
                text,
                pack.values(plan, planned, planned.appointment.title)
            )
        )
    }

    private fun addKioskControls(root: LinearLayout) {
        when (
            KioskUiState.from(
                KioskController.isDeviceOwner(this),
                KioskController.isDisabled(this)
            )
        ) {
            KioskUiMode.HIDDEN -> Unit

            KioskUiMode.SHOW_REENABLE -> {
                root.addView(divider())
                root.addView(button(getString(R.string.kiosk_reenable)) {
                    if (!KioskController.setDisabled(this, false)) {
                        Toast.makeText(
                            this,
                            getString(R.string.kiosk_enable_error),
                            Toast.LENGTH_LONG
                        ).show()
                    } else if (KioskController.enable(this)) {
                        Toast.makeText(this, getString(R.string.kiosk_enabled), Toast.LENGTH_SHORT)
                            .show()
                        finish()
                    } else {
                        KioskController.disable(this)
                        Toast.makeText(
                            this,
                            getString(R.string.kiosk_enable_error),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                })
            }

            KioskUiMode.SHOW_END -> {
                root.addView(divider())
                root.addView(dangerButton(getString(R.string.kiosk_end)) {
                    if (KioskController.disable(this)) {
                        Toast.makeText(this, getString(R.string.kiosk_ended), Toast.LENGTH_SHORT)
                            .show()
                        finishAffinity()
                    } else {
                        Toast.makeText(
                            this,
                            getString(R.string.kiosk_end_error),
                            Toast.LENGTH_LONG
                        ).show()
                    }
                })
            }
        }
    }

    private fun renderDisplaySummary() {
        val settings = DisplaySettingsStore.read(this)
        val day = settings.dayBrightnessPercent
            ?.let {
                getString(
                    R.string.brightness_value,
                    it,
                    NightMode.brightnessWord(it, pack)
                )
            }
            ?: getString(R.string.automatic_device)
        displayRow?.setSummary(
            getString(
                R.string.display_summary_short,
                quarterHourLabel(settings.night.startMinutes),
                quarterHourLabel(settings.night.endMinutes),
                day,
                settings.nightBrightnessPercent
            )
        )
    }

    private fun renderSpeechSummary() {
        val settings = SpeechSettingsStore.read(this)
        val voice = tts?.activeVoice ?: settings.voiceName?.let { name ->
            tts?.availableVoices?.firstOrNull { it.name == name }
        }
        val voiceText = voice?.let { voiceLabel(pack, it) } ?: getString(R.string.automatic)
        speechRow?.setSummary(
            getString(
                R.string.voice_summary_short,
                voiceText,
                settings.ratePercent
            )
        )
    }

    private fun renderButtonImageSummary() {
        buttonImageRow?.setSummary(pack.buttonImageLabel(ButtonImageStore.read(this)))
    }

    private fun renderAppointmentSummary(result: AppointmentLoadResult) {
        val summary = when (result) {
            is AppointmentLoadResult.Success ->
                AppointmentSummary.text(result.appointments, pack)
            AppointmentLoadResult.Empty ->
                AppointmentSummary.text(emptyList(), pack)
            is AppointmentLoadResult.Failed ->
                getString(R.string.appointments_unreadable_short)
        }
        appointmentRow?.setSummary(summary)
    }

    private fun showButtonImageDialog() {
        ButtonImageDialog(
            activity = this,
            pack = pack,
            requestPicture = ::requestPicture,
            onSaved = {
                cleanupPictures()
                renderButtonImageSummary()
            }
        ).show()
    }

    private fun showDisplayDialog() {
        openDisplayDialog(pack) { renderDisplaySummary() }
    }

    private fun showSpeechDialog() {
        openSpeechDialog(
            controller = tts,
            templates = { templates },
            pack = pack,
            onSpeak = ::speakTest,
            onSummary = ::renderSpeechSummary
        )
    }

    private fun showAppointmentWriteError(e: Exception) {
        Log.e(TAG, "Could not persist appointment change", e)
        Toast.makeText(
            this,
            getString(R.string.appointment_write_error),
            Toast.LENGTH_LONG
        ).show()
    }

    private fun refresh() {
        list.removeAllViews()
        val result = store.load()
        cleanupPictures(result)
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
                text = getString(R.string.no_appointments)
                textSize = 20f
                setTextColor(getColor(R.color.day_muted))
                setPadding(0, dimen(R.dimen.space_s), 0, dimen(R.dimen.space_m))
            })
            return
        }

        items.forEach { appointment ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(
                    dimen(R.dimen.space_m),
                    dimen(R.dimen.space_s),
                    dimen(R.dimen.space_s),
                    dimen(R.dimen.space_s)
                )
                background = appointmentRowBackground()
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dimen(R.dimen.space_s) }
            }

            row.addView(TextView(this).apply {
                text = AppointmentLabels.scheduleLabel(appointment, pack)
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
                description = getString(R.string.edit_appointment_description)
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
                description = AppointmentLabels.exceptionDescription(appointment, pack),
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
                description = getString(R.string.delete_appointment_description)
            ) {
                confirmDelete(appointment)
            })

            list.addView(row)
        }
    }

    private fun showLoadError(reason: String) {
        Log.e(TAG, "Could not load appointments: $reason")
        list.addView(TextView(this).apply {
            text = getString(R.string.appointments_unreadable)
            textSize = 20f
            setTextColor(getColor(R.color.day_foreground))
            setPadding(0, dimen(R.dimen.space_s), 0, dimen(R.dimen.space_m))
        })
        list.addView(dangerButton(getString(R.string.reset_appointments)) {
            confirmResetCorrupt()
        })
    }

    /**
     * Confirms dropping the unreadable stored list and does it.
     *
     * The list page resets in place, so its defaults are enough. The appointment
     * editor calls this with its own title and an [afterClear] that closes it:
     * the draft must survive a failed clear, so nothing happens there unless the
     * reset actually succeeded.
     */
    private fun confirmResetCorrupt(
        titleRes: Int = R.string.reset_appointments_title,
        positiveRes: Int = R.string.delete,
        afterClear: (() -> Unit)? = null
    ) {
        DividerAlertDialogBuilder(this)
            .setTitle(titleRes)
            .setMessage(R.string.reset_appointments_message)
            .setPositiveButton(positiveRes) { _, _ ->
                var cleared = false
                try {
                    store.clear()
                    cleared = true
                    Toast.makeText(this, getString(R.string.reset_done), Toast.LENGTH_SHORT).show()
                } catch (e: AppointmentWriteException) {
                    Log.e(TAG, "Could not clear stored appointments", e)
                    Toast.makeText(
                        this,
                        getString(R.string.reset_error),
                        Toast.LENGTH_LONG
                    ).show()
                }
                if (cleared) {
                    if (afterClear != null) afterClear() else refresh()
                } else if (afterClear == null) {
                    // List page: repaint so the caregiver sees the unchanged
                    // state. The editor passes afterClear and keeps its draft by
                    // simply doing nothing here.
                    refresh()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(appointment: Appointment) {
        DividerAlertDialogBuilder(this)
            .setTitle(AppointmentLabels.deleteTitle(appointment, pack))
            .setMessage(AppointmentLabels.deleteMessage(appointment, pack))
            .setPositiveButton(R.string.delete) { _, _ ->
                try {
                    store.delete(appointment.id)
                    refresh()
                    Toast.makeText(this, getString(R.string.delete_done), Toast.LENGTH_SHORT).show()
                } catch (e: AppointmentWriteException) {
                    showAppointmentWriteError(e)
                    refresh()
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Could not delete appointment", e)
                    Toast.makeText(
                        this,
                        getString(R.string.delete_unreadable),
                        Toast.LENGTH_LONG
                    ).show()
                    refresh()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showExceptions(id: Long) {
        val appointment = store.find(id)
        if (appointment == null || appointment.recurrence == Recurrence.ONCE) {
            refresh()
            return
        }

        var exceptionsDialog: AlertDialog? = null
        val layout = dialogContent()

        if (appointment.excludedDates.isEmpty()) {
            layout.addView(TextView(this).apply {
                text = getString(R.string.no_exceptions)
                textSize = 18f
                setTextColor(getColor(R.color.day_muted))
                setPadding(0, dimen(R.dimen.space_s), 0, dimen(R.dimen.space_m))
            })
        } else {
            appointment.excludedDates.sorted().forEach { date ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dimen(R.dimen.space_s), 0, dimen(R.dimen.space_s))
                }
                row.addView(TextView(this).apply {
                    text = AppointmentLabels.dateLabel(date, pack)
                    textSize = 18f
                    setTextColor(getColor(R.color.day_foreground))
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                })
                row.addView(Button(this).apply {
                    text = getString(R.string.remove)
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
                                getString(R.string.exception_remove_error),
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                })
                layout.addView(row)
            }
        }

        exceptionsDialog = DividerAlertDialogBuilder(this)
            .setTitle(getString(R.string.exceptions_title, appointment.title))
            .setView(layout)
            .setPositiveButton(R.string.add_exception) { _, _ ->
                addExceptionDialog(id)
            }
            .setNegativeButton(R.string.close, null)
            .create()
        exceptionsDialog?.show()
    }

    private fun addExceptionDialog(id: Long) {
        val appointment = store.find(id)
        if (appointment == null || appointment.recurrence == Recurrence.ONCE) {
            refresh()
            return
        }

        val defaultDate = AppointmentSchedule.nextOccurrence(appointment, AppTime.now().toLocalDate())
            ?: appointment.start.toLocalDate()
        DatePickerDialog(
            this,
            { _, year, month, day ->
                val date = LocalDate.of(year, month + 1, day)
                try {
                    store.addException(id, date)
                    Toast.makeText(this, getString(R.string.exception_saved), Toast.LENGTH_SHORT).show()
                } catch (e: AppointmentWriteException) {
                    showAppointmentWriteError(e)
                } catch (e: IllegalStateException) {
                    Log.e(TAG, "Could not add exception", e)
                    Toast.makeText(
                        this,
                        getString(R.string.exception_conflict),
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
        AppointmentEditor(
            activity = this,
            pack = pack,
            templates = { templates },
            store = store,
            requestPicture = ::requestPicture,
            onSpeak = ::speakTest,
            onRefresh = ::refresh,
            onOfferReset = { afterClear ->
                confirmResetCorrupt(
                    titleRes = R.string.appointments_unreadable_short,
                    positiveRes = R.string.reset_appointments,
                    afterClear = afterClear
                )
            },
            onWriteError = ::showAppointmentWriteError
        ).show(existing)
    }

    /**
     * One tappable settings entry. The whole row is the touch target, and its
     * content description repeats the label plus the current value so TalkBack
     * does not read two unrelated text nodes.
     */
    private class SettingsRow(
        val root: View,
        private val summary: TextView,
        private val label: CharSequence
    ) {
        fun setSummary(text: CharSequence) {
            summary.text = text
            root.contentDescription = if (text.isBlank()) label else "$label, $text"
        }
    }
}
