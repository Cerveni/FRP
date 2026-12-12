package com.example.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.system.Os
import java.util.Locale

class SystemHardwareDiagnosticsReader(private val context: Context) {

    fun readDeviceOverview(): DeviceOverview {
        val manufacturer = Build.MANUFACTURER.orEmpty().ifBlank { "Unknown" }
            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        val model = Build.MODEL.orEmpty().ifBlank { "Unknown" }
        val brand = Build.BRAND.orEmpty().ifBlank { "Unknown" }
        val board = Build.BOARD.orEmpty().ifBlank { "Unknown" }
        val hardware = Build.HARDWARE.orEmpty().ifBlank { "Unknown" }
        val securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty().ifBlank { "Unavailable" }
        val abis = Build.SUPPORTED_ABIS?.joinToString(", ").orEmpty().ifBlank { "Unknown" }
        val bootloader = Build.BOOTLOADER.orEmpty().ifBlank { "Unknown" }
        val radio = runCatching { Build.getRadioVersion() }.getOrNull()
            ?.takeIf { it.isNotBlank() } ?: "Unavailable"

        val socSummary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val socMfg = Build.SOC_MANUFACTURER.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
            val socModel = Build.SOC_MODEL.takeIf { it.isNotBlank() && it != Build.UNKNOWN }
            listOfNotNull(socMfg, socModel).joinToString(" ").ifBlank { null }
        } else {
            null
        }

        val kernel = runCatching {
            val uts = Os.uname()
            "${uts.release} (${uts.machine})"
        }.getOrElse { System.getProperty("os.version") ?: "Unavailable" }

        val dm = context.resources.displayMetrics
        val resolution = "${dm.widthPixels} × ${dm.heightPixels} px (${dm.densityDpi} dpi)"

