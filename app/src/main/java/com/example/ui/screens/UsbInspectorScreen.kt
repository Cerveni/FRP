package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Cable
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeveloperMode
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Usb
import androidx.compose.material.icons.outlined.UsbOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.diagnostics.DiagnosticsSnapshot
import com.example.diagnostics.UsbAccessoryInfo
import com.example.diagnostics.UsbDescriptorProbe
import com.example.diagnostics.UsbDeviceInfo
import com.example.diagnostics.UsbEventLogItem
import com.example.ui.components.DiagnosticCard
import com.example.ui.components.InfoCalloutBox
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.StatusTone
import com.example.ui.components.TelemetryRow
import com.example.ui.components.ToolkitActionButton
import com.example.ui.theme.MonoTelemetryStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsbInspectorScreen(
    snapshot: DiagnosticsSnapshot,
    usbProbes: Map<String, UsbDescriptorProbe>,
    usbEvents: List<UsbEventLogItem>,
    isRefreshing: Boolean,
    onRescanUsb: () -> Unit,
    onRequestUsbPermission: (String) -> Unit,
    onProbeUsbDevice: (String) -> Unit,
    onClearEventLog: () -> Unit,
    onOpenUsbSettings: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    modifier: Modifier = Modifier
) {
    val usb = snapshot.usb
    val power = usb.powerRole

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionHeader(
                title = "USB & OTG Host Capabilities",
                icon = Icons.Outlined.Cable
            )
        }

        item {
            DiagnosticCard(
                title = "Port, Cable & Host Matrix",
                icon = Icons.Outlined.Usb,
                badgeText = if (usb.hostSupported) "OTG HOST READY" else "NO HOST MODE",
                badgeTone = if (usb.hostSupported) StatusTone.POSITIVE else StatusTone.WARNING
            ) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusBadge(
                        text = if (usb.hostSupported) "HOST SUPPORTED" else "HOST UNSUPPORTED",
                        tone = if (usb.hostSupported) StatusTone.POSITIVE else StatusTone.CRITICAL
                    )
                    StatusBadge(
                        text = if (usb.accessorySupported) "AOA ACCESSORY READY" else "NO AOA",
                        tone = if (usb.accessorySupported) StatusTone.NEUTRAL else StatusTone.WARNING
                    )
                    StatusBadge(
                        text = "${usb.attachedDevices.size} PERIPHERAL(S)",
                        tone = if (usb.attachedDevices.isNotEmpty()) StatusTone.POSITIVE else StatusTone.NEUTRAL
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                TelemetryRow(
                    label = "USB Host Feature",
                    value = if (usb.hostSupported) "android.hardware.usb.host" else "Not declared"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TelemetryRow(
                    label = "USB Accessory Feature",
                    value = if (usb.accessorySupported) "android.hardware.usb.accessory" else "Not declared"
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TelemetryRow(
                    label = "Cable / Power Role",
                    value = power.pluggedSourceLabel
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                TelemetryRow(
                    label = "Power Telemetry",
                    value = buildString {
                        append(power.batteryStatusLabel)
                        power.batteryPercent?.let { append(" • $it%") }
                        power.batteryVoltageMv?.let { append(" • $it mV") }
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                val roleHint = when {
                    usb.attachedDevices.isNotEmpty() ->
                        "Active USB Host session detected. Expand a peripheral below to inspect interfaces, endpoints, or request read-only descriptor access."
                    power.isUsbCharging ->
                        "Device is receiving power from a downstream USB host port (PC or hub). To test an OTG cable/peripheral, connect via an OTG adapter so the phone acts as USB host."
                    power.isAcCharging ->
                        "AC/PD charging detected with no host peripherals enumerated. If using a hub or cable with passthrough power, verify OTG data pins and host support."
                    !usb.hostSupported ->
                        "This hardware or system profile does not report USB Host (OTG) support, so external USB peripherals cannot be enumerated."
                    else ->
                        "No peripherals detected yet. Connect a USB flash drive, keyboard, hub, or serial adapter using an OTG cable/adapter, then tap Rescan USB bus."
                }

                InfoCalloutBox(
                    text = roleHint,
                    icon = if (usb.attachedDevices.isNotEmpty()) Icons.Outlined.CheckCircle else Icons.Outlined.Bolt,
                    tone = if (usb.attachedDevices.isNotEmpty()) StatusTone.POSITIVE else StatusTone.NEUTRAL
                )

                Spacer(modifier = Modifier.height(12.dp))

                ToolkitActionButton(
                    text = if (isRefreshing) "Scanning USB bus..." else stringResource(R.string.action_rescan_usb),
                    icon = Icons.Outlined.Refresh,
                    testTag = "usb_rescan_button",
                    emphasized = true,
                    onClick = onRescanUsb
                )
            }
        }

        item {
            SectionHeader(
                title = "Connected Peripherals (${usb.attachedDevices.size})",
                icon = Icons.Outlined.Memory
            )
        }

        if (usb.attachedDevices.isEmpty()) {
            item {
                DiagnosticCard(
                    title = "No USB Peripherals Enumerated",
                    icon = Icons.Outlined.UsbOff,
                    badgeText = "IDLE",
                    badgeTone = StatusTone.NEUTRAL
                ) {
                    Text(
                        text = "Android's UsbManager currently reports 0 attached host devices.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "• Check that your OTG adapter supports data (not charge-only).\n• Some OEMs require enabling OTG Storage/Connection in system Settings.\n• High-draw drives may require a powered USB hub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(usb.attachedDevices, key = { it.deviceName }) { device ->
                UsbPeripheralInspectorCard(
                    device = device,
                    probe = usbProbes[device.deviceName],
                    onRequestPermission = { onRequestUsbPermission(device.deviceName) },
                    onProbeDescriptors = { onProbeUsbDevice(device.deviceName) }
                )
            }
        }

        if (usb.attachedAccessories.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "USB Accessories (${usb.attachedAccessories.size})",
                    icon = Icons.Outlined.Usb
                )
            }
            items(usb.attachedAccessories, key = { "${it.manufacturer}_${it.model}" }) { accessory ->
                UsbAccessoryCard(accessory = accessory)
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionHeader(
                    title = "USB Bus Event Log",
                    icon = Icons.Outlined.History,
                    modifier = Modifier.weight(1f)
                )
                if (usbEvents.isNotEmpty()) {
                    TextButton(
                        onClick = onClearEventLog,
                        modifier = Modifier.testTag("usb_clear_log_button")
                    ) {
                        Text("Clear")
                    }
                }
            }
        }

        item {
            DiagnosticCard(
                title = "Live Attach & Permission Events",
                icon = Icons.Outlined.History,
                badgeText = "${usbEvents.size} EVENTS",
                badgeTone = StatusTone.NEUTRAL
            ) {
                if (usbEvents.isEmpty()) {
                    Text(
                        text = "Bus events will appear here when USB devices or accessories attach, detach, or change permission state.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        usbEvents.take(8).forEachIndexed { idx, event ->
                            if (idx > 0) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = event.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (event.isHighlight) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = event.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = event.timestamp,
                                    style = MonoTelemetryStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            DiagnosticCard(
                title = "System USB & ADB Controls",
                icon = Icons.Outlined.Settings
            ) {
                InfoCalloutBox(
                    text = usb.adbGuidance,
                    icon = Icons.Outlined.Info,
                    tone = StatusTone.NEUTRAL
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToolkitActionButton(
                        text = stringResource(R.string.action_usb_settings),
                        icon = Icons.Outlined.Settings,
                        testTag = "usb_inspector_settings_button",
                        onClick = onOpenUsbSettings
                    )
                    ToolkitActionButton(
                        text = stringResource(R.string.action_dev_options),
                        icon = Icons.Outlined.DeveloperMode,
                        testTag = "usb_inspector_dev_options_button",
                        onClick = onOpenDeveloperOptions
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UsbPeripheralInspectorCard(
    device: UsbDeviceInfo,
    probe: UsbDescriptorProbe?,
    onRequestPermission: () -> Unit,
    onProbeDescriptors: () -> Unit
) {
    var expandedInterfaces by rememberSaveable(device.deviceName) { mutableStateOf(false) }

    DiagnosticCard(
        title = device.productLabel,
        icon = Icons.Outlined.Usb,
        badgeText = if (device.hasPermission) "PERMITTED" else "LOCKED",
        badgeTone = if (device.hasPermission) StatusTone.POSITIVE else StatusTone.WARNING
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatusBadge(
                text = "${device.vendorIdHex}:${device.productIdHex}",
                tone = StatusTone.NEUTRAL
            )
            device.vendorLookup?.let { vendor ->
                StatusBadge(text = vendor.uppercase(), tone = StatusTone.POSITIVE)
            }
            if (device.interfaces.any { it.isAdbInterface }) {
                StatusBadge(text = "ADB INTERFACE", tone = StatusTone.WARNING)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        TelemetryRow(label = "Device Node", value = device.deviceName)
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(
            label = "Device Class",
            value = "${device.deviceClassLabel} (${device.subclassCode}/${device.protocolCode})"
        )
        device.manufacturerLabel?.let { mfg ->
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "Manufacturer", value = mfg, monospaceValue = false)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
        TelemetryRow(
            label = "USB Spec / Configs",
            value = "${device.versionLabel} • ${device.configurationCount} config(s)"
        )
        if (device.maxPowerMa != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            val powerMode = when (device.isSelfPowered) {
                true -> "Self-powered"
                false -> "Bus-powered"
                null -> "Unknown"
            }
            TelemetryRow(
                label = "Power Budget",
                value = "${device.maxPowerMa} mA • $powerMode"
            )
        }

        if (probe != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(
                        text = "LIVE DESCRIPTOR PROBE (${probe.probedAt})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    TelemetryRow(label = "USB Link Spec", value = "${probe.usbVersionLabel} (${probe.bcdUsbHex})")
                    TelemetryRow(label = "EP0 Max Packet", value = "${probe.maxPacketSize0} bytes")
                    TelemetryRow(label = "Raw Descriptors", value = "${probe.rawDescriptorBytes} bytes")
                    probe.serialNumber?.let { serial ->
                        TelemetryRow(label = "Serial Number", value = serial)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!device.hasPermission) {
            ToolkitActionButton(
                text = stringResource(R.string.action_request_usb_permission),
                icon = Icons.Outlined.LockOpen,
                testTag = "usb_request_permission_${device.deviceId}",
                emphasized = true,
                onClick = onRequestPermission
            )
        } else {
            ToolkitActionButton(
                text = stringResource(R.string.action_probe_usb_descriptors),
                icon = Icons.Outlined.Memory,
                testTag = "usb_probe_descriptors_${device.deviceId}",
                emphasized = probe == null,
                onClick = onProbeDescriptors
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { expandedInterfaces = !expandedInterfaces }
                .testTag("usb_toggle_interfaces_${device.deviceId}"),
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
                    text = "Interfaces & Endpoints (${device.interfaces.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Icon(
                    imageVector = if (expandedInterfaces) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = if (expandedInterfaces) "Collapse interfaces" else "Expand interfaces",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        AnimatedVisibility(visible = expandedInterfaces) {
            Column(
                modifier = Modifier.padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                device.interfaces.forEach { intf ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Interface #${intf.id} • ${intf.classLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (intf.isAdbInterface) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "alt ${intf.alternateSetting}",
                                    style = MonoTelemetryStyle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (intf.name != null) {
                                Text(
                                    text = intf.name,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "Subclass ${intf.subclassCode} • Protocol ${intf.protocolCode} • ${intf.endpoints.size} endpoint(s)",
                                style = MonoTelemetryStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            intf.endpoints.forEach { ep ->
                                Text(
                                    text = "  • EP ${ep.addressHex} ${ep.directionLabel} • ${ep.typeLabel} • ${ep.maxPacketSizeBytes}B",
                                    style = MonoTelemetryStyle,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsbAccessoryCard(accessory: UsbAccessoryInfo) {
    DiagnosticCard(
        title = accessory.model,
        icon = Icons.Outlined.Cable,
        badgeText = "ACCESSORY",
        badgeTone = StatusTone.POSITIVE
    ) {
        TelemetryRow(label = "Manufacturer", value = accessory.manufacturer, monospaceValue = false)
        accessory.version?.let {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "Version", value = it)
        }
        accessory.description?.let {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "Description", value = it, monospaceValue = false)
        }
        accessory.uri?.let {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
            TelemetryRow(label = "Support URI", value = it)
        }
    }
}
