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

enum class KioskUiMode { HIDDEN, SHOW_REENABLE, SHOW_END }

object KioskUiState {
    fun from(isDeviceOwner: Boolean, isDisabled: Boolean): KioskUiMode = when {
        !isDeviceOwner -> KioskUiMode.HIDDEN
        isDisabled -> KioskUiMode.SHOW_REENABLE
        else -> KioskUiMode.SHOW_END
    }
}
