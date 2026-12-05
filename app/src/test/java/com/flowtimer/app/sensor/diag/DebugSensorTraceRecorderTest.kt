package com.flowtimer.app.sensor.diag

import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.sensor.CounterSetKey
import com.flowtimer.app.sensor.RepCountResult
import com.flowtimer.app.sensor.RepResultKey
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.SampleTimingQuality
import com.flowtimer.sensor.domain.SensorSample
import com.flowtimer.sensor.domain.SetTrace
import com.flowtimer.sensor.domain.SignalQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Plan §10.2 debug recorder: writes bounded JSONL only while armed in a
 * debug build; the device label is the short form, never the full address.
 * (The release twin is a compile-time no-op and has no write path to test.)
 */
@RunWith(RobolectricTestRunner::class)
class DebugSensorTraceRecorderTest {
    private val context: android.content.Context
        get() = ApplicationProvider.getApplicationContext()
    private val recorder by lazy { DebugSensorTraceRecorder(context) }

    private fun result() = RepCountResult(
        key = RepResultKey(CounterSetKey("s", "set-1", "ex"), "AA:BB:CC:DD:EE:FF", 3, 1L),
        countedReps = 8,
        signalQuality = SignalQuality.GOOD,
        trace = SetTrace(
            exerciseId = "ex",
            deviceId = "AA:BB:CC:DD:EE:FF",
            engineVersion = RepEngineVersion.V2_RELIABLE,
            profileRevision = 3,
            samples = listOf(
                SensorSample(1000L, 0.0, 0.0, 1.0, 10.0, 0.0, 0.0, SampleTimingQuality.INTERPOLATED, 1),
                SensorSample(1020L, 0.0, 0.0, 1.0, 20.0, 0.0, 0.0, SampleTimingQuality.INTERPOLATED, 1),
            ),
            repEvents = emptyList(),
            predictedReps = 8,
            signalQuality = SignalQuality.GOOD,
            startedAtMs = 0L,
            durationMs = 1000L,
        ),
    )

    @Before
    fun setUp() {
        recorder.setEnabled(false)
        recorder.clearTraces()
    }

    private fun traceDir() = File(context.filesDir, "sensor-traces")

    @Test
    fun disabledRecorderWritesNothing() {
        recorder.recordSet(result())
        assertTrue(traceDir().listFiles().isNullOrEmpty())
    }

    @Test
    fun enabledRecorderWritesHeaderSamplesAndSummaryWithoutFullAddress() {
        recorder.setEnabled(true)
        recorder.recordSet(result())
        val files = traceDir().listFiles()!!.toList()
        assertEquals(1, files.size)
        val text = files.single().readText()
        assertTrue(text.contains("\"formatVersion\":1"))
        assertTrue(text.contains("\"deviceLabel\":\"EEFF\""))
        assertTrue(!text.contains("AA:BB:CC:DD:EE:FF"))
        assertTrue(text.contains("\"q\":\"INTERPOLATED\""))
        assertTrue(text.contains("\"summary\":true"))
        assertTrue(text.contains("\"counted\":8"))
    }

    @Test
    fun clearTracesRemovesFiles() {
        recorder.setEnabled(true)
        recorder.recordSet(result())
        recorder.clearTraces()
        assertTrue(traceDir().listFiles().isNullOrEmpty())
    }
}
