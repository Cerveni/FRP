package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.diagnostics.BatteryHealthDiagnostics
import com.example.diagnostics.DeviceOverview
import com.example.diagnostics.LiveSensorReading
import com.example.diagnostics.SensorsDiagnostics
import com.example.diagnostics.StorageDiagnostics
import com.example.diagnostics.SystemHardwareDiagnosticsReader
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.MonoTelemetryStyle
import java.util.Locale

@Composable
fun BatteryHealthCard(battery: BatteryHealthDiagnostics) {
    val badgeTone = when {
        !battery.isPresent -> StatusTone.CRITICAL
        battery.isHealthy -> StatusTone.POSITIVE
        else -> StatusTone.WARNING
    }
    val progressColor = when {
        battery.levelPercent <= 15 -> CoralAlert
        battery.levelPercent <= 30 -> AmberWarning
        else -> MaterialTheme.colorScheme.primary
    }

    DiagnosticCard(
        title = "Battery Health & Power",
        icon = if (battery.statusLabel == "Charging") {
            Icons.Outlined.BatteryChargingFull
        } else {
            Icons.Outlined.BatteryFull
        },
        badgeText = battery.healthLabel.uppercase(),
        badgeTone = badgeTone
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${battery.levelPercent}% • ${battery.statusLabel}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = battery.powerSourceLabel,
                style = MonoTelemetryStyle,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            progress = { (battery.levelPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = progressColor,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
        Spacer(modifier = Modifier.height(12.dp))

        TelemetryRow(label = "Health State", value = battery.healthLabel)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Chemistry", value = battery.technology)
        battery.temperatureCelsius?.let { tempC ->
            val tempF = tempC * 9f / 5f + 32f
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(
                label = "Temperature",
                value = String.format(Locale.US, "%.1f °C (%.1f °F)", tempC, tempF)
            )
        }
        battery.voltageMv?.let { mv ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(
                label = "Voltage",
                value = String.format(Locale.US, "%d mV (%.2f V)", mv, mv / 1000f)
            )
        }
        battery.currentMa?.let { ma ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "Live Current", value = "$ma mA")
        }
        battery.chargeCounterMah?.let { mah ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "Charge Counter", value = "$mah mAh")
        }
        battery.cycleCount?.let { cycles ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "Cycle Count", value = "$cycles cycles")
        }
    }
}

