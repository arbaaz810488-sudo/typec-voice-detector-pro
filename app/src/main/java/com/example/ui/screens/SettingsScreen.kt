package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.DoNotDisturbOn
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.prefs.AppSettings
import com.example.service.LiveMonitorState
import com.example.service.LocationVoiceStatus
import com.example.ui.theme.AmberThermal
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldVolt
import com.example.ui.theme.ObsidianSurface
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AppSettings,
    liveState: LiveMonitorState,
    hasNotificationPermission: Boolean,
    hasRecordPermission: Boolean,
    hasLocationPermission: Boolean,
    hasDndAccess: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onToggleVoiceMaster: (Boolean) -> Unit,
    onUpdateQuietHours: (Boolean, Int, Int, Int, Int) -> Unit,
    onUpdateBatteryAlarm: (Boolean, Int) -> Unit,
    onUpdateChargeModes: (Boolean, Boolean) -> Unit,
    onToggleLocationVoice: (Boolean) -> Unit,
    onSaveHomeLocation: () -> Unit,
    onUpdateHearingMinutes: (Int) -> Unit,
    onToggleHabitReminder: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Master Hindi Voice Toggle
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.VolumeUp, contentDescription = "Hindi Voice Master", tint = CyanElectric)
                            Column {
                                Text("Hindi Voice Alerts (hi-IN)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Sabhi Type-C, charger, earphone aur OTG alerts",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.voiceMasterEnabled,
                            onCheckedChange = onToggleVoiceMaster,
                            modifier = Modifier.testTag("switch_voice_master")
                        )
                    }
                }
            }

            // 5. Raat Ko Voice Band: 11 PM se 7 AM tak voice band, sirf vibration. Time settings me change ho
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.NightlightRound, contentDescription = "Quiet Hours", tint = AmberThermal)
                                Column {
                                    Text("Raat Ko Voice Band (#5)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Quiet time me voice band, sirf vibration chalegi",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.quietHoursEnabled,
                                onCheckedChange = {
                                    onUpdateQuietHours(
                                        it,
                                        settings.quietStartHour,
                                        settings.quietStartMinute,
                                        settings.quietEndHour,
                                        settings.quietEndMinute
                                    )
                                },
                                modifier = Modifier.testTag("switch_quiet_hours")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HourStepperBox(
                                label = "Start Time",
                                hour = settings.quietStartHour,
                                onDecrement = {
                                    val next = (settings.quietStartHour + 23) % 24
                                    onUpdateQuietHours(settings.quietHoursEnabled, next, 0, settings.quietEndHour, 0)
                                },
                                onIncrement = {
                                    val next = (settings.quietStartHour + 1) % 24
                                    onUpdateQuietHours(settings.quietHoursEnabled, next, 0, settings.quietEndHour, 0)
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HourStepperBox(
                                label = "End Time",
                                hour = settings.quietEndHour,
                                onDecrement = {
                                    val next = (settings.quietEndHour + 23) % 24
                                    onUpdateQuietHours(settings.quietHoursEnabled, settings.quietStartHour, 0, next, 0)
                                },
                                onIncrement = {
                                    val next = (settings.quietEndHour + 1) % 24
                                    onUpdateQuietHours(settings.quietHoursEnabled, settings.quietStartHour, 0, next, 0)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 16. 80% Alarm: Settings me 80/85/90% select ho
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.BatteryChargingFull, contentDescription = "Battery Alarm", tint = EmeraldVolt)
                                Column {
                                    Text("Battery Charge Limit Alarm (#16)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Target % par voice alarm bajega",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.batteryAlarmEnabled,
                                onCheckedChange = { onUpdateBatteryAlarm(it, settings.batteryAlarmLimit) },
                                modifier = Modifier.testTag("switch_battery_alarm")
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(80, 85, 90).forEach { limit ->
                                FilterChip(
                                    selected = settings.batteryAlarmLimit == limit,
                                    onClick = { onUpdateBatteryAlarm(settings.batteryAlarmEnabled, limit) },
                                    label = { Text("$limit%") },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = EmeraldVolt.copy(alpha = 0.2f),
                                        selectedLabelColor = EmeraldVolt
                                    ),
                                    modifier = Modifier.testTag("alarm_limit_$limit")
                                )
                            }
                        }
                    }
                }
            }

            // 26. Charger Lagte Hi Mode Change: Do Not Disturb ON, WiFi ON. Nikalte hi wapas normal
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.DoNotDisturbOn, contentDescription = "Mode Automation", tint = CyanElectric)
                            Text("Charger Mode Automation (#26)", style = MaterialTheme.typography.titleMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Charger lagte hi DND ON", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    if (hasDndAccess) "DND permission granted" else "DND permission required",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasDndAccess) EmeraldVolt else AmberThermal
                                )
                            }
                            Switch(
                                checked = settings.autoDndOnCharge,
                                onCheckedChange = { enabled ->
                                    if (enabled && !hasDndAccess) {
                                        onOpenDndSettings()
                                    } else {
                                        onUpdateChargeModes(enabled, settings.autoWifiOnCharge)
                                    }
                                },
                                modifier = Modifier.testTag("switch_auto_dnd")
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Charger lagte hi WiFi ON", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "Unplug par pehle jaisa normal ho jayega",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = settings.autoWifiOnCharge,
                                onCheckedChange = { onUpdateChargeModes(settings.autoDndOnCharge, it) },
                                modifier = Modifier.testTag("switch_auto_wifi")
                            )
                        }
                        if (!hasDndAccess) {
                            OutlinedButton(
                                onClick = onOpenDndSettings,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Grant DND Access Permission")
                            }
                        }
                    }
                }
            }

            // 27. Jagah Ke Hisab Se Voice: Ghar par voice ON, bahar voice band sirf vibration
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.LocationOn, contentDescription = "Location Voice", tint = EmeraldVolt)
                                Column {
                                    Text("Jagah Ke Hisab Se Voice (#27)", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "Ghar par voice ON, bahar sirf vibration",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.locationAwareVoiceEnabled,
                                onCheckedChange = onToggleLocationVoice,
                                modifier = Modifier.testTag("switch_location_voice")
                            )
                        }

                        val coordText = if (settings.homeLatitude != null && settings.homeLongitude != null) {
                            String.format(
                                Locale.US,
                                "Saved Home: %.4f, %.4f (%s)",
                                settings.homeLatitude,
                                settings.homeLongitude,
                                if (liveState.locationVoiceStatus == LocationVoiceStatus.OUTSIDE_HOME) "Outside" else "At Home"
                            )
                        } else {
                            "Abhi Home location save nahi hai"
                        }
                        Text(
                            text = coordText,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = {
                                if (hasLocationPermission) onSaveHomeLocation() else onRequestPermissions()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_home_location_button")
                        ) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasLocationPermission) "Current Location Ko Ghar (Home) Save Karein" else "Allow Location Permission")
                        }
                    }
                }
            }

            // 23. Hearing Safety & 15. Habit Reminder
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Filled.Hearing, contentDescription = "Hearing Safety", tint = AmberThermal)
                            Text("Hearing Safety Alert (#23)", style = MaterialTheme.typography.titleMedium)
                        }
                        Text(
                            text = "80%+ volume par lagatar sunne ke baad warning time:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(5, 15, 30).forEach { mins ->
                                FilterChip(
                                    selected = settings.hearingSafetyMinutes == mins,
                                    onClick = { onUpdateHearingMinutes(mins) },
                                    label = { Text("$mins min") }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Schedule, contentDescription = "Habit Reminder", tint = CyanElectric)
                                Column {
                                    Text("Charging Habit Reminder (#15)", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "Roz ke time par charge bhoolne par reminder",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = settings.habitReminderEnabled,
                                onCheckedChange = onToggleHabitReminder,
                                modifier = Modifier.testTag("switch_habit_reminder")
                            )
                        }
                    }
                }
            }

            // Permissions Summary Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = "Permissions", tint = CyanElectric)
                            Text("System Permissions", style = MaterialTheme.typography.titleMedium)
                        }
                        PermissionStatusRow("Notifications (Service)", hasNotificationPermission)
                        PermissionStatusRow("Microphone (Voice Command)", hasRecordPermission)
                        PermissionStatusRow("Location (Ghar/Bahar Voice)", hasLocationPermission)
                        PermissionStatusRow("Do Not Disturb Policy", hasDndAccess)
                        if (!hasNotificationPermission || !hasRecordPermission || !hasLocationPermission) {
                            OutlinedButton(
                                onClick = onRequestPermissions,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_permissions_button")
                            ) {
                                Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Grant Missing Runtime Permissions")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HourStepperBox(
    label: String,
    hour: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(onClick = onDecrement) { Text("-") }
                Text(formatHour(hour), style = MaterialTheme.typography.labelLarge, color = CyanElectric)
                TextButton(onClick = onIncrement) { Text("+") }
            }
        }
    }
}

@Composable
private fun PermissionStatusRow(name: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(name, style = MaterialTheme.typography.bodyMedium)
        Text(
            text = if (granted) "Granted" else "Needed",
            style = MaterialTheme.typography.labelLarge,
            color = if (granted) EmeraldVolt else AmberThermal
        )
    }
}

private fun formatHour(hour24: Int): String {
    val amPm = if (hour24 >= 12) "PM" else "AM"
    val h12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    return "$h12:00 $amPm"
}
