package com.flowtimer.app.sensor.ble

import com.flowtimer.sensor.domain.SampleTimingQuality
import com.flowtimer.sensor.domain.SensorSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan §5.4: v2 exact passthrough, v1 one-batch lookahead interpolation. */
@OptIn(ExperimentalCoroutinesApi::class)
class LegacyBatchTimebaseTest {
    private fun batch(baseMs: Long, version: Int): List<SensorSample> =
        (0 until 4).map { i ->
            SensorSample(
                timestampMs = baseMs + i * 20L,
                ax = 0.0, ay = 0.0, az = 1.0,
                gx = i.toDouble(), gy = 0.0, gz = 0.0,
                timingQuality = if (version == 2) SampleTimingQuality.EXACT else SampleTimingQuality.UNKNOWN,
                protocolVersion = version,
            )
        }

    @Test
    fun `v2 batches pass through immediately as exact`() = runTest {
        val emitted = mutableListOf<List<SensorSample>>()
        val timebase = LegacyBatchTimebase(CoroutineScope(StandardTestDispatcher(testScheduler))) { emitted += it }
        timebase.offer(batch(1_000L, version = 2))
        assertEquals(1, emitted.size)
        assertEquals(listOf(1000L, 1020L, 1040L, 1060L), emitted[0].map { it.timestampMs })
        assertTrue(emitted[0].all { it.timingQuality == SampleTimingQuality.EXACT })
        assertEquals(4, timebase.exactSamples)
    }

    @Test
    fun `v2 uint32 wrap unwraps to monotonic timestamps`() = runTest {
        val emitted = mutableListOf<List<SensorSample>>()
        val timebase = LegacyBatchTimebase(CoroutineScope(StandardTestDispatcher(testScheduler))) { emitted += it }
        val nearWrap = 0xFFFF_FFF0L // 4294967280
        timebase.offer(batch(nearWrap, version = 2))
        timebase.offer(batch(64L, version = 2)) // wrapped: +80 ms across 2^32
        val second = emitted[1]
        assertEquals(nearWrap + 80L, second[0].timestampMs)
        assertEquals(nearWrap + 140L, second[3].timestampMs)
    }

    @Test
    fun `v1 first batch is held then interpolated against the next batch`() = runTest {
        val emitted = mutableListOf<List<SensorSample>>()
        val timebase = LegacyBatchTimebase(CoroutineScope(StandardTestDispatcher(testScheduler))) { emitted += it }
        timebase.offer(batch(1_000L, version = 1))
        assertTrue("first v1 batch must be held for lookahead", emitted.isEmpty())

        // Next batch 160 ms later (not the nominal 80): spacing becomes 40 ms.
        timebase.offer(batch(1_160L, version = 1))
        assertEquals(1, emitted.size)
        val first = emitted.single()
        assertEquals(listOf(1000L, 1040L, 1080L, 1120L), first.map { it.timestampMs })
        assertEquals(SampleTimingQuality.EXACT, first[0].timingQuality)
        assertTrue(first.drop(1).all { it.timingQuality == SampleTimingQuality.INTERPOLATED })
        assertEquals(3, timebase.interpolatedSamples)
    }

    @Test
    fun `held v1 batch flushes as estimated after the lookahead timeout`() = runTest {
        val emitted = mutableListOf<List<SensorSample>>()
        val timebase = LegacyBatchTimebase(CoroutineScope(StandardTestDispatcher(testScheduler))) { emitted += it }
        timebase.offer(batch(5_000L, version = 1))
        advanceTimeBy(119)
        assertTrue(emitted.isEmpty())
        // +2 ms: a task scheduled exactly at the advance target does not run.
        advanceTimeBy(2)
        assertEquals(1, emitted.size)
        val flushed = emitted.single()
        assertEquals(listOf(5000L, 5020L, 5040L, 5060L), flushed.map { it.timestampMs })
        assertTrue(flushed.all { it.timingQuality == SampleTimingQuality.ESTIMATED })
        assertEquals(4, timebase.estimatedSamples)
    }

    @Test
    fun `backward epoch jump resynchronises instead of going negative`() = runTest {
        val emitted = mutableListOf<List<SensorSample>>()
        val timebase = LegacyBatchTimebase(CoroutineScope(StandardTestDispatcher(testScheduler))) { emitted += it }
        timebase.offer(batch(100_000L, version = 2))
        timebase.offer(batch(100L, version = 2)) // chip reboot: millis restarted
        assertEquals(100L, emitted[1][0].timestampMs)
        assertEquals(160L, emitted[1][3].timestampMs)
    }
}
