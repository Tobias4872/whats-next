package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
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
import java.time.ZoneId
import java.util.Locale

private const val TAG = "WhatsNext"

/** Framework request code for the system image picker; no AndroidX needed. */
private const val REQUEST_PICTURE = 1001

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

    /** Callback for the image picker; the dialog it came from owns the rest. */
    private var pendingPicture: ((String) -> Unit)? = null
    private var importingPicture = false

    private fun recurrenceOptions(): List<Pair<Recurrence, String>> = listOf(
        Recurrence.ONCE to getString(R.string.recurrence_once),
        Recurrence.DAILY to getString(R.string.recurrence_daily),
        Recurrence.WEEKLY to getString(R.string.recurrence_weekly)
    )

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguageResolver.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pack = AppLanguageResolver.pack(this)
        templates = SpokenTemplateStore.sanitized(this, pack.language)
        store = AppointmentStore(this)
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
        pendingPicture = null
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

    /**
     * Opens the system document picker for a local image. The choice is copied
     * into the app's private storage, so no persistable URI permission is
     * needed and a moved or deleted source file cannot blank the patient screen.
     *
     * Lock-task kiosk blocks other packages: the picker cannot be launched
     * there, and silently doing nothing would look like a broken dialog.
     */
    private fun pickPicture(onPicked: (String) -> Unit) {
        if (AndroidKioskPolicy(this).isInLockTask()) {
            DividerAlertDialogBuilder(this)
                .setTitle(R.string.image_kiosk_title)
                .setMessage(R.string.image_kiosk_message)
                .setPositiveButton(R.string.close, null)
                .show()
            return
        }
        if (importingPicture) return
        pendingPicture = onPicked
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }
        try {
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_PICTURE)
        } catch (e: Exception) {
            pendingPicture = null
            Log.e(TAG, "no image picker available", e)
            toast(getString(R.string.image_picker_missing))
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PICTURE) return
        val onPicked = pendingPicture ?: return
        pendingPicture = null
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        importPicture(uri, onPicked)
    }

    /**
     * Normalising a photo out of the main thread keeps the dialog responsive on
     * an old tablet. A result that arrives after the activity is gone is simply
     * dropped; the file is then unreferenced and collected on the next refresh.
     */
    private fun importPicture(uri: Uri, onPicked: (String) -> Unit) {
        importingPicture = true
        toast(getString(R.string.image_importing))
        val appContext = applicationContext
        Thread {
            val result = try {
                contentResolver.openInputStream(uri)?.use { input ->
                    CustomPictureStore.import(appContext, input)
                } ?: PictureImportResult.Unreadable
            } catch (e: Exception) {
                Log.e(TAG, "could not read the picked image", e)
                PictureImportResult.Unreadable
            }
            runOnUiThread {
                importingPicture = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                when (result) {
                    is PictureImportResult.Success -> onPicked(result.id)
                    PictureImportResult.TooLarge -> toast(getString(R.string.image_too_large))
                    PictureImportResult.Unreadable ->
                        toast(getString(R.string.image_import_failed))
                    PictureImportResult.WriteFailed ->
                        toast(getString(R.string.image_save_error))
                }
            }
        }.start()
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

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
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
            showLanguageDialog()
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

    private fun divider(): View =
        View(this).apply {
            setBackgroundColor(getColor(R.color.day_divider))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1))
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

    private fun showLanguageDialog() {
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

    private fun confirmLanguageChange(next: AppLanguage) {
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
            setPadding(0, dp(8), 0, dp(8))
        })

        root.addView(button(getString(R.string.spoken_text_save)) { saveSpokenText() })

        templateFields.clear()
        SpokenTemplateKey.entries.forEach { key ->
            root.addView(TextView(this).apply {
                text = getString(templateLabel(key))
                textSize = 18f
                setPadding(0, dp(16), 0, dp(4))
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
                    showPlaceholderPicker(field)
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

        val (plan, planned) = previewPlan()
        speakTest(
            SpokenTemplateEngine.render(
                text,
                pack.values(plan, planned, planned.appointment.title)
            )
        )
    }

    /** Representative values for the caregiver's spoken-text previews. */
    private fun previewPlan(): Pair<AnnouncementPlan, PlannedAppointment> {
        // A non-zero minute keeps the spoken minute placeholders non-empty.
        val now = AppTime.now().toLocalDateTime()
            .withHour(18)
            .withMinute(5)
            .withSecond(0)
            .withNano(0)
        val start = now.toLocalDate().atTime(18, 5)
        val planned = PlannedAppointment(
            appointment = Appointment(
                start = start,
                title = getString(R.string.spoken_preview_title),
                durationMinutes = 60
            ),
            whenKind = AppointmentWhen.AT,
            start = start
        )
        val plan = AnnouncementPlan(
            now = now.atZone(ZoneId.systemDefault()),
            appointment = planned,
            hadAppointmentsToday = true
        )
        return plan to planned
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

    private fun button(label: String, onClick: () -> Unit): Button =
        filledButton(label, R.color.accent, R.color.accent_pressed, onClick)

    /** Destructive action (reset data, end kiosk); never green. */
    private fun dangerButton(label: String, onClick: () -> Unit): Button =
        filledButton(label, R.color.delete, R.color.delete_pressed, onClick)

    private fun filledButton(
        label: String,
        normalColor: Int,
        pressedColor: Int,
        onClick: () -> Unit
    ): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 18f
            setTextColor(getColor(R.color.button_label))
            backgroundTintList = null
            background = actionButtonBackground(
                getColor(normalColor),
                getColor(pressedColor)
            )
            minHeight = dimen(R.dimen.action_button_height)
            stateListAnimator = null
            setPadding(
                dimen(R.dimen.space_m),
                dimen(R.dimen.space_s),
                dimen(R.dimen.space_m),
                dimen(R.dimen.space_s)
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dimen(R.dimen.space_s) }
            setOnClickListener { onClick() }
        }

    private fun actionButtonBackground(
        normal: Int = getColor(R.color.accent),
        pressed: Int = getColor(R.color.accent_pressed)
    ): Drawable {
        val radius = dp(12).toFloat()

        fun rounded(color: Int): GradientDrawable = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radius
            setColor(color)
        }

        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), rounded(pressed))
            addState(intArrayOf(), rounded(normal))
        }
    }

    private fun appointmentRowBackground(): Drawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(12).toFloat()
            setColor(getColor(R.color.day_surface))
            setStroke(dp(1), getColor(R.color.day_surface_stroke))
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
        val voiceText = voice?.let { voiceLabel(it) } ?: getString(R.string.automatic)
        speechRow?.setSummary(
            getString(
                R.string.voice_summary_short,
                voiceText,
                settings.ratePercent
            )
        )
    }

    private fun voiceLabel(voice: VoiceInfo): String {
        val country = pack.voiceCountryName(voice.country, voice.language)
        return "${voice.name} — $country"
    }

    private fun speechPreview(): String {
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
        val voiceLabels = mutableListOf(getString(R.string.automatic_recommended))
        voices.forEach { voice ->
            voiceNames.add(voice.name)
            voiceLabels.add(voiceLabel(voice))
        }
        val storedIndex = voiceNames.indexOf(stored.voiceName).let { if (it >= 0) it else 0 }
        val storedVoiceMissing = stored.voiceName != null && storedIndex == 0

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            clipToPadding = false
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        content.addView(TextView(this).apply {
            text = getString(R.string.voice)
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
                text = getString(R.string.voice_missing)
                textSize = 16f
                setTextColor(getColor(R.color.warning))
                setPadding(0, dp(4), 0, 0)
            })
        } else if (voices.isEmpty()) {
            content.addView(TextView(this).apply {
                text = getString(R.string.voice_none)
                textSize = 16f
                setTextColor(getColor(R.color.warning))
                setPadding(0, dp(4), 0, 0)
            })
        }

        content.addView(TextView(this).apply {
            text = getString(R.string.speed)
            textSize = 18f
            setPadding(0, dp(16), 0, dp(4))
        })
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
            ).apply { marginStart = -dp(16) }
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
                speakTest(speechPreview())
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
                    toast(getString(R.string.voice_save_error))
                }
            }
        }
        dialog.show()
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

    /**
     * Selects the default picture: a bundled picture or a caregiver's own
     * photo. The preview decodes the same source the patient screen draws, so
     * the centre crop is visible before saving.
     */
    private fun showButtonImageDialog() {
        val storedId = ButtonImageStore.read(this)
        var customId: String? = PictureResolver.resolve(this, storedId)?.id
            ?.takeIf { PictureId.customFileName(it) != null }
        val bundledIds = ButtonImageCatalog.choices.map { it.id }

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
            text = getString(R.string.selection)
            textSize = 18f
            setPadding(0, dp(8), 0, dp(4))
        })

        val imageRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        content.addView(imageRow)

        val imageSpinner = Spinner(this)
        imageRow.addView(
            imageSpinner,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )

        var ids: List<String> = emptyList()
        var rebuilding = false

        fun renderPreview() {
            val id = ids.getOrNull(imageSpinner.selectedItemPosition) ?: return
            preview.setImageBitmap(null)
            PictureBitmaps.decode(this, PictureResolver.resolve(this, id)?.source)
                ?.let(preview::setImageBitmap)
            previewLabel.text = ButtonImageCatalog.labelFor(id, pack)
        }

        fun renderSpinner() {
            ids = bundledIds + listOfNotNull(customId)
            rebuilding = true
            imageSpinner.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_spinner_item,
                ids.map { ButtonImageCatalog.labelFor(it, pack) }
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            val selected = ids.indexOf(customId)
                .takeIf { it >= 0 }
                ?: ids.indexOf(storedId).coerceAtLeast(0)
            imageSpinner.setSelection(selected)
            rebuilding = false
            renderPreview()
        }

        imageSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (rebuilding) return
                renderPreview()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        renderSpinner()

        imageRow.addView(
            iconAction(
                icon = R.drawable.ic_add_photo,
                tint = getColor(R.color.accent),
                description = getString(R.string.pick_image_description)
            ) {
                pickPicture { pickedId ->
                    customId = pickedId
                    renderSpinner()
                }
            }
        )

        val dialog = DividerAlertDialogBuilder(this)
            .setTitle(R.string.button_image_title)
            .setView(ScrollView(this).apply { addView(content) })
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel, null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val chosen = ids.getOrNull(imageSpinner.selectedItemPosition)
                    ?: ButtonImageCatalog.DEFAULT_ID
                if (ButtonImageStore.write(this, chosen)) {
                    cleanupPictures()
                    renderButtonImageSummary()
                    dialog.dismiss()
                } else {
                    toast(getString(R.string.image_save_error))
                }
            }
        }
        dialog.show()
    }

    private fun quarterHourLabel(minutes: Int): String =
        String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60)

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
            clipToPadding = false
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        fun row(label: String, action: View): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(this@AdminActivity).apply {
                    text = label
                    textSize = 18f
                    setTextColor(getColor(R.color.day_foreground))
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
        content.addView(row(getString(R.string.night_from), startButton))
        content.addView(row(getString(R.string.night_until), endButton))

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
            row(getString(R.string.day_brightness), automatic).apply {
                setPadding(0, dp(16), 0, 0)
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

        content.addView(TextView(this).apply {
            text = getString(R.string.night_brightness)
            textSize = 18f
            setTextColor(getColor(R.color.day_foreground))
            setPadding(0, dp(16), 0, 0)
        })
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
                    renderDisplaySummary()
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
    private fun styledSeekBar(): SeekBar =
        SeekBar(this).apply {
            val edge = dp(16)
            progressDrawable = getDrawable(R.drawable.seekbar_track)
            thumb = getDrawable(R.drawable.seekbar_thumb)
            progressTintList = null
            progressBackgroundTintList = null
            thumbTintList = null
            splitTrack = false
            thumbOffset = 0
            minimumHeight = dp(48)
            setPadding(edge, dp(8), edge, dp(8))
        }

    /** 10–100 % in 5 % steps; the bar itself counts steps, not percent. */
    private fun brightnessSeekBar(percent: Int): SeekBar =
        styledSeekBar().apply {
            val edge = dp(16)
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
        DividerAlertDialogBuilder(this)
            .setTitle(title)
            .setView(row)
            .setPositiveButton(R.string.apply) { _, _ ->
                onPicked(hours.value * 60 + minutesPicker.value * NightWindow.QUARTER_MINUTES)
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showAppointmentWriteError(e: Exception) {
        Log.e(TAG, "Could not persist appointment change", e)
        Toast.makeText(
            this,
            getString(R.string.appointment_write_error),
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
        val size = dimen(R.dimen.icon_action_size)
        val container = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginStart = dimen(R.dimen.space_xs)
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

    /** Bounded ripple for full-width settings rows. */
    private fun rowBackground(): Drawable? {
        val value = TypedValue()
        val resolved = theme.resolveAttribute(
            android.R.attr.selectableItemBackground,
            value,
            true
        )
        return if (resolved) getDrawable(value.resourceId) else null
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
                setPadding(0, dp(8), 0, dp(16))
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
            setPadding(0, dp(8), 0, dp(16))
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
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        if (appointment.excludedDates.isEmpty()) {
            layout.addView(TextView(this).apply {
                text = getString(R.string.no_exceptions)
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
        val default = existing?.start
            ?: AppointmentDefaults.newAppointmentStart(AppTime.now().toLocalDateTime())

        var date: LocalDate = default.toLocalDate()
        var time: LocalTime = default.toLocalTime()
        val recurrenceOptions = recurrenceOptions()
        val globalAppointmentTemplate = templates.appointment

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), dp(8))
        }

        fun addLabel(resId: Int, top: Int = 12) {
            layout.addView(TextView(this).apply {
                text = getString(resId)
                textSize = 18f
                setPadding(0, dp(top), 0, dp(4))
            })
        }

        addLabel(R.string.appointment_title_label, 0)
        val titleInput = EditText(this).apply {
            hint = getString(R.string.appointment_title_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(InputFilter.LengthFilter(AnnouncementBuilder.MAX_TITLE_CHARS))
            if (existing != null) setText(existing.title)
        }
        layout.addView(titleInput)

        fun row(label: Int, action: View): LinearLayout =
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(this@AdminActivity).apply {
                    text = getString(label)
                    textSize = 18f
                    setTextColor(getColor(R.color.day_foreground))
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                })
                addView(action)
            }

        val dateButton = Button(this).apply {
            text = AppointmentLabels.dateLabel(date, pack)
            isAllCaps = false
        }
        layout.addView(row(R.string.appointment_date_label, dateButton).apply {
            setPadding(0, dp(8), 0, 0)
        })

        val timeButton = Button(this).apply {
            text = AppointmentLabels.timeLabel(time, pack)
            isAllCaps = false
        }
        layout.addView(row(R.string.appointment_time_label, timeButton).apply {
            setPadding(0, dp(4), 0, 0)
        })

        addLabel(R.string.duration)
        val durations = DurationChoices.forExisting(existing)
        val durationSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@AdminActivity,
                android.R.layout.simple_spinner_item,
                durations.map { getString(R.string.duration_minutes, it) }
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(DurationChoices.selectedIndex(existing))
        }
        layout.addView(durationSpinner)

        addLabel(R.string.recurrence)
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

        addLabel(R.string.spoken_sentence_label)
        val spokenRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val spokenInput = EditText(this).apply {
            hint = getString(R.string.spoken_sentence_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 2
            gravity = Gravity.TOP
            filters = arrayOf(InputFilter.LengthFilter(AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS))
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            )
            setText(existing?.spokenTemplate ?: globalAppointmentTemplate)
        }
        spokenRow.addView(spokenInput)
        spokenRow.addView(
            iconAction(
                icon = R.drawable.ic_insert,
                tint = getColor(R.color.accent),
                description = getString(R.string.insert_placeholder)
            ) {
                showPlaceholderPicker(spokenInput)
            }
        )
        spokenRow.addView(
            iconAction(
                icon = R.drawable.ic_speaker,
                tint = getColor(R.color.accent),
                description = getString(R.string.listen)
            ) {
                speakTest(
                    AnnouncementBuilder.previewSentence(
                        start = LocalDateTime.of(date, time),
                        durationMinutes = durations[durationSpinner.selectedItemPosition],
                        title = titleInput.text.toString(),
                        now = AppTime.now().toLocalDateTime(),
                        templates = templates,
                        pack = pack,
                        spokenTemplate = spokenInput.text.toString().trim()
                    )
                )
            }
        )
        layout.addView(spokenRow)

        addLabel(R.string.appointment_image)
        val defaultImageId = ButtonImageStore.read(this)
        val defaultChoice = PictureResolver.resolve(this, defaultImageId)
            ?: ButtonImageCatalog.choiceFor(ButtonImageCatalog.DEFAULT_ID)
        var imageId: String? = existing?.imageId
            ?.let { PictureResolver.resolve(this, it)?.id }
        val bundledImageIds = ButtonImageCatalog.choices.map { it.id }
        var imageIds: List<String?> = listOf(null) + bundledImageIds
        var imageLabels: List<String> = listOf(getString(R.string.appointment_image_standard)) +
            bundledImageIds.map { pack.buttonImageLabel(it) }
        var rebuildingImage = false

        val imageRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val imageThumb = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(dp(72), dp(72)).apply {
                rightMargin = dp(16)
            }
        }
        val imageSpinner = Spinner(this)

        fun renderAppointmentImage() {
            val choice = PictureResolver.resolve(this, imageId) ?: defaultChoice
            imageThumb.setImageBitmap(null)
            PictureBitmaps.decode(this, choice?.source)?.let(imageThumb::setImageBitmap)
        }

        fun rebuildImageSpinner() {
            // A custom photo and an id that is not in the bundled list (older
            // data) get one extra entry; a bundled choice must not appear twice.
            val extra = imageId?.takeIf { it !in bundledImageIds }
            imageIds = listOf(null) + bundledImageIds + listOfNotNull(extra)
            imageLabels = listOf(getString(R.string.appointment_image_standard)) +
                bundledImageIds.map { pack.buttonImageLabel(it) } +
                listOfNotNull(extra?.let { pack.buttonImageLabel(it) })
            rebuildingImage = true
            imageSpinner.adapter = ArrayAdapter(
                this,
                android.R.layout.simple_spinner_item,
                imageLabels
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            imageSpinner.setSelection(imageIds.indexOf(imageId).coerceAtLeast(0))
            rebuildingImage = false
            renderAppointmentImage()
        }

        imageSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                if (rebuildingImage) return
                imageId = imageIds.getOrNull(position)
                renderAppointmentImage()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }
        rebuildImageSpinner()

        imageRow.addView(imageThumb)
        imageRow.addView(
            imageSpinner,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        imageRow.addView(
            iconAction(
                icon = R.drawable.ic_add_photo,
                tint = getColor(R.color.accent),
                description = getString(R.string.pick_image_description)
            ) {
                pickPicture { pickedId ->
                    imageId = pickedId
                    rebuildImageSpinner()
                }
            }
        )
        layout.addView(imageRow)

        dateButton.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, day ->
                    date = LocalDate.of(year, month + 1, day)
                    dateButton.text = AppointmentLabels.dateLabel(date, pack)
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
                    timeButton.text = AppointmentLabels.timeLabel(time, pack)
                },
                time.hour,
                time.minute,
                true
            ).show()
        }

        val dialog = DividerAlertDialogBuilder(this)
            .setTitle(
                if (existing == null) {
                    R.string.new_appointment_title
                } else {
                    R.string.edit_appointment_title
                }
            )
            .setView(ScrollView(this).apply { addView(layout) })
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel) { _, _ ->
                // The draft is discarded, so repaint from storage; the refresh
                // also collects a photo that was imported into it (ADMIN-10).
                refresh()
            }
            .create()

        fun saveAndDismiss(
            name: String,
            start: LocalDateTime,
            duration: Int,
            recurrence: Recurrence,
            spokenTemplate: String?,
            imageId: String?
        ) {
            try {
                val appointment = Appointment(
                    id = existing?.id ?: 0L,
                    start = start,
                    title = name,
                    durationMinutes = duration,
                    recurrence = recurrence,
                    spokenTemplate = spokenTemplate,
                    imageId = imageId
                )
                if (existing == null) {
                    store.add(appointment)
                } else {
                    store.update(appointment)
                }
                dialog.dismiss()
                refresh()
            } catch (e: AppointmentWriteException) {
                showAppointmentWriteError(e)
            } catch (e: AppointmentUnreadableException) {
                // Retrying cannot succeed, but the draft is the caregiver's work:
                // keep the editor open and offer the only way forward. Defensive
                // in practice: SharedPreferences is cached in the process and an
                // unreadable store disables the editor, so only a corrupted value
                // reaches this.
                Log.e(TAG, "Stored appointments are unreadable; keeping the draft", e)
                toast(getString(R.string.appointment_unreadable_save))
                confirmResetCorrupt(
                    titleRes = R.string.appointments_unreadable_short,
                    positiveRes = R.string.reset_appointments,
                    afterClear = {
                        dialog.dismiss()
                        refresh()
                    }
                )
            } catch (e: IllegalStateException) {
                // A rejected mutation, not unreadable data: keep the draft and
                // never offer to delete the stored list as a "fix".
                showAppointmentWriteError(e)
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = titleInput.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(
                        this,
                        getString(R.string.title_required),
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                val spoken = spokenInput.text.toString().trim()
                if (spoken.isNotEmpty()) {
                    val unknown = SpokenTemplateEngine.unknownPlaceholders(spoken)
                    if (unknown.isNotEmpty()) {
                        Toast.makeText(
                            this,
                            getString(
                                R.string.template_invalid_placeholder,
                                unknown.joinToString(", ")
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                        return@setOnClickListener
                    }
                    if (spoken.length > AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS) {
                        Toast.makeText(
                            this,
                            getString(
                                R.string.template_too_long,
                                AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                        return@setOnClickListener
                    }
                }
                val storedSpoken = spoken
                    .takeIf { it.isNotEmpty() && it != globalAppointmentTemplate }
                val duration = durations[durationSpinner.selectedItemPosition]
                val recurrence = recurrenceOptions[recurrenceSpinner.selectedItemPosition].first
                val start = LocalDateTime.of(date, time)

                val isPastAndUnannounceable = AppointmentValidation.needsPastWarning(
                    recurrence,
                    start,
                    duration,
                    AppTime.now().toLocalDateTime()
                )
                if (isPastAndUnannounceable) {
                    DividerAlertDialogBuilder(this)
                        .setTitle(R.string.past_appointment_title)
                        .setMessage(R.string.past_appointment_message)
                        .setPositiveButton(R.string.save_anyway) { _, _ ->
                            saveAndDismiss(name, start, duration, recurrence, storedSpoken, imageId)
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                } else {
                    saveAndDismiss(name, start, duration, recurrence, storedSpoken, imageId)
                }
            }
        }

        dialog.show()
    }

    private fun showPlaceholderPicker(target: EditText) {
        val names = SpokenTemplateEngine.allPlaceholders
        val (plan, planned) = previewPlan()
        val examples = pack.values(plan, planned, planned.appointment.title)
        val adapter = object : BaseAdapter() {
            override fun getCount(): Int = names.size

            override fun getItem(position: Int): Any = names[position]

            override fun getItemId(position: Int): Long = position.toLong()

            override fun getView(
                position: Int,
                convertView: View?,
                parent: ViewGroup?
            ): View {
                val name = names[position]
                val example = getString(
                    R.string.placeholder_example,
                    examples[name].orEmpty()
                )
                val row = LinearLayout(this@AdminActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    minimumHeight = dp(48)
                    setPadding(dp(24), dp(12), dp(24), dp(12))
                    contentDescription = "$name, $example"
                }
                row.addView(TextView(this@AdminActivity).apply {
                    text = name
                    textSize = 18f
                    setTextColor(getColor(R.color.day_foreground))
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    layoutParams = LinearLayout.LayoutParams(
                        0,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                })
                row.addView(TextView(this@AdminActivity).apply {
                    text = example
                    textSize = 16f
                    setTextColor(getColor(R.color.day_muted))
                    gravity = Gravity.END
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
                return row
            }
        }

        DividerAlertDialogBuilder(this)
            .setTitle(R.string.placeholders)
            .setAdapter(adapter) { _, which ->
                val token = "$" + names[which]
                val start = target.selectionStart.coerceAtLeast(0)
                val end = target.selectionEnd.coerceAtLeast(0)
                val insertAt = minOf(start, end)
                target.text.replace(insertAt, maxOf(start, end), token)
                target.setSelection(insertAt + token.length)
                target.requestFocus()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun dimen(id: Int): Int = resources.getDimensionPixelSize(id)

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
