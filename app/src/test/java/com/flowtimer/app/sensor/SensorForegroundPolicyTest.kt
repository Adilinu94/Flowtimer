package com.flowtimer.app.sensor

import android.content.pm.ServiceInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Plan §5.6: connectedDevice nur bei echtem BLE-Bedarf + Rechten. */
@RunWith(RobolectricTestRunner::class)
class SensorForegroundPolicyTest {
    private fun mask(
        timer: Boolean = false,
        media: Boolean = false,
        streaming: Boolean = false,
        calibration: Boolean = false,
        bleGranted: Boolean = false,
    ): Int =
        SensorForegroundPolicy.requiredTypes(
            ForegroundNeeds(
                timerSessionActive = timer,
                mediaPlaybackActive = media,
                counterStreaming = streaming,
                calibrationActive = calibration,
                blePermissionsGranted = bleGranted,
                sdkInt = 34,
            ),
        )

    @Test
    fun `ohne ble bleibt es bei specialUse`() {
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, mask())
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, mask(timer = true))
    }

    @Test
    fun `mediaPlayback kommt nur bei aktiver wiedergabe dazu`() {
        val withMedia = mask(timer = true, media = true)
        assertTrue(withMedia and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK != 0)
        assertEquals(0, mask(timer = true) and ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }

    @Test
    fun `connectedDevice nur beim streamen oder kalibrieren mit rechten`() {
        val granted = mask(streaming = true, bleGranted = true)
        assertTrue(granted and ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE != 0)
        val calibration = mask(calibration = true, bleGranted = true)
        assertTrue(calibration and ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE != 0)
        // Fehlende Rechte: kein connectedDevice, obwohl gestreamt werden soll.
        assertEquals(0, mask(streaming = true) and ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        // Verbunden ohne Stream/Kalibrierung reicht nicht.
        assertEquals(0, mask(timer = true, bleGranted = true) and ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE)
        assertFalse(SensorForegroundPolicy.needsConnectedDeviceType(ForegroundNeeds(sdkInt = 34)))
    }
}
