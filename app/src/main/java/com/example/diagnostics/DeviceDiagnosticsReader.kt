package com.example.diagnostics

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DeviceDiagnosticsReader(private val context: Context) {

    private val systemReader = SystemHardwareDiagnosticsReader(context)

    fun captureSnapshot(): DiagnosticsSnapshot {
        val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        return DiagnosticsSnapshot(
            capturedAtFormatted = timestamp,
            device = systemReader.readDeviceOverview(),
            battery = systemReader.readBatteryHealth(),
            storage = systemReader.readStorageDiagnostics(),
            sensors = systemReader.readSensorsDiagnostics(),
            usb = readUsbDiagnostics(),
            network = readNetworkDiagnostics(),
            bluetooth = readBluetoothDiagnostics()
        )
    }

    fun readUsbDiagnostics(): UsbDiagnostics {
        val pm = context.packageManager
        val hostSupported = pm.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
        val accessorySupported = pm.hasSystemFeature(PackageManager.FEATURE_USB_ACCESSORY)
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager

        val devices = usbManager?.deviceList?.values.orEmpty()
            .sortedBy { it.deviceName }
            .map { device ->
                val hasPerm = runCatching { usbManager?.hasPermission(device) == true }.getOrDefault(false)
                device.toUsbDeviceInfo(hasPermission = hasPerm)
            }

        val accessories = usbManager?.accessoryList.orEmpty()
            .map { acc -> acc.toUsbAccessoryInfo() }

        return UsbDiagnostics(
            hostSupported = hostSupported,
            accessorySupported = accessorySupported,
            powerRole = readUsbPowerRole(),
            attachedDevices = devices,
            attachedAccessories = accessories,
            adbGuidance = "Android does not expose host-side ADB control to ordinary apps. Enable USB debugging in Developer options and connect to an authorized computer."
        )
    }

    fun readUsbPowerRole(): UsbPowerRoleInfo {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()

        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }

        val pluggedLabel = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Port (SDP / CDP)"
            BatteryManager.BATTERY_PLUGGED_AC -> "AC / USB-PD Charger"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless Charger"
            BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock Connector"
            0 -> "Unplugged / Host Sourcing"
            else -> "External Power ($plugged)"
        }

        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }

        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else null

        return UsbPowerRoleInfo(
            pluggedSourceLabel = pluggedLabel,
            isUsbCharging = plugged == BatteryManager.BATTERY_PLUGGED_USB,
            isAcCharging = plugged == BatteryManager.BATTERY_PLUGGED_AC,
            batteryStatusLabel = statusLabel,
            batteryPercent = percent,
            batteryVoltageMv = voltageMv
        )
    }

    fun probeDeviceDescriptor(device: UsbDevice): UsbDescriptorProbe? {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return null
        if (!usbManager.hasPermission(device)) return null
        val connection = usbManager.openDevice(device) ?: return null
        return try {
            val raw = connection.rawDescriptors
            val serial = runCatching { connection.serial }.getOrNull()?.takeIf { it.isNotBlank() }
            val timestamp = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
            parseDeviceDescriptor(rawDescriptors = raw, serialNumber = serial, probedAt = timestamp)
        } finally {
            runCatching { connection.close() }
        }
    }

    fun readNetworkDiagnostics(): NetworkDiagnostics {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }

        if (activeNetwork == null || caps == null) {
            return NetworkDiagnostics(
                isConnected = false,
                transportType = "No active network",
                hasInternetCapability = false,
                isValidated = false,
                isUnmetered = false,
                downstreamKbps = null,
                upstreamKbps = null,
                privacyNote = "SSID details may be hidden by Android unless location-related permissions and system conditions are met."
            )
        }

        val transport = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
            else -> "Other"
        }

        val downstream = caps.linkDownstreamBandwidthKbps.takeIf { it > 0 }
        val upstream = caps.linkUpstreamBandwidthKbps.takeIf { it > 0 }

        return NetworkDiagnostics(
            isConnected = true,
            transportType = transport,
            hasInternetCapability = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
            isUnmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED),
            downstreamKbps = downstream,
            upstreamKbps = upstream,
            privacyNote = "SSID details may be hidden by Android unless location-related permissions and system conditions are met."
        )
    }

    @SuppressLint("MissingPermission")
    fun readBluetoothDiagnostics(): BluetoothDiagnostics {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = manager?.adapter
            ?: return BluetoothDiagnostics(
                isSupported = false,
                isEnabled = false,
                requiresRuntimePermission = false,
                permissionGranted = true,
                bondedDevicesCount = null,
                statusSummary = "Bluetooth hardware is not supported on this device."
            )

        val requiresRuntime = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        val granted = if (requiresRuntime) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        if (!granted) {
            return BluetoothDiagnostics(
                isSupported = true,
                isEnabled = false,
                requiresRuntimePermission = true,
                permissionGranted = false,
                bondedDevicesCount = null,
                statusSummary = "Nearby devices permission is required on Android 12+ to inspect Bluetooth radio and paired device status."
            )
        }

        return try {
            val enabled = adapter.isEnabled
            val bondedCount = if (enabled) adapter.bondedDevices?.size else null
            BluetoothDiagnostics(
                isSupported = true,
                isEnabled = enabled,
                requiresRuntimePermission = requiresRuntime,
                permissionGranted = true,
                bondedDevicesCount = bondedCount,
                statusSummary = "Nearby-device scanning is not started automatically; Android requires runtime permissions and user consent."
            )
        } catch (_: SecurityException) {
            BluetoothDiagnostics(
                isSupported = true,
                isEnabled = false,
                requiresRuntimePermission = requiresRuntime,
                permissionGranted = false,
                bondedDevicesCount = null,
                statusSummary = "Permission required to read Bluetooth state. Grant Nearby devices permission when prompted."
            )
        }
    }

    private fun UsbDevice.toUsbDeviceInfo(hasPermission: Boolean): UsbDeviceInfo {
        val vid = String.format(Locale.US, "0x%04X", vendorId)
        val pid = String.format(Locale.US, "0x%04X", productId)
        val vendorKnown = lookupUsbVendor(vendorId)
        val manufacturer = manufacturerName?.takeIf { it.isNotBlank() }
        val product = productName?.takeIf { it.isNotBlank() }
            ?: manufacturer
            ?: vendorKnown?.let { "$it USB Device" }
            ?: "USB Peripheral"

        val firstConfig = if (configurationCount > 0) runCatching { getConfiguration(0) }.getOrNull() else null
        val interfaces = (0 until interfaceCount).map { idx ->
            getInterface(idx).toUsbInterfaceInfo()
        }

        return UsbDeviceInfo(
            deviceId = deviceId,
            deviceName = deviceName,
            vendorIdHex = vid,
            productIdHex = pid,
            vendorLookup = vendorKnown,
            manufacturerLabel = manufacturer,
            productLabel = product,
            versionLabel = version.orEmpty().ifBlank { "N/A" },
            deviceClassLabel = usbClassLabel(deviceClass),
            subclassCode = deviceSubclass,
            protocolCode = deviceProtocol,
            hasPermission = hasPermission,
            configurationCount = configurationCount,
            maxPowerMa = firstConfig?.maxPower,
            isSelfPowered = firstConfig?.isSelfPowered,
            interfaces = interfaces
        )
    }

    private fun UsbInterface.toUsbInterfaceInfo(): UsbInterfaceInfo {
        val endpoints = (0 until endpointCount).map { idx ->
            getEndpoint(idx).toUsbEndpointInfo()
        }
        val adbDetected = interfaceClass == UsbConstants.USB_CLASS_VENDOR_SPEC &&
            interfaceSubclass == 66 &&
            interfaceProtocol == 1
        return UsbInterfaceInfo(
            id = id,
            alternateSetting = alternateSetting,
            name = name?.takeIf { it.isNotBlank() },
            classLabel = if (adbDetected) "ADB Bridge (Vendor)" else usbClassLabel(interfaceClass),
            subclassCode = interfaceSubclass,
            protocolCode = interfaceProtocol,
            isAdbInterface = adbDetected,
            endpoints = endpoints
        )
    }

    private fun UsbEndpoint.toUsbEndpointInfo(): UsbEndpointInfo {
        val directionLabel = if (direction == UsbConstants.USB_DIR_IN) "IN (Device→Host)" else "OUT (Host→Device)"
        val typeLabel = when (type) {
            UsbConstants.USB_ENDPOINT_XFER_CONTROL -> "CONTROL"
            UsbConstants.USB_ENDPOINT_XFER_ISOC -> "ISOCHRONOUS"
            UsbConstants.USB_ENDPOINT_XFER_BULK -> "BULK"
            UsbConstants.USB_ENDPOINT_XFER_INT -> "INTERRUPT"
            else -> "TYPE $type"
        }
        return UsbEndpointInfo(
            addressHex = String.format(Locale.US, "0x%02X", address),
            directionLabel = directionLabel,
            typeLabel = typeLabel,
            maxPacketSizeBytes = maxPacketSize,
            interval = interval
        )
    }

    private fun UsbAccessory.toUsbAccessoryInfo(): UsbAccessoryInfo = UsbAccessoryInfo(
        manufacturer = manufacturer.orEmpty().ifBlank { "Unknown" },
        model = model.orEmpty().ifBlank { "USB Accessory" },
        description = description?.takeIf { it.isNotBlank() },
        version = version?.takeIf { it.isNotBlank() },
        uri = uri?.takeIf { it.isNotBlank() }
    )

    companion object {
        fun usbClassLabel(usbClass: Int): String = when (usbClass) {
            UsbConstants.USB_CLASS_PER_INTERFACE -> "Interface-Defined"
            UsbConstants.USB_CLASS_AUDIO -> "Audio"
            UsbConstants.USB_CLASS_COMM -> "Communications (CDC)"
            UsbConstants.USB_CLASS_HID -> "Human Interface (HID)"
            UsbConstants.USB_CLASS_PHYSICA -> "Physical"
            UsbConstants.USB_CLASS_STILL_IMAGE -> "Still Imaging (PTP/MTP)"
            UsbConstants.USB_CLASS_PRINTER -> "Printer"
            UsbConstants.USB_CLASS_MASS_STORAGE -> "Mass Storage"
            UsbConstants.USB_CLASS_HUB -> "USB Hub"
            UsbConstants.USB_CLASS_CDC_DATA -> "CDC Data"
            UsbConstants.USB_CLASS_CSCID -> "Smart Card"
            UsbConstants.USB_CLASS_CONTENT_SEC -> "Content Security"
            UsbConstants.USB_CLASS_VIDEO -> "Video (UVC)"
            UsbConstants.USB_CLASS_WIRELESS_CONTROLLER -> "Wireless Controller"
            UsbConstants.USB_CLASS_MISC -> "Miscellaneous"
            UsbConstants.USB_CLASS_APP_SPEC -> "Application-Specific"
            UsbConstants.USB_CLASS_VENDOR_SPEC -> "Vendor-Specific"
            else -> "Class $usbClass"
        }

        fun lookupUsbVendor(vendorId: Int): String? = when (vendorId) {
            0x0403 -> "FTDI"
            0x045E -> "Microsoft"
            0x046D -> "Logitech"
            0x04E8 -> "Samsung"
            0x054C -> "Sony"
            0x05AC -> "Apple"
            0x05C6 -> "Qualcomm"
            0x067B -> "Prolific"
            0x0781 -> "SanDisk"
            0x0951 -> "Kingston"
            0x0B05 -> "ASUS"
            0x0B95 -> "ASIX Electronics"
            0x0BDA -> "Realtek"
            0x0E8D -> "MediaTek"
            0x10C4 -> "Silicon Labs"
            0x12D1 -> "Huawei"
            0x1532 -> "Razer"
            0x17EF -> "Lenovo"
            0x18D1 -> "Google"
            0x1A86 -> "QinHeng (CH340/CH341)"
            0x2109 -> "VIA Labs (USB Hub)"
            0x22B8 -> "Motorola"
            0x2341 -> "Arduino"
            0x2717 -> "Xiaomi"
            0x2A70 -> "OnePlus"
            0x413C -> "Dell"
            0x8087 -> "Intel"
            else -> null
        }

        fun parseDeviceDescriptor(
            rawDescriptors: ByteArray?,
            serialNumber: String?,
            probedAt: String
        ): UsbDescriptorProbe? {
            if (rawDescriptors == null || rawDescriptors.size < 18) return null
            val descriptorLen = rawDescriptors[0].toInt() and 0xFF
            val descriptorType = rawDescriptors[1].toInt() and 0xFF
            if (descriptorLen < 18 || descriptorType != 0x01) return null

            val bcdLow = rawDescriptors[2].toInt() and 0xFF
            val bcdHigh = rawDescriptors[3].toInt() and 0xFF
            val bcdUsb = (bcdHigh shl 8) or bcdLow
            val major = bcdHigh
            val minorTens = (bcdLow shr 4) and 0x0F
            val minorOnes = bcdLow and 0x0F
            val bcdHex = String.format(Locale.US, "0x%04X", bcdUsb)
            val versionLabel = when {
                bcdUsb >= 0x0320 -> "USB $major.$minorTens$minorOnes (SuperSpeed+)"
                bcdUsb >= 0x0300 -> "USB $major.$minorTens$minorOnes (SuperSpeed)"
                bcdUsb >= 0x0200 -> "USB $major.$minorTens$minorOnes (High-Speed)"
                bcdUsb >= 0x0110 -> "USB $major.$minorTens$minorOnes (Full-Speed)"
                else -> "USB $major.$minorTens$minorOnes"
            }
            val rawMaxPacket0 = rawDescriptors[7].toInt() and 0xFF
            val maxPacket0 = if (bcdUsb >= 0x0300 && rawMaxPacket0 in 1..12) {
                1 shl rawMaxPacket0
            } else {
                rawMaxPacket0
            }

            return UsbDescriptorProbe(
                usbVersionLabel = versionLabel,
                bcdUsbHex = bcdHex,
                maxPacketSize0 = maxPacket0,
                serialNumber = serialNumber,
                rawDescriptorBytes = rawDescriptors.size,
                probedAt = probedAt
            )
        }

        fun formatShareableReport(snapshot: DiagnosticsSnapshot): String = buildString {
            appendLine("ANDROID RECOVERY TOOLKIT DIAGNOSTIC REPORT")
            appendLine("Captured: ${snapshot.capturedAtFormatted}")
            appendLine()
            appendLine("[DEVICE & HARDWARE]")
            appendLine("Model: ${snapshot.device.manufacturer} ${snapshot.device.model}")
            appendLine("Android: ${snapshot.device.androidRelease} (API ${snapshot.device.sdkInt})")
            appendLine("Hardware / Board: ${snapshot.device.hardware} / ${snapshot.device.board} (${snapshot.device.cpuCores} cores)")
            snapshot.device.socSummary?.let { appendLine("SoC: $it") }
            appendLine("Build: ${snapshot.device.buildDisplay}")
            appendLine("Security patch: ${snapshot.device.securityPatch}")
            appendLine("Kernel: ${snapshot.device.kernelVersion}")
            appendLine("ABIs: ${snapshot.device.abis}")
            appendLine()
            appendLine("[BATTERY HEALTH]")
            appendLine("Health: ${snapshot.battery.healthLabel} (${snapshot.battery.levelPercent}%, ${snapshot.battery.statusLabel})")
            appendLine("Source / Tech: ${snapshot.battery.powerSourceLabel} • ${snapshot.battery.technology}")
            snapshot.battery.temperatureCelsius?.let { appendLine("Temperature: ${String.format(Locale.US, "%.1f °C", it)}") }
            snapshot.battery.voltageMv?.let { appendLine("Voltage: $it mV") }
            snapshot.battery.cycleCount?.let { appendLine("Cycle count: $it") }
            appendLine()
            appendLine("[STORAGE & MEMORY]")
            appendLine("Internal Storage: ${SystemHardwareDiagnosticsReader.formatBytes(snapshot.storage.internalAvailableBytes)} free / ${SystemHardwareDiagnosticsReader.formatBytes(snapshot.storage.internalTotalBytes)} total")
            appendLine("RAM: ${SystemHardwareDiagnosticsReader.formatBytes(snapshot.storage.ramAvailableBytes)} free / ${SystemHardwareDiagnosticsReader.formatBytes(snapshot.storage.ramTotalBytes)} total")
            appendLine()
            appendLine("[SENSORS]")
            appendLine("Detected sensors: ${snapshot.sensors.totalCount} (${snapshot.sensors.wakeUpCount} wake-up)")
            appendLine()
            appendLine("[USB / OTG]")
            appendLine("USB host supported: ${if (snapshot.usb.hostSupported) "Yes" else "Not reported"}")
            appendLine("USB accessory supported: ${if (snapshot.usb.accessorySupported) "Yes" else "Not reported"}")
            appendLine("Power role: ${snapshot.usb.powerRole.pluggedSourceLabel} (${snapshot.usb.powerRole.batteryStatusLabel})")
            appendLine("Attached USB devices: ${snapshot.usb.attachedDevices.size}")
            snapshot.usb.attachedDevices.forEach { dev ->
                val vendorSuffix = dev.vendorLookup?.let { " [$it]" } ?: ""
                appendLine("- ${dev.productLabel}$vendorSuffix (${dev.vendorIdHex}:${dev.productIdHex}, ${dev.deviceClassLabel}, ${dev.interfaces.size} interfaces, permission=${dev.hasPermission})")
            }
            appendLine()
            appendLine("[NETWORK]")
            appendLine("Connection: ${snapshot.network.transportType}")
            appendLine("Internet capability: ${if (snapshot.network.hasInternetCapability) "Available" else "Unavailable"}")
            appendLine("Validated internet: ${if (snapshot.network.isValidated) "Yes" else "Not confirmed"}")
            appendLine()
            appendLine("[BLUETOOTH]")
            appendLine("Supported: ${if (snapshot.bluetooth.isSupported) "Yes" else "No"}")
            if (snapshot.bluetooth.isSupported) {
                appendLine(
                    "Radio state: " + when {
                        !snapshot.bluetooth.permissionGranted -> "Permission required"
                        snapshot.bluetooth.isEnabled -> "Enabled"
                        else -> "Disabled"
                    }
                )
            }
            appendLine()
            append("FRP Notice: Use the previously synced Google account or authorized manufacturer support.")
        }

        val officialRecoveryResources: List<RecoveryResource> = listOf(
            RecoveryResource(
                id = "google_account_recovery",
                title = "Google Account Recovery",
                subtitle = "Recover access to the Google account previously synced to the device.",
                url = "https://accounts.google.com/signin/recovery",
                badge = "OFFICIAL"
            ),
            RecoveryResource(
                id = "google_android_help",
                title = "Google Android Device Help",
                subtitle = "Official guidance on Factory Reset Protection and device verification.",
                url = "https://support.google.com/android/answer/9459346",
                badge = "SUPPORT"
            ),
            RecoveryResource(
                id = "samsung_support",
                title = "Samsung Official Support",
                subtitle = "Authorized OEM service centers, device repair, and account assistance.",
                url = "https://www.samsung.com/support/",
                badge = "OEM"
            )
        )
    }
}
