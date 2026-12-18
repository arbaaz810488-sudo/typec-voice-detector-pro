package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "typec_settings")

data class AppSettings(
    val voiceMasterEnabled: Boolean = true,
    // 5. Raat Ko Voice Band: 11 PM se 7 AM tak voice band, sirf vibration. Time settings me change ho
    val quietHoursEnabled: Boolean = true,
    val quietStartHour: Int = 23,
    val quietStartMinute: Int = 0,
    val quietEndHour: Int = 7,
    val quietEndMinute: Int = 0,
    // 16. 80% Alarm: Settings me 80/85/90% select ho
    val batteryAlarmEnabled: Boolean = true,
    val batteryAlarmLimit: Int = 80,
    // 26. Charger Lagte Hi Mode Change: Do Not Disturb ON, WiFi ON
    val autoDndOnCharge: Boolean = false,
    val autoWifiOnCharge: Boolean = false,
    // 27. Jagah Ke Hisab Se Voice: Ghar par voice ON, bahar voice band sirf vibration
    val locationAwareVoiceEnabled: Boolean = false,
    val homeLatitude: Double? = null,
    val homeLongitude: Double? = null,
    val homeRadiusMeters: Float = 150f,
    // 23. Hearing Safety threshold in minutes
    val hearingSafetyMinutes: Int = 15,
    // 15. Charging Aadat Seekhna
    val habitReminderEnabled: Boolean = true,
    val lastHabitReminderDate: String = "",
    val prevInterruptionFilter: Int = -1,
    val prevWifiWasEnabled: Boolean = false,
    val lastHabitCheckMillis: Long = 0L
)

class SettingsPreferences(private val context: Context) {
    private object Keys {
        val VOICE_MASTER = booleanPreferencesKey("voice_master_enabled")
        val QUIET_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
        val QUIET_START_MIN = intPreferencesKey("quiet_start_minute")
        val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
        val QUIET_END_MIN = intPreferencesKey("quiet_end_minute")
        val ALARM_ENABLED = booleanPreferencesKey("battery_alarm_enabled")
        val ALARM_LIMIT = intPreferencesKey("battery_alarm_limit")
        val AUTO_DND = booleanPreferencesKey("auto_dnd_on_charge")
        val AUTO_WIFI = booleanPreferencesKey("auto_wifi_on_charge")
        val LOC_VOICE_ENABLED = booleanPreferencesKey("location_aware_voice_enabled")
        val HOME_LAT = doublePreferencesKey("home_latitude")
        val HOME_LNG = doublePreferencesKey("home_longitude")
        val HOME_RADIUS = floatPreferencesKey("home_radius_meters")
        val HEARING_MINUTES = intPreferencesKey("hearing_safety_minutes")
        val HABIT_ENABLED = booleanPreferencesKey("habit_reminder_enabled")
        val PREV_DND_FILTER = intPreferencesKey("prev_interruption_filter")
        val PREV_WIFI = booleanPreferencesKey("prev_wifi_was_enabled")
        val LAST_HABIT_CHECK = longPreferencesKey("last_habit_check_millis")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            voiceMasterEnabled = prefs[Keys.VOICE_MASTER] ?: true,
            quietHoursEnabled = prefs[Keys.QUIET_ENABLED] ?: true,
            quietStartHour = prefs[Keys.QUIET_START_HOUR] ?: 23,
            quietStartMinute = prefs[Keys.QUIET_START_MIN] ?: 0,
            quietEndHour = prefs[Keys.QUIET_END_HOUR] ?: 7,
            quietEndMinute = prefs[Keys.QUIET_END_MIN] ?: 0,
            batteryAlarmEnabled = prefs[Keys.ALARM_ENABLED] ?: true,
            batteryAlarmLimit = prefs[Keys.ALARM_LIMIT] ?: 80,
            autoDndOnCharge = prefs[Keys.AUTO_DND] ?: false,
            autoWifiOnCharge = prefs[Keys.AUTO_WIFI] ?: false,
            locationAwareVoiceEnabled = prefs[Keys.LOC_VOICE_ENABLED] ?: false,
            homeLatitude = prefs[Keys.HOME_LAT],
            homeLongitude = prefs[Keys.HOME_LNG],
            homeRadiusMeters = prefs[Keys.HOME_RADIUS] ?: 150f,
            hearingSafetyMinutes = prefs[Keys.HEARING_MINUTES] ?: 15,
            habitReminderEnabled = prefs[Keys.HABIT_ENABLED] ?: true,
            prevInterruptionFilter = prefs[Keys.PREV_DND_FILTER] ?: -1,
            prevWifiWasEnabled = prefs[Keys.PREV_WIFI] ?: false,
            lastHabitCheckMillis = prefs[Keys.LAST_HABIT_CHECK] ?: 0L
        )
    }

    suspend fun setVoiceMasterEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.VOICE_MASTER] = enabled }
    }

    suspend fun updateQuietHours(enabled: Boolean, startHour: Int, startMinute: Int, endHour: Int, endMinute: Int) {
        context.dataStore.edit {
            it[Keys.QUIET_ENABLED] = enabled
            it[Keys.QUIET_START_HOUR] = startHour
            it[Keys.QUIET_START_MIN] = startMinute
            it[Keys.QUIET_END_HOUR] = endHour
            it[Keys.QUIET_END_MIN] = endMinute
        }
    }

    suspend fun updateBatteryAlarm(enabled: Boolean, limitPercent: Int) {
        context.dataStore.edit {
            it[Keys.ALARM_ENABLED] = enabled
            it[Keys.ALARM_LIMIT] = limitPercent
        }
    }

    suspend fun updateChargeModeAutomation(autoDnd: Boolean, autoWifi: Boolean) {
        context.dataStore.edit {
            it[Keys.AUTO_DND] = autoDnd
            it[Keys.AUTO_WIFI] = autoWifi
        }
    }

    suspend fun savePreviousDeviceModes(interruptionFilter: Int, wifiEnabled: Boolean) {
        context.dataStore.edit {
            it[Keys.PREV_DND_FILTER] = interruptionFilter
            it[Keys.PREV_WIFI] = wifiEnabled
        }
    }

    suspend fun updateLocationAwareness(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LOC_VOICE_ENABLED] = enabled }
    }

    suspend fun saveHomeCoordinates(lat: Double, lng: Double, radiusMeters: Float = 150f) {
        context.dataStore.edit {
            it[Keys.HOME_LAT] = lat
            it[Keys.HOME_LNG] = lng
            it[Keys.HOME_RADIUS] = radiusMeters
            it[Keys.LOC_VOICE_ENABLED] = true
        }
    }

    suspend fun updateHearingSafetyMinutes(minutes: Int) {
        context.dataStore.edit { it[Keys.HEARING_MINUTES] = minutes }
    }

    suspend fun updateHabitReminderEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HABIT_ENABLED] = enabled }
    }

    suspend fun updateLastHabitCheckMillis(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_HABIT_CHECK] = millis }
    }
}