@Composable
fun StorageAndMemoryCard(storage: StorageDiagnostics) {
    val storageRatio = if (storage.internalTotalBytes > 0L) {
        (storage.internalUsedBytes.toFloat() / storage.internalTotalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val ramRatio = if (storage.ramTotalBytes > 0L) {
        (storage.ramUsedBytes.toFloat() / storage.ramTotalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    DiagnosticCard(
        title = "Storage & System RAM",
        icon = Icons.Outlined.Storage,
        badgeText = if (storage.isLowMemory) "LOW RAM" else "NOMINAL",
        badgeTone = if (storage.isLowMemory) StatusTone.WARNING else StatusTone.POSITIVE
    ) {
        StorageProgressBlock(
            title = "Internal Storage",
            usedLabel = "${SystemHardwareDiagnosticsReader.formatBytes(storage.internalUsedBytes)} used",
            freeLabel = "${SystemHardwareDiagnosticsReader.formatBytes(storage.internalAvailableBytes)} free",
            totalLabel = SystemHardwareDiagnosticsReader.formatBytes(storage.internalTotalBytes),
            ratio = storageRatio,
            barColor = if (storageRatio > 0.9f) CoralAlert else MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        Spacer(modifier = Modifier.height(14.dp))

        StorageProgressBlock(
            title = "System Memory (RAM)",
            usedLabel = "${SystemHardwareDiagnosticsReader.formatBytes(storage.ramUsedBytes)} active",
            freeLabel = "${SystemHardwareDiagnosticsReader.formatBytes(storage.ramAvailableBytes)} available",
            totalLabel = SystemHardwareDiagnosticsReader.formatBytes(storage.ramTotalBytes),
            ratio = ramRatio,
            barColor = if (storage.isLowMemory) AmberWarning else EmeraldOk
        )
    }
}

@Composable
private fun StorageProgressBlock(
    title: String,
    usedLabel: String,
    freeLabel: String,
    totalLabel: String,
    ratio: Float,
    barColor: androidx.compose.ui.graphics.Color
) {
    val pct = (ratio * 100).toInt()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "$pct% of $totalLabel",
            style = MonoTelemetryStyle,
            color = MaterialTheme.colorScheme.primary
        )
    }
    Spacer(modifier = Modifier.height(8.dp))
    LinearProgressIndicator(
        progress = { ratio },
        modifier = Modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(4.dp)),
        color = barColor,
        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
    )
    Spacer(modifier = Modifier.height(6.dp))
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = usedLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = freeLabel,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SensorsDiagnosticCard(
    sensors: SensorsDiagnostics,
    isStreamActive: Boolean,
    liveReadings: Map<Int, LiveSensorReading>,
    onToggleStream: () -> Unit
) {
    var showAllSensors by rememberSaveable { mutableStateOf(false) }

    DiagnosticCard(
        title = "Sensors & Live Telemetry",
        icon = Icons.Outlined.Sensors,
        badgeText = "${sensors.totalCount} SENSORS",
        badgeTone = if (sensors.totalCount > 0) StatusTone.POSITIVE else StatusTone.WARNING
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            sensors.coreAvailability.forEach { item ->
                StatusBadge(
                    text = if (item.available) "${item.label.uppercase()} ✓" else "${item.label.uppercase()} ✕",
                    tone = if (item.available) StatusTone.POSITIVE else StatusTone.NEUTRAL
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TelemetryRow(
            label = "Total / Wake-Up",
            value = "${sensors.totalCount} detected (${sensors.wakeUpCount} wake-up)"
        )

        Spacer(modifier = Modifier.height(10.dp))

        ToolkitActionButton(
            text = if (isStreamActive) {
                stringResource(R.string.action_stop_sensor_stream)
            } else {
                stringResource(R.string.action_start_sensor_stream)
            },
            icon = if (isStreamActive) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
            testTag = "sensor_stream_toggle_button",
            emphasized = true,
            onClick = onToggleStream
        )

        AnimatedVisibility(visible = isStreamActive || liveReadings.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = if (isStreamActive) "LIVE SENSOR STREAM (ACTIVE)" else "LAST CAPTURED READINGS",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (liveReadings.isEmpty()) {
                        Text(
                            text = "Waiting for sensor events...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        liveReadings.values.sortedBy { it.label }.forEach { reading ->
                            TelemetryRow(
                                label = reading.label,
                                value = reading.formattedValue
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { showAllSensors = !showAllSensors }
                .testTag("toggle_all_sensors_button"),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "All Hardware & Virtual Sensors (${sensors.sensors.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    imageVector = if (showAllSensors) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (showAllSensors) "Collapse sensors list" else "Expand sensors list",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        AnimatedVisibility(visible = showAllSensors) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                sensors.sensors.forEach { sensor ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = sensor.name,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${sensor.typeLabel} • ${sensor.vendor}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "Power %.2f mA • Range %.2f • Wake-up: %s",
                                    sensor.powerMa,
                                    sensor.maxRange,
                                    if (sensor.isWakeUp) "Yes" else "No"
                                ),
                                style = MonoTelemetryStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HardwareOverviewCard(device: DeviceOverview) {
    DiagnosticCard(
        title = "${device.manufacturer} ${device.model}",
        icon = Icons.Outlined.Memory,
        badgeText = "Android ${device.androidRelease}",
        badgeTone = StatusTone.NEUTRAL
    ) {
        TelemetryRow(label = "Brand / Board", value = "${device.brand} / ${device.board}")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Hardware / CPU", value = "${device.hardware} (${device.cpuCores} cores)")
        device.socSummary?.let { soc ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "SoC Platform", value = soc)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Supported ABIs", value = device.abis)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Display", value = device.screenResolution)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Kernel", value = device.kernelVersion)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "API / Security", value = "API ${device.sdkInt} • ${device.securityPatch}")
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Bootloader", value = device.bootloader)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Radio / Baseband", value = device.radioVersion)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(label = "Build Display", value = device.buildDisplay)
    }
}
