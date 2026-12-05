package com.dementia.whatsnext

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

private const val TAG = "WhatsNext"

/**
 * Best-effort launch after reboot. On modern Android the HOME role is the
 * reliable mechanism; this receiver is a second trigger for devices where
 * background activity starts are allowed.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val kioskDisabled = KioskController.isDisabled(context)
        if (!BootPolicy.shouldLaunch(intent.action, kioskDisabled)) {
            if (kioskDisabled) {
                Log.i(TAG, "Kiosk disabled; skipping boot launch")
            } else {
                Log.d(TAG, "Ignoring boot action: ${intent.action}")
            }
            return
        }

        Log.i(TAG, "Boot completed; launching MainActivity")
        try {
            context.startActivity(
                Intent(context, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Could not launch MainActivity from boot receiver", e)
        }
    }
}
