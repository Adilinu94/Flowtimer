package com.flowtimer.app.service

import android.media.AudioAttributes
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The rest-end chime is an alert, not media — and that is load-bearing.
 *
 * Measured on the test device (Xiaomi 21081111RG, Android 14): with
 * USAGE_MEDIA the whole Bluetooth output was swallowed while the phone was
 * on silent, so the end of a rest passed in silence. With USAGE_ALARM the
 * same build routes the player to the **phone speaker** (deviceId 3), so the
 * app pins it to the headset sink. Both facts are easy to undo by accident.
 */
@RunWith(RobolectricTestRunner::class)
class RestFeedbackAudioTest {

    @Test
    @Config(sdk = [Build.VERSION_CODES.P])
    fun `the chime plays on the alarm stream, not on media`() {
        val attributes = RestFeedback.chimeAudioAttributes()
        assertEquals(
            "the chime must survive a silenced phone",
            AudioAttributes.USAGE_ALARM,
            attributes.usage,
        )
        assertEquals(
            AudioAttributes.CONTENT_TYPE_SONIFICATION,
            attributes.contentType,
        )
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.O_MR1])
    fun `before api 28 the chime stays on media, because the alarm usage would reach the speaker`() {
        // setPreferredDevice() does not exist before API 28, so the alarm
        // usage cannot be pinned to the headset there — it would beep out of
        // the phone speaker. The gym rule wins on those two versions.
        val attributes = RestFeedback.chimeAudioAttributes()
        assertEquals(
            AudioAttributes.USAGE_MEDIA,
            attributes.usage,
        )
    }

    @Test
    fun `without a headset there is no sink to play on`() {
        // The Robolectric audio manager knows no output devices, so the
        // headphone gate must refuse. The gym rule ("never the phone
        // speaker") depends on it.
        assertFalse(
            RestFeedback.isHeadphoneConnected(
                ApplicationProvider.getApplicationContext<android.content.Context>(),
            ),
        )
    }
}
