package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.db.TelemetryPointEntity
import com.example.service.LiveMonitorState
import com.example.ui.theme.AmberThermal
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanElectric
import com.example.ui.theme.EmeraldVolt
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceVariant
import com.example.ui.viewmodel.GraphRange
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

// 19. Charging Graph: Time vs Battery % aur Temperature ka graph dikhao
@Composable
fun GraphScreen(
    points: List<TelemetryPointEntity>,
    selectedRange: GraphRange,
    liveState: LiveMonitorState,
    onSelectRange: (GraphRange) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedPointIndex by remember(points) { mutableStateOf<Int?>(null) }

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
            // Range Selector
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CHARGING GRAPH (#19)",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GraphRange.entries.forEach { range ->
                            FilterChip(
                                selected = selectedRange == range,
                                onClick = { onSelectRange(range) },
                                label = { Text(range.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanElectric.copy(alpha = 0.2f),
                                    selectedLabelColor = CyanElectric
                                ),
                                modifier = Modifier.testTag("graph_range_${range.label}")
                            )
                        }
                    }
                }
            }

            // Dual-Series Telemetry Chart (Time vs Battery % & Temperature C)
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
                            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                LegendDot(color = CyanElectric, label = "Battery %")
                                LegendDot(color = AmberThermal, label = "Temp °C")
                                LegendDot(color = CoralAlert, label = "42°C Limit")
                            }
                            Text(
                                text = "${points.size} pts",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        if (points.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(220.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ShowChart,
                                        contentDescription = null,
                                        tint = CyanElectric,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = "Telemetry points collect ho rahe hain...",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Live: ${liveState.batteryPercent}% • ${String.format(Locale.US, "%.1f°C", liveState.temperatureC)}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldVolt
                                    )
                                }
                            }
                        } else {
                            DualTelemetryCanvas(
                                points = points,
                                selectedIndex = selectedPointIndex,
                                onSelectPoint = { selectedPointIndex = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(230.dp)
                            )

                            val inspected = selectedPointIndex?.let { points.getOrNull(it) } ?: points.last()
                            val timeStr = SimpleDateFormat("dd MMM hh:mm a", Locale.getDefault())
                                .format(Date(inspected.timestamp))
                            Surface(
                                color = ObsidianSurfaceVariant,
                                shape = MaterialTheme.shapes.small,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = timeStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${inspected.batteryPercent}%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = CyanElectric
                                    )
                                    Text(
                                        text = String.format(Locale.US, "%.1f°C", inspected.temperatureC),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (inspected.temperatureC > 42f) CoralAlert else AmberThermal
                                    )
                                    Text(
                                        text = "${inspected.voltageMv} mV",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = EmeraldVolt
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Thermal & Voltage Stability Summary
            item {
                val maxTemp = points.maxOfOrNull { it.temperatureC } ?: liveState.temperatureC
                val minVoltage = points.filter { it.voltageMv > 0 }.minOfOrNull { it.voltageMv } ?: liveState.voltageMv
                val maxVoltage = points.filter { it.voltageMv > 0 }.maxOfOrNull { it.voltageMv } ?: liveState.voltageMv

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Thermostat,
                                    contentDescription = "Peak temperature",
                                    tint = if (maxTemp > 42f) CoralAlert else AmberThermal,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Peak Temp", style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = String.format(Locale.US, "%.1f °C", maxTemp),
                                style = MaterialTheme.typography.titleLarge,
                                color = if (maxTemp > 42f) CoralAlert else AmberThermal
                            )
                            Text(
                                text = if (maxTemp > 42f) "Overheat detected" else "Safe thermal range",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.VerifiedUser,
                                    contentDescription = "Voltage stability",
                                    tint = if (liveState.isDuplicateChargerWarning) CoralAlert else EmeraldVolt,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Voltage Band (#18)", style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = "$minVoltage-$maxVoltage mV",
                                style = MaterialTheme.typography.titleMedium,
                                color = if (liveState.isDuplicateChargerWarning) CoralAlert else EmeraldVolt
                            )
                            Text(
                                text = if (liveState.isDuplicateChargerWarning) "Unstable charger!" else "Voltage stable",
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

@Composable
private fun DualTelemetryCanvas(
    points: List<TelemetryPointEntity>,
    selectedIndex: Int?,
    onSelectPoint: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val plotPoints = remember(points) {
        if (points.size == 1) listOf(points.first(), points.first()) else points
    }

    Canvas(
        modifier = modifier.pointerInput(plotPoints) {
            detectTapGestures { offset ->
                if (plotPoints.isNotEmpty() && size.width > 0) {
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    val idx = (fraction * (plotPoints.size - 1)).roundToInt().coerceIn(0, plotPoints.lastIndex)
                    onSelectPoint(idx.coerceAtMost(points.lastIndex))
                }
            }
        }
    ) {
        val w = size.width
        val h = size.height
        val padTop = 12.dp.toPx()
        val padBottom = 12.dp.toPx()
        val chartH = (h - padTop - padBottom).coerceAtLeast(1f)

        // Grid lines at 0%, 25%, 50%, 75%, 100%
        for (step in 0..4) {
            val y = padTop + chartH * (step / 4f)
            drawLine(
                color = ObsidianOutline.copy(alpha = 0.55f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx()
            )
        }

        // 42°C Danger reference line (Temp mapped 15°C..55°C)
        val tempMin = 15f
        val tempMax = 55f
        val dangerY = padTop + chartH * (1f - ((42f - tempMin) / (tempMax - tempMin)).coerceIn(0f, 1f))
        drawLine(
            color = CoralAlert.copy(alpha = 0.7f),
            start = Offset(0f, dangerY),
            end = Offset(w, dangerY),
            strokeWidth = 1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f))
        )

        val batteryPath = Path()
        val batteryFill = Path()
        val tempPath = Path()

        plotPoints.forEachIndexed { index, pt ->
            val x = if (plotPoints.size <= 1) 0f else w * (index.toFloat() / (plotPoints.size - 1))
            val batY = padTop + chartH * (1f - (pt.batteryPercent.coerceIn(0, 100) / 100f))
            val tempNorm = ((pt.temperatureC - tempMin) / (tempMax - tempMin)).coerceIn(0f, 1f)
            val tempY = padTop + chartH * (1f - tempNorm)

            if (index == 0) {
                batteryPath.moveTo(x, batY)
                batteryFill.moveTo(x, padTop + chartH)
                batteryFill.lineTo(x, batY)
                tempPath.moveTo(x, tempY)
            } else {
                batteryPath.lineTo(x, batY)
                batteryFill.lineTo(x, batY)
                tempPath.lineTo(x, tempY)
            }
            if (index == plotPoints.lastIndex) {
                batteryFill.lineTo(x, padTop + chartH)
                batteryFill.close()
            }
        }

        drawPath(
            path = batteryFill,
            brush = Brush.verticalGradient(
                colors = listOf(CyanElectric.copy(alpha = 0.28f), ObsidianBg.copy(alpha = 0.0f)),
                startY = padTop,
                endY = padTop + chartH
            )
        )
        drawPath(
            path = batteryPath,
            color = CyanElectric,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
        drawPath(
            path = tempPath,
            color = AmberThermal,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
        )

        val activeIdx = (selectedIndex ?: points.lastIndex).coerceIn(0, plotPoints.lastIndex)
        val selX = if (plotPoints.size <= 1) 0f else w * (activeIdx.toFloat() / (plotPoints.size - 1))
        val selPt = plotPoints[activeIdx]
        val selBatY = padTop + chartH * (1f - (selPt.batteryPercent.coerceIn(0, 100) / 100f))
        drawLine(
            color = Color.White.copy(alpha = 0.35f),
            start = Offset(selX, padTop),
            end = Offset(selX, padTop + chartH),
            strokeWidth = 1.dp.toPx()
        )
        drawCircle(color = CyanElectric, radius = 5.dp.toPx(), center = Offset(selX, selBatY))
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(modifier = Modifier.size(8.dp)) {
            drawCircle(color = color)
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
