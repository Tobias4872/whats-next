package com.dementia.whatsnext

/** State of the caregiver list after a load attempt. */
data class AdminScreenState(
    val canAdd: Boolean,
    val error: String?
) {
    companion object {
        fun from(result: AppointmentLoadResult): AdminScreenState =
            when (result) {
                is AppointmentLoadResult.Success ->
                    AdminScreenState(canAdd = true, error = null)
                AppointmentLoadResult.Empty ->
                    AdminScreenState(canAdd = true, error = null)
                is AppointmentLoadResult.Failed ->
                    AdminScreenState(canAdd = false, error = result.reason)
            }
    }
}

/** Caregiver pages that carry a breadcrumb header. */
enum class AdminPage { SETTINGS, APPOINTMENTS, SPOKEN_TEXT }

/** One step in the caregiver breadcrumb; HOME is the patient screen. */
enum class AdminCrumb { HOME, SETTINGS, APPOINTMENTS, SPOKEN_TEXT }

object AdminBreadcrumb {
    fun trail(page: AdminPage): List<AdminCrumb> = when (page) {
        AdminPage.SETTINGS ->
            listOf(AdminCrumb.HOME, AdminCrumb.SETTINGS)
        AdminPage.APPOINTMENTS ->
            listOf(AdminCrumb.HOME, AdminCrumb.SETTINGS, AdminCrumb.APPOINTMENTS)
        AdminPage.SPOKEN_TEXT ->
            listOf(AdminCrumb.HOME, AdminCrumb.SETTINGS, AdminCrumb.SPOKEN_TEXT)
    }
}

enum class KioskUiMode { HIDDEN, SHOW_REENABLE, SHOW_END }

object KioskUiState {
    fun from(isDeviceOwner: Boolean, isDisabled: Boolean): KioskUiMode = when {
        !isDeviceOwner -> KioskUiMode.HIDDEN
        isDisabled -> KioskUiMode.SHOW_REENABLE
        else -> KioskUiMode.SHOW_END
    }
}
