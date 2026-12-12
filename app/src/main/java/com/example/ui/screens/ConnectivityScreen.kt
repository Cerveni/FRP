package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SettingsBluetooth
import androidx.compose.material.icons.outlined.SignalWifiOff
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.diagnostics.DiagnosticsSnapshot
import com.example.ui.components.DiagnosticCard
import com.example.ui.components.InfoCalloutBox
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusTone
import com.example.ui.components.TelemetryRow
import com.example.ui.components.ToolkitActionButton

@Composable
fun ConnectivityScreen(
    snapshot: DiagnosticsSnapshot,
    onRefresh: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val network = snapshot.network
    val bluetooth = snapshot.bluetooth

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "Wireless Diagnostics",
                icon = Icons.Outlined.Wifi
            )
        }

        item {
            DiagnosticCard(
                title = "Network Connectivity",
                icon = if (network.isConnected) Icons.Outlined.Wifi else Icons.Outlined.SignalWifiOff,
                badgeText = when {
                    network.isValidated -> "VALIDATED"
                    network.isConnected -> "LIMITED"
                    else -> "OFFLINE"
                },
                badgeTone = when {
                    network.isValidated -> StatusTone.POSITIVE
                    network.isConnected -> StatusTone.WARNING
                    else -> StatusTone.CRITICAL
                }
            ) {
                TelemetryRow(label = "Transport", value = network.transportType)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TelemetryRow(
                    label = "Internet Capability",
                    value = if (network.hasInternetCapability) "Available" else "Unavailable"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TelemetryRow(
                    label = "Validated Internet",
                    value = if (network.isValidated) "Yes" else "Not confirmed"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TelemetryRow(
                    label = "Metered Status",
                    value = when {
                        !network.isConnected -> "N/A"
                        network.isUnmetered -> "Unmetered"
                        else -> "Metered"
                    }
                )
                if (network.downstreamKbps != null || network.upstreamKbps != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    TelemetryRow(
                        label = "Link Bandwidth",
                        value = "↓ ${network.downstreamKbps ?: 0} kbps / ↑ ${network.upstreamKbps ?: 0} kbps"
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                InfoCalloutBox(
                    text = network.privacyNote,
                    icon = Icons.Outlined.Info,
                    tone = StatusTone.NEUTRAL
                )

                Spacer(modifier = Modifier.height(12.dp))

                ToolkitActionButton(
                    text = stringResource(R.string.action_wifi_settings),
                    icon = Icons.Outlined.Wifi,
                    testTag = "wifi_settings_button",
                    onClick = onOpenWifiSettings
                )
            }
        }

        item {
            DiagnosticCard(
                title = "Bluetooth Radio",
                icon = if (bluetooth.isEnabled) Icons.Outlined.Bluetooth else Icons.Outlined.BluetoothDisabled,
                badgeText = when {
                    !bluetooth.isSupported -> "UNSUPPORTED"
                    !bluetooth.permissionGranted -> "PERMISSION"
                    bluetooth.isEnabled -> "ENABLED"
                    else -> "DISABLED"
                },
                badgeTone = when {
                    !bluetooth.isSupported -> StatusTone.CRITICAL
                    !bluetooth.permissionGranted -> StatusTone.WARNING
                    bluetooth.isEnabled -> StatusTone.POSITIVE
                    else -> StatusTone.NEUTRAL
                }
            ) {
                TelemetryRow(
                    label = "Hardware Support",
                    value = if (bluetooth.isSupported) "Supported" else "Not supported"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TelemetryRow(
                    label = "Radio State",
                    value = when {
                        !bluetooth.isSupported -> "Unavailable"
                        !bluetooth.permissionGranted -> "Permission required"
                        bluetooth.isEnabled -> "Enabled"
                        else -> "Disabled"
                    }
                )
                if (bluetooth.bondedDevicesCount != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    TelemetryRow(
                        label = "Paired Devices",
                        value = bluetooth.bondedDevicesCount.toString()
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                InfoCalloutBox(
                    text = bluetooth.statusSummary,
                    icon = if (bluetooth.permissionGranted) Icons.Outlined.Info else Icons.Outlined.Security,
                    tone = if (bluetooth.permissionGranted) StatusTone.NEUTRAL else StatusTone.WARNING
                )

                Spacer(modifier = Modifier.height(12.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (bluetooth.isSupported && !bluetooth.permissionGranted) {
                        ToolkitActionButton(
                            text = stringResource(R.string.action_grant_bluetooth),
                            icon = Icons.Outlined.Security,
                            testTag = "bluetooth_permission_button",
                            emphasized = true,
                            onClick = onRequestBluetoothPermission
                        )
                    }
                    ToolkitActionButton(
                        text = stringResource(R.string.action_bluetooth_settings),
                        icon = Icons.Outlined.SettingsBluetooth,
                        testTag = "bluetooth_settings_button",
                        onClick = onOpenBluetoothSettings
                    )
                }
            }
        }

        item {
            ToolkitActionButton(
                text = stringResource(R.string.action_refresh),
                icon = Icons.Outlined.Refresh,
                testTag = "connectivity_refresh_button",
                onClick = onRefresh
            )
        }

        item {
            Text(
                text = stringResource(R.string.privacy_notice),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
    }
}
