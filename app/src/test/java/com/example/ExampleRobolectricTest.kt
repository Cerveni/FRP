package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.diagnostics.DeviceDiagnosticsReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Recovery Toolkit", appName)
    }

    @Test
    fun `capture diagnostic snapshot and format report`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val reader = DeviceDiagnosticsReader(context)
        val snapshot = reader.captureSnapshot()

        val report = DeviceDiagnosticsReader.formatShareableReport(snapshot)
        assertTrue(report.contains("ANDROID RECOVERY TOOLKIT DIAGNOSTIC REPORT"))
        assertTrue(report.contains("[DEVICE & HARDWARE]"))
        assertTrue(report.contains("[USB / OTG]"))
        assertTrue(report.contains("USB accessory supported:"))
        assertTrue(report.contains("Power role:"))
        assertTrue(report.contains("[NETWORK]"))
        assertTrue(report.contains("[BLUETOOTH]"))
        assertEquals(3, DeviceDiagnosticsReader.officialRecoveryResources.size)
    }

    @Test
    fun `parse USB 2_0 and USB 3_1 device descriptors`() {
        val usb2Descriptor = byteArrayOf(
            18, 1, 0x00, 0x02, 0, 0, 0, 64,
            0x81.toByte(), 0x07, 0x81.toByte(), 0x55, 0x00, 0x01, 1, 2, 3, 1
        )
        val probe2 = DeviceDiagnosticsReader.parseDeviceDescriptor(
            rawDescriptors = usb2Descriptor,
            serialNumber = "ABC123",
            probedAt = "12:00:00"
        )
        assertNotNull(probe2)
        assertEquals("0x0200", probe2?.bcdUsbHex)
        assertTrue(probe2?.usbVersionLabel?.contains("High-Speed") == true)
        assertEquals(64, probe2?.maxPacketSize0)
        assertEquals("ABC123", probe2?.serialNumber)

        val usb3Descriptor = byteArrayOf(
            18, 1, 0x10, 0x03, 0, 0, 0, 9,
            0xE8.toByte(), 0x04, 0x01, 0x00, 0x00, 0x01, 1, 2, 3, 1
        )
        val probe3 = DeviceDiagnosticsReader.parseDeviceDescriptor(
            rawDescriptors = usb3Descriptor,
            serialNumber = null,
            probedAt = "12:01:00"
        )
        assertNotNull(probe3)
        assertEquals("0x0310", probe3?.bcdUsbHex)
        assertTrue(probe3?.usbVersionLabel?.contains("SuperSpeed") == true)
        assertEquals(512, probe3?.maxPacketSize0)

        assertNull(DeviceDiagnosticsReader.parseDeviceDescriptor(byteArrayOf(1, 2, 3), null, "12:00:00"))
    }

    @Test
    fun `lookup common USB vendor ids`() {
        assertEquals("Google", DeviceDiagnosticsReader.lookupUsbVendor(0x18D1))
        assertEquals("Samsung", DeviceDiagnosticsReader.lookupUsbVendor(0x04E8))
        assertEquals("SanDisk", DeviceDiagnosticsReader.lookupUsbVendor(0x0781))
        assertNull(DeviceDiagnosticsReader.lookupUsbVendor(0x9999))
    }

    @Test
    fun `recovery knowledge base prioritizes matched OEM`() {
        val topics = com.example.diagnostics.RecoveryKnowledgeBase.frpGuideTopics
        assertTrue(topics.size >= 3)

        val sortedForSamsung = com.example.diagnostics.RecoveryKnowledgeBase.sortGuidelinesForDevice("Samsung")
        assertEquals("samsung", sortedForSamsung.first().id)

        val sortedForPixel = com.example.diagnostics.RecoveryKnowledgeBase.sortGuidelinesForDevice("Google")
        assertEquals("google_pixel", sortedForPixel.first().id)
    }

    @Test
    fun `hardware diagnostics reader formats bytes and sensor readings`() {
        assertEquals("0 B", com.example.diagnostics.SystemHardwareDiagnosticsReader.formatBytes(0))
        assertEquals("1.50 GB", com.example.diagnostics.SystemHardwareDiagnosticsReader.formatBytes(1610612736L))

        val reading = com.example.diagnostics.SystemHardwareDiagnosticsReader.formatLiveReading(
            android.hardware.Sensor.TYPE_LIGHT,
            floatArrayOf(245.5f)
        )
        assertEquals("Ambient Light", reading.label)
        assertEquals("245.5 lx", reading.formattedValue)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = DeviceDiagnosticsReader(context).captureSnapshot()
        val report = DeviceDiagnosticsReader.formatShareableReport(snapshot)
        assertTrue(report.contains("[BATTERY HEALTH]"))
        assertTrue(report.contains("[STORAGE & MEMORY]"))
        assertTrue(report.contains("[SENSORS]"))
    }
}
