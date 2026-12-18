package com.example.service

import android.app.NotificationManager
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import com.example.data.prefs.AppSettings
import com.example.data.prefs.SettingsPreferences

// 26. Charger Lagte Hi Mode Change: Settings se choose ho - Do Not Disturb ON, WiFi ON. Nikalte hi wapas normal
class DeviceModeController(
    private val context: Context,
    private val prefs: SettingsPreferences
) {
    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val wifiManager =
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager

    fun hasDndPermission(): Boolean = notificationManager.isNotificationPolicyAccessGranted

    fun isWifiCurrentlyEnabled(): Boolean = wifiManager?.isWifiEnabled ?: false

    suspend fun onChargerConnected(settings: AppSettings) {
        val currentDnd = notificationManager.currentInterruptionFilter
        val currentWifi = isWifiCurrentlyEnabled()
        prefs.savePreviousDeviceModes(currentDnd, currentWifi)

        if (settings.autoDndOnCharge && hasDndPermission()) {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }

        if (settings.autoWifiOnCharge && !currentWifi) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                wifiManager?.isWifiEnabled = true
            }
        }
    }

    suspend fun onChargerDisconnected(settings: AppSettings) {
        if (settings.autoDndOnCharge && hasDndPermission() && settings.prevInterruptionFilter >= 0) {
            notificationManager.setInterruptionFilter(settings.prevInterruptionFilter)
        }

        if (settings.autoWifiOnCharge && Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            if (!settings.prevWifiWasEnabled) {
                @Suppress("DEPRECATION")
                wifiManager?.isWifiEnabled = false
            }
        }
    }
}
