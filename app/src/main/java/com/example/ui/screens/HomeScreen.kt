package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryStd
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Cable
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Hearing
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.NightlightRound
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.VoiceEventLogEntity
import com.example.service.LiveMonitorState
import com.example.service.LocationVoiceStatus
import com.example.ui.theme.AmberThermal
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldVolt
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeScreen(
    liveState: LiveMonitorState,
    voiceLogs: List<VoiceEventLogEntity>,
    hasRecordPermission: Boolean,
    onRequestRecordPermission: () -> Unit,
    onVoiceCommandClick: () -> Unit,
    onLeftRightTestClick: () -> Unit,
    onCableSpeedTestClick: () -> Unit,
    onSavePcName: (String, String) -> Unit,
    onDismissPcPrompt: () -> Unit,
    onClearVoiceLogs: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pcNameInput by remember { mutableStateOf("") }
    var showManualPcDialog by remember { mutableStateOf(false) }

    val activeFingerprint = liveState.pendingNewPcFingerprint ?: liveState.pcConnectedFingerprint
    if (liveState.pendingNewPcFingerprint != null || showManualPcDialog) {
        AlertDialog(
            onDismissRequest = {
                showManualPcDialog = false
                onDismissPcPrompt()
            },
            title = { Text(stringResource(R.string.save_pc_name_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Agli baar connect hone par app bolega: \"[Naam] connect ho gaya hai\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pcNameInput,
                        onValueChange = { pcNameInput = it },
                        label = { Text(stringResource(R.string.save_pc_name_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pc_name_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val fp = activeFingerprint ?: "pc_usb_host_primary"
                        onSavePcName(fp, pcNameInput)
                        pcNameInput = ""
                        showManualPcDialog = false
                    },
                    modifier = Modifier.testTag("save_pc_name_confirm")
                ) {
                    Text(stringResource(R.string.save_button))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showManualPcDialog = false
                        onDismissPcPrompt()
                    }
                ) {
                    Text(stringResource(R.string.cancel_button))
                }
            }
        )
    }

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
            // Hero Telemetry Banner
            item {
                HeroTelemetryCard(liveState = liveState)
            }

            // Active Warning Alerts (#3 Loose Cable, #4 Overheat >42C, #18 Duplicate Charger)
            item {
                val hasWarning = liveState.isOverheatWarning ||
                    liveState.isCableLooseWarning ||
                    liveState.isDuplicateChargerWarning
                AnimatedVisibility(visible = hasWarning) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (liveState.isOverheatWarning) {
                            AlertBanner(
                                title = "Phone Garam Warning (>42°C)",
                                message = "Phone garam ho raha hai, charger nikaal do (${String.format(Locale.US, "%.1f°C", liveState.temperatureC)})",
                                color = CoralAlert
                            )
                        }
                        if (liveState.isCableLooseWarning) {
                            AlertBanner(
                                title = "Cable Loose / Kharab Alert",
                                message = "10 second me 3 baar disconnect hua — Cable loose hai ya kharab hai, check karo",
                                color = AmberThermal
                            )
                        }
                        if (liveState.isDuplicateChargerWarning) {
                            AlertBanner(
                                title = "Duplicate / Unstable Charger",
                                message = "Voltage upar-neeche ho raha hai (${liveState.voltageMv} mV) — Ye charger sahi nahi hai",
                                color = CoralAlert
                            )
                        }
                    }
                }
            }

            // Voice Mode Pills (#5 Quiet Hours & #27 Location Awareness)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatusModePill(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.NightlightRound,
                        title = if (liveState.isQuietHoursActive) "Raat Mode: Vibration" else "Voice Active",
                        subtitle = if (liveState.isQuietHoursActive) "Quiet hours ON" else "Hindi TTS Ready",
                        tint = if (liveState.isQuietHoursActive) AmberThermal else CyanElectric
                    )
                    val locText = when (liveState.locationVoiceStatus) {
                        LocationVoiceStatus.AT_HOME -> "Ghar: Voice ON"
                        LocationVoiceStatus.OUTSIDE_HOME -> "Bahar: Vibration"
                        LocationVoiceStatus.HOME_NOT_SET -> "Home Not Set"
                        LocationVoiceStatus.PERMISSION_MISSING -> "Location Needed"
                        LocationVoiceStatus.DISABLED -> "Location Off"
                    }
                    StatusModePill(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Filled.LocationOn,
                        title = locText,
                        subtitle = "Jagah Voice Control",
                        tint = if (liveState.locationVoiceStatus == LocationVoiceStatus.OUTSIDE_HOME) {
                            AmberThermal
                        } else {
                            EmeraldVolt
                        }
                    )
                }
            }

            // 14. Voice Command Card ("battery kitni hai")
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.voice_command_label),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CyanElectric
                                )
                                Text(
                                    text = stringResource(R.string.voice_command_hint),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    if (hasRecordPermission) {
                                        onVoiceCommandClick()
                                    } else {
                                        onRequestRecordPermission()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (liveState.isListeningVoiceCommand) CoralAlert else CyanElectric,
                                    contentColor = ObsidianBg
                                ),
                                modifier = Modifier.testTag("voice_command_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = "Voice Command Mic",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = when {
                                        !hasRecordPermission -> "Allow Mic"
                                        liveState.isListeningVoiceCommand -> "Sun raha hoon..."
                                        else -> "Bolo"
                                    }
                                )
                            }
                        }
                        if (liveState.voiceCommandTranscript.isNotBlank() || liveState.voiceCommandResponse.isNotBlank()) {
                            Surface(
                                color = ObsidianSurfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (liveState.voiceCommandTranscript.isNotBlank()) {
                                        Text(
                                            text = "Aapne kaha: \"${liveState.voiceCommandTranscript}\"",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (liveState.voiceCommandResponse.isNotBlank()) {
                                        Text(
                                            text = liveState.voiceCommandResponse,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EmeraldVolt
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Hardware Port & Peripherals Grid (#6, #10, #23, #25)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "TYPE-C HARDWARE SENSORS",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SensorCard(
                            modifier = Modifier.weight(1f),
                            icon = if (liveState.earphoneConnected && !liveState.earphoneHasMic) {
                                Icons.Filled.MicOff
                            } else {
                                Icons.Filled.Headphones
                            },
                            label = "Earphone & Mic",
                            value = if (liveState.earphoneConnected) {
                                if (liveState.earphoneHasMic) "Mic Hai" else "No Mic"
                            } else {
                                "Unplugged"
                            },
                            subValue = liveState.earphoneLabel,
                            accent = if (liveState.earphoneConnected) EmeraldVolt else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SensorCard(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.Usb,
                            label = "OTG Pen Drive",
                            value = liveState.otgConnectedName ?: "No OTG",
                            subValue = if (liveState.otgConnectedName != null) "Pen drive connected" else "USB Mass Storage",
                            accent = if (liveState.otgConnectedName != null) CyanElectric else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SensorCard(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.Computer,
                            label = "PC / Data Link",
                            value = liveState.pcConnectedName ?: if (liveState.isDataCableConnected) "PC Connected" else "No PC",
                            subValue = if (liveState.isDataCableConnected) "Tap below to rename" else "Unlock reminder active",
                            accent = if (liveState.isDataCableConnected) CyanElectric else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SensorCard(
                            modifier = Modifier.weight(1f),
                            icon = Icons.Filled.Hearing,
                            label = "Hearing Safety",
                            value = "${liveState.mediaVolumePercent}% Vol",
                            subValue = if (liveState.mediaVolumePercent >= 80 && liveState.earphoneConnected) {
                                "High vol ${liveState.highVolumeSeconds}s"
                            } else {
                                "Safe level"
                            },
                            accent = if (liveState.mediaVolumePercent >= 80 && liveState.earphoneConnected) CoralAlert else EmeraldVolt
                        )
                    }
                }
            }

            // Interactive Hardware Diagnostics (#22 Left-Right Test, #24 Cable Speed Test, #25 Save PC Name)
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
                        Text(
                            text = "DIAGNOSTIC TOOLS",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // 22. Left-Right Earphone Test
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.left_right_test_label),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = when (liveState.leftRightTestStage) {
                                        "Left" -> "Playing LEFT ear channel..."
                                        "Right" -> "Playing RIGHT ear channel..."
                                        else -> "Pehle Left, phir Right channel check karein"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (liveState.leftRightTestStage != "Idle") CyanElectric else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = onLeftRightTestClick,
                                modifier = Modifier.testTag("left_right_test_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VolumeUp,
                                    contentDescription = "Left Right Earphone Test",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(if (liveState.leftRightTestStage == "Idle") "Test L/R" else liveState.leftRightTestStage)
                            }
                        }

                        // 24. Cable Speed Test
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.cable_speed_test_label),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = liveState.cableSpeedSummary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = onCableSpeedTestClick,
                                modifier = Modifier.testTag("cable_speed_test_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Speed,
                                    contentDescription = "Cable Speed Test",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Check")
                            }
                        }

                        // 25. Manual PC Profile Save
                        OutlinedButton(
                            onClick = { showManualPcDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("save_pc_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Computer,
                                contentDescription = "Save PC Name",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("PC Ka Naam Save / Update Karein (#25)")
                        }
                    }
                }
            }

            // Live Hindi Voice Event Log Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE HINDI VOICE FEED",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (voiceLogs.isNotEmpty()) {
                        IconButton(
                            onClick = onClearVoiceLogs,
                            modifier = Modifier.testTag("clear_voice_logs_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteSweep,
                                contentDescription = "Clear Voice Feed",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            if (voiceLogs.isEmpty()) {
                item {
                    Surface(
                        color = ObsidianSurface,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Cable,
                                contentDescription = null,
                                tint = CyanElectric,
                                modifier = Modifier.size(28.dp)
                            )
                            Text(
                                text = "Charger, Earphone, Data Cable ya OTG lagayein",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Har Type-C event ki Hindi voice announcement yahan dikhegi",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(voiceLogs.take(15), key = { it.id }) { log ->
                    VoiceLogRow(log = log)
                }
            }
        }
    }
}

@Composable
private fun HeroTelemetryCard(liveState: LiveMonitorState) {
    Card(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_typec_hero),
                contentDescription = stringResource(R.string.hero_banner_desc),
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier
                    .matchParentSize()
                    .clip(MaterialTheme.shapes.large)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.35f),
                                ObsidianSurface.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (liveState.isCharging) EmeraldVolt.copy(alpha = 0.16f) else CyanElectric.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (liveState.isCharging) Icons.Filled.Bolt else Icons.Filled.Cable,
                                contentDescription = null,
                                tint = if (liveState.isCharging) EmeraldVolt else CyanElectric,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (liveState.isCharging) {
                                    "${liveState.pluggedType} • Charging"
                                } else {
                                    "Service Active • Ready"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (liveState.isCharging) EmeraldVolt else CyanElectric
                            )
                        }
                    }

                    Text(
                        text = if (liveState.isCharging && liveState.estimatedMinutesToFull > 0) {
                            "~${liveState.estimatedMinutesToFull}m to full"
                        } else {
                            "Health: ${liveState.batteryHealthLabel}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    // Radial Battery Gauge
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(104.dp)
                    ) {
                        val gaugeColor = when {
                            liveState.isOverheatWarning -> CoralAlert
                            liveState.isCharging -> EmeraldVolt
                            liveState.batteryPercent <= 20 -> CoralAlert
                            else -> CyanElectric
                        }
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 10.dp.toPx()
                            drawArc(
                                color = ObsidianSurfaceVariant,
                                startAngle = 135f,
                                sweepAngle = 270f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = gaugeColor,
                                startAngle = 135f,
                                sweepAngle = 270f * (liveState.batteryPercent.coerceIn(0, 100) / 100f),
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = if (liveState.isCharging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryStd,
                                contentDescription = "Battery Percentage",
                                tint = gaugeColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${liveState.batteryPercent}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Key Live Metrics
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MetricLine(
                            label = "Temperature",
                            value = String.format(Locale.US, "%.1f °C", liveState.temperatureC),
                            valueColor = if (liveState.temperatureC > 42f) CoralAlert else AmberThermal
                        )
                        MetricLine(
                            label = "Voltage",
                            value = "${liveState.voltageMv} mV",
                            valueColor = if (liveState.isDuplicateChargerWarning) CoralAlert else CyanElectric
                        )
                        MetricLine(
                            label = "Current",
                            value = "${liveState.currentMa} mA",
                            valueColor = EmeraldVolt
                        )
                    }
                }

                // Last spoken announcement bar
                Surface(
                    color = ObsidianSurfaceVariant.copy(alpha = 0.85f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.VolumeUp,
                            contentDescription = "Latest Hindi voice alert",
                            tint = CyanElectric,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = liveState.lastVoiceAnnouncement,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricLine(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = valueColor,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun AlertBanner(title: String, message: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f)),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = title,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = color)
                Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
private fun StatusModePill(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f))
            ) {
                Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(18.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun SensorCard(
    icon: ImageVector,
    label: String,
    value: String,
    subValue: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(value, style = MaterialTheme.typography.titleMedium, color = accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subValue, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VoiceLogRow(log: VoiceEventLogEntity) {
    val timeText = remember(log.timestamp) {
        SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(log.timestamp))
    }
    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.small,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = if (log.wasMutedByQuietOrLocation) AmberThermal.copy(alpha = 0.16f) else CyanElectric.copy(alpha = 0.14f),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text(
                    text = log.featureTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (log.wasMutedByQuietOrLocation) AmberThermal else CyanElectric,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(log.spokenText, style = MaterialTheme.typography.bodyMedium)
                Text(
                    text = if (log.wasMutedByQuietOrLocation) "$timeText • Vibration Only" else timeText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
