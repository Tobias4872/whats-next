package com.dementia.whatsnext

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.InputFilter
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.Toast
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

private const val TAG = "WhatsNext"

/**
 * The appointment add/edit dialog, extracted from `AdminActivity`.
 *
 * A single occurrence and a whole series use the same editor: the store's
 * `update` keeps the id, the exceptions, and clears them only when the edit
 * turns the series into a one-time appointment.
 *
 * Every failure arm keeps the draft open. A rejected mutation is not unreadable
 * data, so it never offers to reset the stored list.
 */
class AppointmentEditor(
    private val activity: Activity,
    private val pack: LanguagePack,
    private val templates: () -> SpokenTemplates,
    private val store: AppointmentStore,
    private val requestPicture: ((String) -> Unit) -> Unit,
    private val onSpeak: (String) -> Unit,
    private val onRefresh: () -> Unit,
    private val onOfferReset: (afterClear: () -> Unit) -> Unit,
    private val onWriteError: (Exception) -> Unit
) {

    private fun recurrenceOptions(): List<Pair<Recurrence, String>> = listOf(
        Recurrence.ONCE to activity.getString(R.string.recurrence_once),
        Recurrence.DAILY to activity.getString(R.string.recurrence_daily),
        Recurrence.WEEKLY to activity.getString(R.string.recurrence_weekly)
    )

    fun show(existing: Appointment?) {
        val currentTemplates = templates()
        val default = existing?.start
            ?: AppointmentDefaults.newAppointmentStart(AppTime.now().toLocalDateTime())

        var date: LocalDate = default.toLocalDate()
        var time: LocalTime = default.toLocalTime()
        val recurrenceOptions = recurrenceOptions()
        val globalAppointmentTemplate = currentTemplates.appointment

        val layout = activity.dialogContent()

        layout.addView(activity.dialogLabel(R.string.appointment_title_label))
        val titleInput = EditText(activity).apply {
            hint = activity.getString(R.string.appointment_title_hint)
            inputType = InputType.TYPE_CLASS_TEXT
            filters = arrayOf(InputFilter.LengthFilter(AnnouncementBuilder.MAX_TITLE_CHARS))
            if (existing != null) setText(existing.title)
        }
        layout.addView(titleInput)

        val dateButton = Button(activity).apply {
            text = AppointmentLabels.dateLabel(date, pack)
            isAllCaps = false
        }
        layout.addView(activity.dialogRow(R.string.appointment_date_label, dateButton).apply {
            setPadding(0, activity.dimen(R.dimen.space_s), 0, 0)
        })

        val timeButton = Button(activity).apply {
            text = AppointmentLabels.timeLabel(time, pack)
            isAllCaps = false
        }
        layout.addView(activity.dialogRow(R.string.appointment_time_label, timeButton).apply {
            setPadding(0, activity.dimen(R.dimen.space_xs), 0, 0)
        })

        layout.addView(
            activity.dialogLabel(R.string.duration, activity.dimen(R.dimen.space_m))
        )
        val durations = DurationChoices.forExisting(existing)
        val durationSpinner = Spinner(activity).apply {
            adapter = ArrayAdapter(
                activity,
                android.R.layout.simple_spinner_item,
                durations.map { activity.getString(R.string.duration_minutes, it) }
            ).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(DurationChoices.selectedIndex(existing))
        }
        layout.addView(durationSpinner)

        layout.addView(
            activity.dialogLabel(R.string.recurrence, activity.dimen(R.dimen.space_m))
        )
        val recurrenceSpinner = Spinner(activity).apply {
            adapter = ArrayAdapter(
                activity,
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

        layout.addView(
            activity.dialogLabel(R.string.spoken_sentence_label, activity.dimen(R.dimen.space_m))
        )
        val spokenRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val spokenInput = EditText(activity).apply {
            hint = activity.getString(R.string.spoken_sentence_hint)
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
            activity.iconAction(
                icon = R.drawable.ic_insert,
                tint = activity.getColor(R.color.accent),
                description = activity.getString(R.string.insert_placeholder)
            ) {
                PlaceholderPickerDialog.show(activity, pack, spokenInput)
            }
        )
        spokenRow.addView(
            activity.iconAction(
                icon = R.drawable.ic_speaker,
                tint = activity.getColor(R.color.accent),
                description = activity.getString(R.string.listen)
            ) {
                onSpeak(
                    AnnouncementBuilder.previewSentence(
                        start = LocalDateTime.of(date, time),
                        durationMinutes = durations[durationSpinner.selectedItemPosition],
                        title = titleInput.text.toString(),
                        now = AppTime.now().toLocalDateTime(),
                        templates = currentTemplates,
                        pack = pack,
                        spokenTemplate = spokenInput.text.toString().trim()
                    )
                )
            }
        )
        layout.addView(spokenRow)

        layout.addView(
            activity.dialogLabel(R.string.appointment_image, activity.dimen(R.dimen.space_m))
        )
        val bundledImageIds = ButtonImageCatalog.choices.map { it.id }
        val imagePicker = PicturePicker(
            activity = activity,
            choicesFor = { id ->
                PictureChoices.forAppointment(
                    bundled = bundledImageIds,
                    imageId = id,
                    noneLabel = activity.getString(R.string.appointment_image_standard),
                    labelFor = { pack.buttonImageLabel(it) }
                )
            },
            initialId = existing?.imageId?.let { PictureResolver.resolve(activity, it)?.id },
            thumbnailDp = 72,
            onAddPhoto = requestPicture
        )
        layout.addView(imagePicker.view)

        dateButton.setOnClickListener {
            DatePickerDialog(
                activity,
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
                activity,
                { _, hour, minute ->
                    time = LocalTime.of(hour, minute)
                    timeButton.text = AppointmentLabels.timeLabel(time, pack)
                },
                time.hour,
                time.minute,
                true
            ).show()
        }

        val dialog = DividerAlertDialogBuilder(activity)
            .setTitle(
                if (existing == null) {
                    R.string.new_appointment_title
                } else {
                    R.string.edit_appointment_title
                }
            )
            .setView(ScrollView(activity).apply { addView(layout) })
            .setPositiveButton(R.string.save, null)
            .setNegativeButton(R.string.cancel) { _, _ ->
                // The draft is discarded, so repaint from storage; the refresh
                // also collects a photo that was imported into it (ADMIN-10).
                onRefresh()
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
                onRefresh()
            } catch (e: AppointmentWriteException) {
                onWriteError(e)
            } catch (e: AppointmentUnreadableException) {
                // Retrying cannot succeed, but the draft is the caregiver's work:
                // keep the editor open and offer the only way forward. Defensive
                // in practice: SharedPreferences is cached in the process and an
                // unreadable store disables the editor, so only a corrupted value
                // reaches this.
                Log.e(TAG, "Stored appointments are unreadable; keeping the draft", e)
                activity.toast(activity.getString(R.string.appointment_unreadable_save))
                onOfferReset {
                    dialog.dismiss()
                    onRefresh()
                }
            } catch (e: IllegalStateException) {
                // A rejected mutation, not unreadable data: keep the draft and
                // never offer to delete the stored list as a "fix".
                onWriteError(e)
            }
        }

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = titleInput.text.toString().trim()
                if (name.isEmpty()) {
                    Toast.makeText(
                        activity,
                        activity.getString(R.string.title_required),
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
                val spoken = spokenInput.text.toString().trim()
                if (spoken.isNotEmpty()) {
                    val unknown = SpokenTemplateEngine.unknownPlaceholders(spoken)
                    if (unknown.isNotEmpty()) {
                        Toast.makeText(
                            activity,
                            activity.getString(
                                R.string.template_invalid_placeholder,
                                unknown.joinToString(", ")
                            ),
                            Toast.LENGTH_LONG
                        ).show()
                        return@setOnClickListener
                    }
                    if (spoken.length > AnnouncementBuilder.MAX_SPOKEN_TEMPLATE_CHARS) {
                        Toast.makeText(
                            activity,
                            activity.getString(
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
                    DividerAlertDialogBuilder(activity)
                        .setTitle(R.string.past_appointment_title)
                        .setMessage(R.string.past_appointment_message)
                        .setPositiveButton(R.string.save_anyway) { _, _ ->
                            saveAndDismiss(
                                name,
                                start,
                                duration,
                                recurrence,
                                storedSpoken,
                                imagePicker.selectedId
                            )
                        }
                        .setNegativeButton(R.string.cancel, null)
                        .show()
                } else {
                    saveAndDismiss(
                        name,
                        start,
                        duration,
                        recurrence,
                        storedSpoken,
                        imagePicker.selectedId
                    )
                }
            }
        }

        dialog.show()
    }
}
