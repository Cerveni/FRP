package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.diagnostics.DiagnosticsSnapshot
import com.example.diagnostics.LiveSensorReading
import com.example.diagnostics.SystemHardwareDiagnosticsReader
import com.example.ui.components.BatteryHealthCard
import com.example.ui.components.DiagnosticCard
import com.example.ui.components.HardwareOverviewCard
import com.example.ui.components.InfoCalloutBox
import com.example.ui.components.SectionHeader
import com.example.ui.components.SensorsDiagnosticCard
import com.example.ui.components.StatusBadge
import com.example.ui.components.StatusTone
import com.example.ui.components.StorageAndMemoryCard
import com.example.ui.components.TelemetryRow
import com.example.ui.components.ToolkitActionButton
import com.example.ui.components.ToolkitHeroHeader

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiagnosticsScreen(
    snapshot: DiagnosticsSnapshot,
    isRefreshing: Boolean,
    isSensorStreamActive: Boolean,
    liveSensorReadings: Map<Int, LiveSensorReading>,
    onToggleSensorStream: () -> Unit,
    onRefresh: () -> Unit,
    onShareReport: () -> Unit,
    onCopyReport: () -> Unit,
    onOpenUsbInspector: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            ToolkitHeroHeader(
                kicker = stringResource(R.string.brand_kicker),
                title = stringResource(R.string.brand_title),
                subtitle = stringResource(R.string.brand_subtitle),
                capturedAt = snapshot.capturedAtFormatted
            )
        }

        item {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatusBadge(
                    text = "BAT ${snapshot.battery.levelPercent}% ${snapshot.battery.healthLabel.uppercase()}",
                    tone = if (snapshot.battery.isHealthy) StatusTone.POSITIVE else StatusTone.WARNING
                )
                StatusBadge(
                    text = "${SystemHardwareDiagnosticsReader.formatBytes(snapshot.storage.internalAvailableBytes)} FREE",
                    tone = StatusTone.NEUTRAL
                )
                StatusBadge(
                    text = "${snapshot.sensors.totalCount} SENSORS",
                    tone = if (snapshot.sensors.totalCount > 0) StatusTone.POSITIVE else StatusTone.WARNING
                )
                StatusBadge(
                    text = "${snapshot.device.cpuCores} CORES • API ${snapshot.device.sdkInt}",
                    tone = StatusTone.NEUTRAL
                )
            }
        }

        item {
            SectionHeader(
                title = "Battery Health",
                icon = Icons.Outlined.BatteryChargingFull
            )
        }

        item {
            BatteryHealthCard(battery = snapshot.battery)
        }

        item {
            SectionHeader(
                title = "Storage & Memory",
                icon = Icons.Outlined.Storage
            )
        }

        item {
            StorageAndMemoryCard(storage = snapshot.storage)
        }

        item {
            SectionHeader(
                title = "Sensors Status",
                icon = Icons.Outlined.Sensors
            )
        }

        item {
            SensorsDiagnosticCard(
                sensors = snapshot.sensors,
                isStreamActive = isSensorStreamActive,
                liveReadings = liveSensorReadings,
                onToggleStream = onToggleSensorStream
            )
        }

        item {
            SectionHeader(
                title = "Hardware & System Info",
                icon = Icons.Outlined.PhoneAndroid
            )
        }

        item {
            HardwareOverviewCard(device = snapshot.device)
        }

        item {
            SectionHeader(
                title = "USB / OTG Quick Check",
                icon = Icons.Outlined.Usb
            )
        }

        item {
            DiagnosticCard(
                title = "USB Host & Cable Status",
                icon = Icons.Outlined.Usb,
                badgeText = "${snapshot.usb.attachedDevices.size} ATTACHED",
                badgeTone = if (snapshot.usb.attachedDevices.isNotEmpty()) StatusTone.POSITIVE else StatusTone.NEUTRAL
            ) {
                TelemetryRow(
                    label = "USB Host Mode",
                    value = if (snapshot.usb.hostSupported) "Supported (OTG)" else "Not reported"
                )
                TelemetryRow(
                    label = "Power Role",
                    value = snapshot.usb.powerRole.pluggedSourceLabel
                )
                Spacer(modifier = Modifier.height(10.dp))
                InfoCalloutBox(
                    text = "Open the USB / OTG tab to inspect connected peripherals, interfaces, endpoints, and live descriptors.",
                    icon = Icons.Outlined.Info,
                    tone = StatusTone.NEUTRAL
                )
                Spacer(modifier = Modifier.height(12.dp))
                ToolkitActionButton(
                    text = stringResource(R.string.action_open_usb_inspector),
                    icon = Icons.Outlined.Usb,
                    testTag = "open_usb_inspector_button",
                    emphasized = true,
                    onClick = onOpenUsbInspector
                )
            }
        }

        item {
            SectionHeader(
                title = "Diagnostic Tools",
                icon = Icons.Outlined.Refresh
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolkitActionButton(
                    text = if (isRefreshing) "Refreshing diagnostics..." else stringResource(R.string.action_refresh),
                    icon = Icons.Outlined.Refresh,
                    testTag = "refresh_button",
                    emphasized = true,
                    onClick = onRefresh
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolkitActionButton(
                        text = stringResource(R.string.action_share_report),
                        icon = Icons.Outlined.Share,
                        testTag = "share_report_button",
                        onClick = onShareReport,
                        modifier = Modifier.weight(1f)
                    )
                    ToolkitActionButton(
                        text = stringResource(R.string.action_copy_report),
                        icon = Icons.Outlined.ContentCopy,
                        testTag = "copy_report_button",
                        onClick = onCopyReport,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Text(
                text = stringResource(R.string.privacy_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
            )
        }
    }
}
