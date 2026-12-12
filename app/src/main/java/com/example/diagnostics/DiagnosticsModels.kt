package com.example.diagnostics

enum class ToolkitDestination {
    DIAGNOSTICS,
    USB_OTG,
    CONNECTIVITY,
    RECOVERY
}

data class DeviceOverview(
    val manufacturer: String,
    val model: String,
    val brand: String,
    val board: String,
    val hardware: String,
    val socSummary: String?,
    val androidRelease: String,
    val sdkInt: Int,
    val buildDisplay: String,
    val securityPatch: String,
    val abis: String,
    val bootloader: String,
    val radioVersion: String,
    val cpuCores: Int,
    val kernelVersion: String,
    val screenResolution: String
)

data class BatteryHealthDiagnostics(
    val isPresent: Boolean,
    val levelPercent: Int,
    val statusLabel: String,
    val healthLabel: String,
    val isHealthy: Boolean,
    val powerSourceLabel: String,
    val technology: String,
    val temperatureCelsius: Float?,
    val voltageMv: Int?,
    val currentMa: Int?,
    val chargeCounterMah: Int?,
    val cycleCount: Int?
)

data class StorageDiagnostics(
    val internalTotalBytes: Long,
    val internalAvailableBytes: Long,
    val internalUsedBytes: Long,
    val ramTotalBytes: Long,
    val ramAvailableBytes: Long,
    val ramUsedBytes: Long,
    val isLowMemory: Boolean
)

data class SensorItemInfo(
    val name: String,
    val vendor: String,
    val type: Int,
    val typeLabel: String,
    val powerMa: Float,
    val maxRange: Float,
    val resolution: Float,
    val isWakeUp: Boolean
)

data class CoreSensorAvailability(
    val label: String,
    val available: Boolean
)

data class SensorsDiagnostics(
    val totalCount: Int,
    val wakeUpCount: Int,
    val coreAvailability: List<CoreSensorAvailability>,
    val sensors: List<SensorItemInfo>
)

data class LiveSensorReading(
    val sensorType: Int,
    val label: String,
    val formattedValue: String
)

data class UsbEndpointInfo(
    val addressHex: String,
    val directionLabel: String,
    val typeLabel: String,
    val maxPacketSizeBytes: Int,
    val interval: Int
)

data class UsbInterfaceInfo(
    val id: Int,
    val alternateSetting: Int,
    val name: String?,
    val classLabel: String,
    val subclassCode: Int,
    val protocolCode: Int,
    val isAdbInterface: Boolean,
    val endpoints: List<UsbEndpointInfo>
)

data class UsbDescriptorProbe(
    val usbVersionLabel: String,
    val bcdUsbHex: String,
    val maxPacketSize0: Int,
    val serialNumber: String?,
    val rawDescriptorBytes: Int,
    val probedAt: String
)

data class UsbDeviceInfo(
    val deviceId: Int,
    val deviceName: String,
    val vendorIdHex: String,
    val productIdHex: String,
    val vendorLookup: String?,
    val manufacturerLabel: String?,
    val productLabel: String,
    val versionLabel: String,
    val deviceClassLabel: String,
    val subclassCode: Int,
    val protocolCode: Int,
    val hasPermission: Boolean,
    val configurationCount: Int,
    val maxPowerMa: Int?,
    val isSelfPowered: Boolean?,
    val interfaces: List<UsbInterfaceInfo>
)

data class UsbAccessoryInfo(
    val manufacturer: String,
    val model: String,
    val description: String?,
    val version: String?,
    val uri: String?
)

data class UsbPowerRoleInfo(
    val pluggedSourceLabel: String,
    val isUsbCharging: Boolean,
    val isAcCharging: Boolean,
    val batteryStatusLabel: String,
    val batteryPercent: Int?,
    val batteryVoltageMv: Int?
)

data class UsbEventLogItem(
    val timestamp: String,
    val title: String,
    val detail: String,
    val isHighlight: Boolean = false
)

data class UsbDiagnostics(
    val hostSupported: Boolean,
    val accessorySupported: Boolean,
    val powerRole: UsbPowerRoleInfo,
    val attachedDevices: List<UsbDeviceInfo>,
    val attachedAccessories: List<UsbAccessoryInfo>,
    val adbGuidance: String
)

data class NetworkDiagnostics(
    val isConnected: Boolean,
    val transportType: String,
    val hasInternetCapability: Boolean,
    val isValidated: Boolean,
    val isUnmetered: Boolean,
    val downstreamKbps: Int?,
    val upstreamKbps: Int?,
    val privacyNote: String
)

data class BluetoothDiagnostics(
    val isSupported: Boolean,
    val isEnabled: Boolean,
    val requiresRuntimePermission: Boolean,
    val permissionGranted: Boolean,
    val bondedDevicesCount: Int?,
    val statusSummary: String
)

data class DiagnosticsSnapshot(
    val capturedAtFormatted: String,
    val device: DeviceOverview,
    val battery: BatteryHealthDiagnostics,
    val storage: StorageDiagnostics,
    val sensors: SensorsDiagnostics,
    val usb: UsbDiagnostics,
    val network: NetworkDiagnostics,
    val bluetooth: BluetoothDiagnostics
)

data class RecoveryResource(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
    val badge: String
)

data class FrpGuideTopic(
    val id: String,
    val title: String,
    val summary: String,
    val keyPoints: List<String>,
    val toneLabel: String
)

data class OemRecoveryGuideline(
    val id: String,
    val manufacturerName: String,
    val matchKeywords: List<String>,
    val lockMechanisms: String,
    val checklistSteps: List<String>,
    val officialSupportTitle: String,
    val officialSupportUrl: String,
    val secondaryLinkTitle: String? = null,
    val secondaryLinkUrl: String? = null
)

sealed interface DiagnosticsUiState {
    data object Loading : DiagnosticsUiState
    data class Ready(
        val snapshot: DiagnosticsSnapshot,
        val isRefreshing: Boolean = false
    ) : DiagnosticsUiState
    data class Error(val message: String) : DiagnosticsUiState
}
