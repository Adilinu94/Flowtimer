package com.flowtimer.app.sensor.ble

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan §5.5 transport regressions: JitterBuffer drop-oldest/underrun and
 * BatchDedupTracker duplicate/missed accounting.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BleTransportRegressionTest {

    @Test
    fun `jitter buffer drops oldest when full and counts underruns`() = runTest {
        val out = mutableListOf<Int>()
        val buffer = JitterBuffer<Int>(scope = CoroutineScope(StandardTestDispatcher(testScheduler)), onFrame = { out += it })
        // 13 items into a 12-deep buffer before start: oldest drops.
        repeat(13) { buffer.add(it) }
        assertEquals(1, buffer.droppedFrames)
        assertEquals(12, buffer.queueLength)

        buffer.start()
        advanceTimeBy(20)
        runCurrent()
        assertEquals(listOf(1), out) // item 0 was the dropped oldest

        buffer.reset()
        buffer.start()
        advanceTimeBy(60)
        runCurrent()
        assertTrue("empty ticks must count as underruns", buffer.underrunCount >= 2)
        buffer.stop()
    }

    @Test
    fun `dedup tracker skips duplicates and estimates missed batches`() {
        val tracker = BatchDedupTracker(expectedBatchIntervalMs = 80)
        assertTrue(!tracker.shouldSkip(1000))
        assertTrue(tracker.shouldSkip(1000)) // identical re-read
        assertEquals(1, tracker.duplicateSkips)

        // +240 ms = 2 missed batches between seen ones.
        assertTrue(!tracker.shouldSkip(1240))
        assertEquals(2, tracker.estimatedMissedBatches)
        assertEquals(240L, tracker.largestGapMs)
        assertTrue(tracker.recentPacketLossRate > 0.0)

        tracker.reset()
        assertEquals(0, tracker.duplicateSkips)
        assertEquals(0, tracker.estimatedMissedBatches)
        assertTrue(!tracker.shouldSkip(5000))
    }

    @Test
    fun `switching provider delegates close to both sides`() {
        var bleClosed = false
        var fakeClosed = false
        val ble = object : com.flowtimer.sensor.domain.SensorProvider {
            override val connectionState =
                kotlinx.coroutines.flow.MutableStateFlow(com.flowtimer.sensor.domain.SensorConnectionState.DISCONNECTED)
            override val samples = kotlinx.coroutines.flow.emptyFlow<com.flowtimer.sensor.domain.SensorSample>()
            override val deviceEvents = kotlinx.coroutines.flow.emptyFlow<com.flowtimer.sensor.domain.DeviceEvent>()
            override val connectedDeviceId = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
            override val health = kotlinx.coroutines.flow.MutableStateFlow(com.flowtimer.sensor.domain.SensorHealth())
            override suspend fun connect(deviceId: String?) = com.flowtimer.sensor.domain.SensorResult.Success(Unit)
            override suspend fun disconnect() = Unit
            override suspend fun startStreaming() = Unit
            override suspend fun stopStreaming() = Unit
            override fun close() { bleClosed = true }
        }
        val fake = object : com.flowtimer.sensor.domain.SensorProvider by ble {
            override fun close() { fakeClosed = true }
        }
        // Delegation syntax above would share ble.close; use a second fake explicitly.
        val switching = SwitchingSensorProvider(ble, fake)
        switching.close()
        assertTrue(bleClosed)
        assertTrue(fakeClosed)
    }
}
