package com.example.diagnostics

import android.app.Application
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.net.ConnectivityManager
import android.net.Network
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class DiagnosticsViewModel(application: Application) : AndroidViewModel(application) {

    private val reader = DeviceDiagnosticsReader(application.applicationContext)

    private val _uiState = MutableStateFlow<DiagnosticsUiState>(DiagnosticsUiState.Loading)
    val uiState: StateFlow<DiagnosticsUiState> = _uiState.asStateFlow()

    private val _selectedDestination = MutableStateFlow(ToolkitDestination.DIAGNOSTICS)
    val selectedDestination: StateFlow<ToolkitDestination> = _selectedDestination.asStateFlow()

    private val _usbProbes = MutableStateFlow<Map<String, UsbDescriptorProbe>>(emptyMap())
    val usbProbes: StateFlow<Map<String, UsbDescriptorProbe>> = _usbProbes.asStateFlow()

    private val _usbEvents = MutableStateFlow<List<UsbEventLogItem>>(emptyList())
    val usbEvents: StateFlow<List<UsbEventLogItem>> = _usbEvents.asStateFlow()

    private val _usbFeedback = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val usbFeedback: SharedFlow<String> = _usbFeedback.asSharedFlow()

    private val _isSensorStreamActive = MutableStateFlow(false)
    val isSensorStreamActive: StateFlow<Boolean> = _isSensorStreamActive.asStateFlow()

    private val _liveSensorReadings = MutableStateFlow<Map<Int, LiveSensorReading>>(emptyMap())
    val liveSensorReadings: StateFlow<Map<Int, LiveSensorReading>> = _liveSensorReadings.asStateFlow()

    private val connectivityManager =
        application.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val usbManager =
        application.getSystemService(Context.USB_SERVICE) as? UsbManager

    private val sensorManager =
        application.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val sensorListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent?) {
            val ev = event ?: return
            val reading = SystemHardwareDiagnosticsReader.formatLiveReading(ev.sensor.type, ev.values)
            _liveSensorReadings.update { current -> current + (ev.sensor.type to reading) }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = refreshDiagnostics()
        override fun onLost(network: Network) = refreshDiagnostics()
        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: android.net.NetworkCapabilities
        ) = refreshDiagnostics()
    }

    private val hardwareStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    val dev = IntentCompat.getParcelableExtra(
                        intent,
                        UsbManager.EXTRA_DEVICE,
                        UsbDevice::class.java
                    )
                    val label = dev?.productName?.takeIf { it.isNotBlank() }
                        ?: dev?.deviceName
                        ?: "USB device"
                    appendUsbEvent(
                        title = "USB Device Attached",
                        detail = "$label (${dev?.let { formatVidPid(it) } ?: "enumerating"})",
                        isHighlight = true
                    )
                }

                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    val dev = IntentCompat.getParcelableExtra(
                        intent,
                        UsbManager.EXTRA_DEVICE,
                        UsbDevice::class.java
                    )
                    dev?.deviceName?.let { removedName ->
                        _usbProbes.update { it - removedName }
                    }
                    appendUsbEvent(
                        title = "USB Device Detached",
                        detail = dev?.productName?.takeIf { it.isNotBlank() }
                            ?: dev?.deviceName
                            ?: "Peripheral removed"
                    )
                }

                UsbManager.ACTION_USB_ACCESSORY_ATTACHED -> {
                    val acc = IntentCompat.getParcelableExtra(
                        intent,
                        UsbManager.EXTRA_ACCESSORY,
                        UsbAccessory::class.java
                    )
                    appendUsbEvent(
                        title = "USB Accessory Attached",
                        detail = acc?.model ?: "AOA Accessory",
                        isHighlight = true
                    )
                }

                UsbManager.ACTION_USB_ACCESSORY_DETACHED -> {
                    appendUsbEvent(
                        title = "USB Accessory Detached",
                        detail = "Accessory session ended"
                    )
                }
            }
            refreshDiagnostics()
        }
    }

    private val usbPermissionReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_USB_PERMISSION) return
            val device = IntentCompat.getParcelableExtra(
                intent,
                UsbManager.EXTRA_DEVICE,
                UsbDevice::class.java
            )
            val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
            val label = device?.productName?.takeIf { it.isNotBlank() }
                ?: device?.deviceName
                ?: "USB device"

            if (granted && device != null) {
                appendUsbEvent(
                    title = "USB Permission Granted",
                    detail = "$label (${formatVidPid(device)})",
                    isHighlight = true
                )
                _usbFeedback.tryEmit("USB permission granted for $label")
                probeUsbDevice(device.deviceName)
            } else {
                appendUsbEvent(
                    title = "USB Permission Denied",
                    detail = label
                )
                _usbFeedback.tryEmit("USB permission denied for $label")
            }
            refreshDiagnostics()
        }
    }

    private var networkCallbackRegistered = false
    private var hardwareReceiverRegistered = false
    private var usbPermissionReceiverRegistered = false

    init {
        appendUsbEvent(
            title = "USB Inspector Ready",
            detail = "Monitoring OTG host bus, accessories, and cable power state"
        )
        refreshDiagnostics()
        registerSystemObservers()
    }

    fun selectDestination(destination: ToolkitDestination) {
        _selectedDestination.value = destination
    }

    fun refreshDiagnostics() {
        val current = _uiState.value
        if (current is DiagnosticsUiState.Ready) {
            _uiState.value = current.copy(isRefreshing = true)
        }
        viewModelScope.launch(Dispatchers.Default) {
            runCatching { reader.captureSnapshot() }
                .onSuccess { snapshot ->
                    val activeNames = snapshot.usb.attachedDevices.map { it.deviceName }.toSet()
                    _usbProbes.update { map -> map.filterKeys { it in activeNames } }
                    _uiState.value = DiagnosticsUiState.Ready(
                        snapshot = snapshot,
                        isRefreshing = false
                    )
                }
                .onFailure { error ->
                    _uiState.value = DiagnosticsUiState.Error(
                        error.message ?: "Unable to read system diagnostics"
                    )
                }
        }
    }

    fun requestUsbPermission(deviceName: String) {
        val manager = usbManager
        val device = manager?.deviceList?.get(deviceName)
        if (manager == null || device == null) {
            _usbFeedback.tryEmit("USB device is no longer attached")
            refreshDiagnostics()
            return
        }
        if (manager.hasPermission(device)) {
            probeUsbDevice(deviceName)
            return
        }

        val appContext = getApplication<Application>()
        val explicitIntent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(appContext.packageName)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val pendingIntent = PendingIntent.getBroadcast(appContext, device.deviceId, explicitIntent, flags)
        appendUsbEvent(
            title = "Permission Requested",
            detail = "${device.productName ?: device.deviceName} (${formatVidPid(device)})"
        )
        runCatching { manager.requestPermission(device, pendingIntent) }
            .onFailure {
                _usbFeedback.tryEmit("Unable to request USB permission on this device")
            }
    }

    fun probeUsbDevice(deviceName: String) {
        val manager = usbManager
        val device = manager?.deviceList?.get(deviceName)
        if (manager == null || device == null) {
            _usbFeedback.tryEmit("USB device is no longer attached")
            refreshDiagnostics()
            return
        }
        if (!manager.hasPermission(device)) {
            requestUsbPermission(deviceName)
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            val probe = runCatching { reader.probeDeviceDescriptor(device) }.getOrNull()
            if (probe != null) {
                _usbProbes.update { it + (deviceName to probe) }
                appendUsbEvent(
                    title = "Descriptor Probe Complete",
                    detail = "${device.productName ?: deviceName}: ${probe.usbVersionLabel}",
                    isHighlight = true
                )
                _usbFeedback.tryEmit("Read ${probe.rawDescriptorBytes}B descriptor (${probe.usbVersionLabel})")
            } else {
                appendUsbEvent(
                    title = "Descriptor Probe Failed",
                    detail = "Could not open read-only USB connection to $deviceName"
                )
                _usbFeedback.tryEmit("Unable to open USB device descriptor")
            }
        }
    }

    fun clearUsbEventLog() {
        _usbEvents.value = emptyList()
    }

    fun toggleSensorStream() {
        if (_isSensorStreamActive.value) {
            stopSensorStream()
        } else {
            startSensorStream()
        }
    }

    private fun startSensorStream() {
        val manager = sensorManager ?: return
        var registeredCount = 0
        SystemHardwareDiagnosticsReader.STREAMABLE_SENSOR_TYPES.forEach { sensorType ->
            val sensor = manager.getDefaultSensor(sensorType)
            if (sensor != null) {
                val ok = runCatching {
                    manager.registerListener(sensorListener, sensor, SensorManager.SENSOR_DELAY_UI)
                }.getOrDefault(false)
                if (ok) registeredCount++
            }
        }
        if (registeredCount > 0) {
            _isSensorStreamActive.value = true
        } else {
            _usbFeedback.tryEmit("No streamable hardware sensors reported on this device")
        }
    }

    fun stopSensorStream() {
        if (_isSensorStreamActive.value) {
            runCatching { sensorManager?.unregisterListener(sensorListener) }
            _isSensorStreamActive.value = false
        }
    }

    fun buildShareReport(): String? {
        val ready = _uiState.value as? DiagnosticsUiState.Ready ?: return null
        return DeviceDiagnosticsReader.formatShareableReport(ready.snapshot)
    }

    private fun appendUsbEvent(title: String, detail: String, isHighlight: Boolean = false) {
        val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val entry = UsbEventLogItem(
            timestamp = time,
            title = title,
            detail = detail,
            isHighlight = isHighlight
        )
        _usbEvents.update { current -> (listOf(entry) + current).take(20) }
    }

    private fun formatVidPid(device: UsbDevice): String =
        String.format(Locale.US, "0x%04X:0x%04X", device.vendorId, device.productId)

    private fun registerSystemObservers() {
        val appContext = getApplication<Application>()
        runCatching {
            connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            networkCallbackRegistered = true
        }
        runCatching {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(UsbManager.ACTION_USB_ACCESSORY_ATTACHED)
                addAction(UsbManager.ACTION_USB_ACCESSORY_DETACHED)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
                addAction(Intent.ACTION_BATTERY_CHANGED)
            }
            ContextCompat.registerReceiver(
                appContext,
                hardwareStateReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            hardwareReceiverRegistered = true
        }
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                usbPermissionReceiver,
                IntentFilter(ACTION_USB_PERMISSION),
                ContextCompat.RECEIVER_EXPORTED
            )
            usbPermissionReceiverRegistered = true
        }
    }

    override fun onCleared() {
        super.onCleared()
        stopSensorStream()
        val appContext = getApplication<Application>()
        if (networkCallbackRegistered) {
            runCatching { connectivityManager?.unregisterNetworkCallback(networkCallback) }
        }
        if (hardwareReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(hardwareStateReceiver) }
        }
        if (usbPermissionReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(usbPermissionReceiver) }
        }
    }

    companion object {
        const val ACTION_USB_PERMISSION = "com.example.androidrecovery.USB_PERMISSION"
    }
}
