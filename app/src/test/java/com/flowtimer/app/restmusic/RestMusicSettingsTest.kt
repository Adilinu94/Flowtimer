package com.flowtimer.app.restmusic

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.dataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Defaults live in their own class: DataStore is a per-file singleton whose
 * in-memory state survives across the test methods of one class, so reads of
 * unset keys must not share a class with tests that write them.
 *
 * Alphabetical class order (…DefaultsTest before …Test) is what the existing
 * `TimerPreferences` tests rely on as well.
 */
@RunWith(RobolectricTestRunner::class)
class RestMusicSettingsDefaultsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun unsetStoreReadsAsOffWithoutTrackAndWithoutOffset() = runTest {
        val settings = RestMusicSettings(context) { 0 }

        assertEquals(RestMusicMode.OFF, settings.mode.first())
        assertEquals(-1L, settings.trackId.first())
        assertEquals(0, settings.latencyOffsetMs.first())
        assertEquals(-1L, settings.lastTrackId.first())
    }

    @Test
    fun deviceLatencyBecomesTheOffsetDefault() = runTest {
        assertEquals(42, RestMusicSettings(context) { 42 }.latencyOffsetMs.first())
    }

    /** Negative or absurd values are unreadable latencies, not offsets to use. */
    @Test
    fun nonsenseDeviceLatencyFallsBackToZero() = runTest {
        assertEquals(0, RestMusicSettings(context) { -400 }.latencyOffsetMs.first())
        assertEquals(0, RestMusicSettings(context) { 5_000 }.latencyOffsetMs.first())
    }
}

@RunWith(RobolectricTestRunner::class)
class RestMusicSettingsTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val settings = RestMusicSettings(context) { 0 }

    @Test
    fun everyWriterIsReadBackByItsOwnReader() = runTest {
        settings.saveMode(RestMusicMode.RANDOM)
        settings.saveTrackId(7)
        settings.saveLatencyOffsetMs(-120)
        settings.saveLastTrackId(7)

        assertEquals(RestMusicMode.RANDOM, settings.mode.first())
        assertEquals(7L, settings.trackId.first())
        assertEquals(-120, settings.latencyOffsetMs.first())
        assertEquals(7L, settings.lastTrackId.first())
    }

    @Test
    fun offsetIsClampedOnWrite() = runTest {
        settings.saveLatencyOffsetMs(-500)
        assertEquals(-200, settings.latencyOffsetMs.first())

        settings.saveLatencyOffsetMs(900)
        assertEquals(200, settings.latencyOffsetMs.first())
    }

    /** A hand-edited pref file is the remaining path to an out-of-range value. */
    @Test
    fun offsetIsClampedOnRead() = runTest {
        context.dataStore.edit { it[TimerPreferences.REST_MUSIC_LATENCY_MS_KEY] = 4_000 }
        assertEquals(200, settings.latencyOffsetMs.first())

        context.dataStore.edit { it[TimerPreferences.REST_MUSIC_LATENCY_MS_KEY] = -4_000 }
        assertEquals(-200, settings.latencyOffsetMs.first())
    }

    @Test
    fun unknownStoredModeReadsAsOff() = runTest {
        context.dataStore.edit { it[TimerPreferences.REST_MUSIC_MODE_KEY] = "STREAMING" }
        assertEquals(RestMusicMode.OFF, settings.mode.first())
    }
}
