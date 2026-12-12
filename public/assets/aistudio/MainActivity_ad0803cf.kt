package com.example.androidrecovery

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var content: LinearLayout
    private val bg = 0xFF101820.toInt()
    private val panel = 0xFF1B2935.toInt()
    private val mint = 0xFF62D6C7.toInt()
    private val white = 0xFFF2F6F8.toInt()
    private val muted = 0xFFB4C1C9.toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildUi()
        refresh()
        if (Build.VERSION.SDK_INT >= 31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 41)
        }
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 28, 22, 28) }
        scroll.addView(content)
        setContentView(scroll)
        label("ANDROID RECOVERY", 13, mint, true)
        label("TOOLKIT", 30, white, true)
        label("Rootless diagnostics • authorized recovery", 14, muted, false)
        gap(18)
        section("DEVICE OVERVIEW")
        card("Device", "${Build.MANUFACTURER} ${Build.MODEL}\nAndroid ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nBuild: ${Build.DISPLAY}")
        section("USB / OTG")
        card("USB host status", usbStatus())
        action("Open USB settings / connected devices") { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        section("WIRELESS DIAGNOSTICS")
        card("Network", networkStatus())
        action("Open Wi-Fi settings") { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        card("Bluetooth", bluetoothStatus())
        action("Open Bluetooth settings") { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
        section("AUTHORIZED DEVICE RECOVERY")
        card("Google FRP", "Factory Reset Protection requires the Google account previously synced to the device, or an authorized manufacturer/carrier recovery process. This app does not bypass, disable or remove FRP.")
        action("Google account recovery") { openUrl("https://accounts.google.com/signin/recovery") }
        action("Google Android device help") { openUrl("https://support.google.com/android/answer/9459346") }
        action("Samsung support") { openUrl("https://www.samsung.com/support/") }
        section("TOOLS")
        action("Refresh diagnostics") { refresh(); Toast.makeText(this, "Diagnostics refreshed", Toast.LENGTH_SHORT).show() }
        action("Share diagnostic summary") { shareReport() }
        gap(16)
        label("Privacy: diagnostics are processed on this device. No passwords, account tokens or Wi-Fi keys are collected.", 12, muted, false)
    }

    private fun refresh() {
        if (!::content.isInitialized) return
        // Rebuild to obtain current state from system services.
        buildUi()
    }

    private fun usbStatus(): String {
        val manager = getSystemService(Context.USB_SERVICE) as UsbManager
        val count = manager.deviceList.size
        val host = packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
        return "USB host supported: ${if (host) "Yes" else "Not reported"}\nAttached USB devices: $count\nADB: Android does not expose host-side ADB control to ordinary apps. Enable USB debugging in Developer options and use an authorized computer."
    }

    private fun networkStatus(): String {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return "No active network connection"
        val caps = cm.getNetworkCapabilities(network) ?: return "Network state unavailable"
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Other"
        }
        val internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        return "Connection: $type\nInternet capability: ${if (internet) "Available" else "Unavailable"}\nValidated internet: ${if (validated) "Yes" else "Not confirmed"}\nSSID details may be hidden by Android unless location-related permissions and system conditions are met."
    }

    private fun bluetoothStatus(): String {
        val manager = getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        val adapter = manager.adapter ?: return "Bluetooth is not supported on this device"
        return try { "Supported: Yes\nRadio enabled: ${if (adapter.isEnabled) "Yes" else "No"}\nNearby-device scanning is not started automatically; Android requires runtime permissions and user consent." }
        catch (_: SecurityException) { "Supported: Yes\nPermission required to read Bluetooth state. Grant Nearby devices permission when prompted." }
    }

    private fun section(text: String) { gap(18); label(text, 13, mint, true); gap(8) }
    private fun card(title: String, body: String) {
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(16, 14, 16, 14); setBackgroundColor(panel) }
        val t = TextView(this).apply { text = title; textSize = 16f; setTextColor(white); typeface = android.graphics.Typeface.DEFAULT_BOLD }
        val b = TextView(this).apply { text = body; textSize = 13f; setTextColor(muted); setPadding(0, 7, 0, 0) }
        box.addView(t); box.addView(b)
        content.addView(box, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 9 })
    }
    private fun action(text: String, run: () -> Unit) {
        val button = Button(this).apply { this.text = text; setTextColor(white); setBackgroundTintList(android.content.res.ColorStateList.valueOf(0xFF294252.toInt())); isAllCaps = false; setOnClickListener { run() } }
        content.addView(button, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 5 })
    }
    private fun label(text: String, size: Int, color: Int, bold: Boolean) {
        val v = TextView(this).apply { this.text = text; textSize = size.toFloat(); setTextColor(color); if (bold) typeface = android.graphics.Typeface.DEFAULT_BOLD }
        content.addView(v)
    }
    private fun gap(px: Int) { content.addView(android.view.View(this), LinearLayout.LayoutParams(1, px)) }
    private fun openUrl(url: String) { startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
    private fun shareReport() {
        val report = "ANDROID RECOVERY TOOLKIT\nDevice: ${Build.MANUFACTURER} ${Build.MODEL}\nAndroid: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nUSB: ${usbStatus()}\nNetwork: ${networkStatus()}\nBluetooth: ${bluetoothStatus()}\n\nFRP: Use the previously synced Google account or authorized manufacturer support."
        val intent = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, report) }
        startActivity(Intent.createChooser(intent, "Share diagnostic report"))
    }
}
