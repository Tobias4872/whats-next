package com.dementia.whatsnext

import android.app.admin.DeviceAdminReceiver

/**
 * Empty admin receiver. It exists so the app can become device owner via
 *   adb shell dpm set-device-owner com.dementia.whatsnext/.AdminReceiver
 * which enables true lock-task kiosk mode.
 */
class AdminReceiver : DeviceAdminReceiver()
