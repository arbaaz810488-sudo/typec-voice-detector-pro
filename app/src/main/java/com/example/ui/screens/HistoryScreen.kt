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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatterySaver
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.BatteryHealthReportEntity
import com.example.data.db.ChargingSessionEntity
import com.example.data.db.DailyChargingSummary
import com.example.data.db.KnownPcEntity
import com.example.ui.theme.AmberThermal
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldVolt
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    sessions: List<ChargingSessionEntity>,
    dailySummaries: List<DailyChargingSummary>,
    healthReports: List<BatteryHealthReportEntity>,
    knownPcs: List<KnownPcEntity>,
    usualChargingHour: Int?,
    onRefreshHealthReport: () -> Unit,
    onDeleteKnownPc: (String) -> Unit,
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
            // 17. Battery Health Report (Monthly)
            item {
                val latestReport = healthReports.firstOrNull()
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
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.BatterySaver,
                                    contentDescription = "Battery Health Report",
                                    tint = EmeraldVolt
                                )
                                Text(
                                    text = "Monthly Battery Health (#17)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            TextButton(
                                onClick = onRefreshHealthReport,
                                modifier = Modifier.testTag("refresh_health_report_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Refresh health report",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Update")
                            }
                        }

                        if (latestReport != null) {
                            val healthColor = when {
                                latestReport.estimatedHealthPercent >= 85 -> EmeraldVolt
                                latestReport.estimatedHealthPercent >= 70 -> AmberThermal
                                else -> CoralAlert
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = "${latestReport.estimatedHealthPercent}%",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = healthColor
                                )
                                Text(
                                    text = "Month: ${latestReport.monthKey} • ${latestReport.totalSessions} sessions",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LinearProgressIndicator(
                                progress = { latestReport.estimatedHealthPercent / 100f },
                                color = healthColor,
                                trackColor = ObsidianSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Overheats: ${latestReport.totalOverheatEvents}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Voltage Alerts: ${latestReport.totalVoltageWarnings}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Avg Max: ${String.format(Locale.US, "%.1f°C", latestReport.avgMaxTempC)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                text = "Charger lagne par monthly battery health report generate hoga.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 15. Charging Aadat Seekhna
            item {
                Surface(
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Schedule,
                            contentDescription = "Charging habit",
                            tint = CyanElectric
                        )
                        Column {
                            Text(
                                text = "Charging Aadat Seekhna (#15)",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val habitText = if (usualChargingHour != null) {
                                val amPm = if (usualChargingHour >= 12) "PM" else "AM"
                                val h12 = when {
                                    usualChargingHour == 0 -> 12
                                    usualChargingHour > 12 -> usualChargingHour - 12
                                    else -> usualChargingHour
                                }
                                "Aap aksar ~$h12:00 $amPm ke aas-paas charge karte hain. Late hone par voice reminder milega."
                            } else {
                                "Kam se kam 3 charging sessions ke baad aapki rozana charging timing seekh li jayegi."
                            }
                            Text(
                                text = habitText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // 13. Daily Charging Summaries
            if (dailySummaries.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "ROZANA CHARGING SUMMARY (#13)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(dailySummaries, key = { it.dateKey }) { summary ->
                                Surface(
                                    color = ObsidianSurface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shape = MaterialTheme.shapes.medium
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = summary.dateKey,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = CyanElectric
                                        )
                                        Text(
                                            text = "${summary.sessionCount} baar charger laga",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Total: ${formatDuration(summary.totalDurationMillis)} • Max ${String.format(Locale.US, "%.1f°C", summary.maxTempC)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 25. Remembered PCs
            if (knownPcs.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SAVED PCs (#25)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        knownPcs.forEach { pc ->
                            Surface(
                                color = ObsidianSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Computer,
                                            contentDescription = pc.pcName,
                                            tint = CyanElectric
                                        )
                                        Column {
                                            Text(pc.pcName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "Connected ${pc.connectCount}x",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onDeleteKnownPc(pc.pcFingerprint) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Remove ${pc.pcName}",
                                            tint = CoralAlert,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Charging Sessions Header
            item {
                Text(
                    text = "CHARGING SESSIONS (${sessions.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (sessions.isEmpty()) {
                item {
                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.History,
                                contentDescription = null,
                                tint = CyanElectric,
                                modifier = Modifier.size(32.dp)
                            )
                            Text("Abhi koi charging history nahi hai", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Charger lagate hi session aur duration Room Database me save ho jayegi.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(sessions, key = { it.id }) { session ->
                    SessionCard(session = session)
                }
            }
        }
    }
}

@Composable
private fun SessionCard(session: ChargingSessionEntity) {
    val startStr = remember(session.startTimeMillis) {
        SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(session.startTimeMillis))
    }
    Surface(
        color = ObsidianSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = null,
                        tint = EmeraldVolt,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(session.chargerType, style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    text = if (session.endTimeMillis == null) "Charging..." else formatDuration(session.durationMillis),
                    style = MaterialTheme.typography.labelLarge,
                    color = CyanElectric
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "$startStr • ${session.startBatteryPercent}% → ${session.endBatteryPercent}%",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Max ${String.format(Locale.US, "%.1f°C", session.maxTempC)}",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (session.maxTempC > 42f) CoralAlert else AmberThermal
                )
            }
            if (session.hadVoltageWarning || session.hadOverheatWarning) {
                Text(
                    text = buildString {
                        if (session.hadVoltageWarning) append("• Unstable Charger Voltage ")
                        if (session.hadOverheatWarning) append("• Overheat (>42°C)")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = CoralAlert
                )
            }
        }
    }
}

private fun formatDuration(millis: Long): String {
    val totalSec = (millis / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val hrs = mins / 60L
    val remMins = mins % 60L
    return when {
        hrs > 0 -> "${hrs}h ${remMins}m"
        mins > 0 -> "${mins}m"
        else -> "${totalSec}s"
    }
}