        return DeviceOverview(
            manufacturer = manufacturer,
            model = model,
            brand = brand,
            board = board,
            hardware = hardware,
            socSummary = socSummary,
            androidRelease = Build.VERSION.RELEASE.orEmpty().ifBlank { "Unknown" },
            sdkInt = Build.VERSION.SDK_INT,
            buildDisplay = Build.DISPLAY.orEmpty().ifBlank { Build.ID ?: "Unknown" },
            securityPatch = securityPatch,
            abis = abis,
            bootloader = bootloader,
            radioVersion = radio,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            kernelVersion = kernel,
            screenResolution = resolution
        )
    }

    fun readBatteryHealth(): BatteryHealthDiagnostics {
        val batteryIntent = runCatching {
            context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager

        val present = batteryIntent?.getBooleanExtra(BatteryManager.EXTRA_PRESENT, true) ?: true
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val percent = if (level >= 0 && scale > 0) {
            ((level * 100) / scale).coerceIn(0, 100)
        } else {
            bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 } ?: 0
        }

        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val statusLabel = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Unknown"
        }

        val health = batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
            ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        val healthLabel = when (health) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Unknown"
        }
        val isHealthy = health == BatteryManager.BATTERY_HEALTH_GOOD ||
            health == BatteryManager.BATTERY_HEALTH_UNKNOWN

        val plugged = batteryIntent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0
        val powerSource = when (plugged) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC / USB-PD"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB Port"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
            0 -> "Battery"
            else -> "External ($plugged)"
        }

        val tech = batteryIntent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() } ?: "Li-ion"

        val tempTenths = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
        val tempC = tempTenths?.takeIf { it != Int.MIN_VALUE && it > -500 && it < 1500 }?.div(10f)

        val voltageMv = batteryIntent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }

        val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            ?.takeIf { it != Int.MIN_VALUE && it != 0 }
        val currentMa = currentUa?.let { it / 1000 }

        val chargeUah = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
            ?.takeIf { it != Int.MIN_VALUE && it > 0 }
        val chargeMah = chargeUah?.let { it / 1000 }

        val cycleCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            batteryIntent?.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)?.takeIf { it >= 0 }
        } else {
            null
        }

        return BatteryHealthDiagnostics(
            isPresent = present,
            levelPercent = percent,
            statusLabel = statusLabel,
            healthLabel = healthLabel,
            isHealthy = isHealthy,
            powerSourceLabel = powerSource,
            technology = tech,
            temperatureCelsius = tempC,
            voltageMv = voltageMv,
            currentMa = currentMa,
            chargeCounterMah = chargeMah,
            cycleCount = cycleCount
        )
    }

    fun readStorageDiagnostics(): StorageDiagnostics {
        val statFs = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val totalStorage = statFs?.totalBytes ?: 0L
        val availStorage = statFs?.availableBytes ?: 0L
        val usedStorage = (totalStorage - availStorage).coerceAtLeast(0L)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        if (am != null) {
            runCatching { am.getMemoryInfo(memInfo) }
        }
        val totalRam = memInfo.totalMem.coerceAtLeast(0L)
        val availRam = memInfo.availMem.coerceAtLeast(0L)
        val usedRam = (totalRam - availRam).coerceAtLeast(0L)

        return StorageDiagnostics(
            internalTotalBytes = totalStorage,
            internalAvailableBytes = availStorage,
            internalUsedBytes = usedStorage,
            ramTotalBytes = totalRam,
            ramAvailableBytes = availRam,
            ramUsedBytes = usedRam,
            isLowMemory = memInfo.lowMemory
        )
    }

    fun readSensorsDiagnostics(): SensorsDiagnostics {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rawSensors = sm?.getSensorList(Sensor.TYPE_ALL).orEmpty()
        val items = rawSensors
            .map { sensor ->
                SensorItemInfo(
                    name = sensor.name.orEmpty().ifBlank { "Sensor" },
                    vendor = sensor.vendor.orEmpty().ifBlank { "Unknown" },
                    type = sensor.type,
                    typeLabel = sensorTypeLabel(sensor.type),
                    powerMa = sensor.power,
                    maxRange = sensor.maximumRange,
                    resolution = sensor.resolution,
                    isWakeUp = sensor.isWakeUpSensor
                )
            }
            .sortedBy { it.typeLabel }

        val availableTypes = items.map { it.type }.toSet()
        val coreChecks = listOf(
            CoreSensorAvailability("Accelerometer", Sensor.TYPE_ACCELEROMETER in availableTypes),
            CoreSensorAvailability("Gyroscope", Sensor.TYPE_GYROSCOPE in availableTypes),
            CoreSensorAvailability("Magnetometer", Sensor.TYPE_MAGNETIC_FIELD in availableTypes),
            CoreSensorAvailability("Ambient Light", Sensor.TYPE_LIGHT in availableTypes),
            CoreSensorAvailability("Proximity", Sensor.TYPE_PROXIMITY in availableTypes),
            CoreSensorAvailability("Barometer", Sensor.TYPE_PRESSURE in availableTypes)
        )

        return SensorsDiagnostics(
            totalCount = items.size,
            wakeUpCount = items.count { it.isWakeUp },
            coreAvailability = coreChecks,
            sensors = items
        )
    }

    companion object {
        val STREAMABLE_SENSOR_TYPES = listOf(
            Sensor.TYPE_ACCELEROMETER,
            Sensor.TYPE_GYROSCOPE,
            Sensor.TYPE_MAGNETIC_FIELD,
            Sensor.TYPE_LIGHT,
            Sensor.TYPE_PROXIMITY,
            Sensor.TYPE_PRESSURE
        )

        fun sensorTypeLabel(type: Int): String = when (type) {
            Sensor.TYPE_ACCELEROMETER -> "Accelerometer"
            Sensor.TYPE_MAGNETIC_FIELD -> "Magnetometer"
            Sensor.TYPE_GYROSCOPE -> "Gyroscope"
            Sensor.TYPE_LIGHT -> "Ambient Light"
            Sensor.TYPE_PRESSURE -> "Barometer"
            Sensor.TYPE_PROXIMITY -> "Proximity"
            Sensor.TYPE_GRAVITY -> "Gravity"
            Sensor.TYPE_LINEAR_ACCELERATION -> "Linear Acceleration"
            Sensor.TYPE_ROTATION_VECTOR -> "Rotation Vector"
            Sensor.TYPE_RELATIVE_HUMIDITY -> "Humidity"
            Sensor.TYPE_AMBIENT_TEMPERATURE -> "Ambient Temp"
            Sensor.TYPE_STEP_COUNTER -> "Step Counter"
            Sensor.TYPE_STEP_DETECTOR -> "Step Detector"
            Sensor.TYPE_SIGNIFICANT_MOTION -> "Significant Motion"
            Sensor.TYPE_GAME_ROTATION_VECTOR -> "Game Rotation"
            Sensor.TYPE_GEOMAGNETIC_ROTATION_VECTOR -> "Geomagnetic Rotation"
            else -> "Sensor Type $type"
        }

        fun formatLiveReading(type: Int, values: FloatArray): LiveSensorReading {
            val label = sensorTypeLabel(type)
            val text = when (type) {
                Sensor.TYPE_ACCELEROMETER -> if (values.size >= 3) {
                    String.format(Locale.US, "X %.2f • Y %.2f • Z %.2f m/s²", values[0], values[1], values[2])
                } else ""
                Sensor.TYPE_GYROSCOPE -> if (values.size >= 3) {
                    String.format(Locale.US, "X %.2f • Y %.2f • Z %.2f rad/s", values[0], values[1], values[2])
                } else ""
                Sensor.TYPE_MAGNETIC_FIELD -> if (values.size >= 3) {
                    String.format(Locale.US, "X %.1f • Y %.1f • Z %.1f µT", values[0], values[1], values[2])
                } else ""
                Sensor.TYPE_LIGHT -> if (values.isNotEmpty()) {
                    String.format(Locale.US, "%.1f lx", values[0])
                } else ""
                Sensor.TYPE_PROXIMITY -> if (values.isNotEmpty()) {
                    String.format(Locale.US, "%.1f cm", values[0])
                } else ""
                Sensor.TYPE_PRESSURE -> if (values.isNotEmpty()) {
                    String.format(Locale.US, "%.2f hPa", values[0])
                } else ""
                else -> values.joinToString(", ") { String.format(Locale.US, "%.2f", it) }
            }
            return LiveSensorReading(sensorType = type, label = label, formattedValue = text)
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 B"
            val kb = 1024.0
            val mb = kb * 1024.0
            val gb = mb * 1024.0
            return when {
                bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
                bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
                bytes >= kb -> String.format(Locale.US, "%.1f KB", bytes / kb)
                else -> "$bytes B"
            }
        }
    }
}
