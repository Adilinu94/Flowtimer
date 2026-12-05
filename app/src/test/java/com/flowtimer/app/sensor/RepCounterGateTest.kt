package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.SensorClock
import com.flowtimer.sensor.domain.SensorConnectionState
import com.flowtimer.sensor.domain.SensorHealth
import com.flowtimer.sensor.domain.SensorProvider
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.SensorSample
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan §4.1/§4.10 + permission-revocation resume case: the durable
 * feature gate and mid-session revocation (provider stops streaming)
 * abort only the counter — never the session, which this controller
 * cannot touch by construction.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RepCounterGateTest {
    private class Provider : SensorProvider {
        override val connectionState = MutableStateFlow(SensorConnectionState.STREAMING)
        override val connectedDeviceId = MutableStateFlow<String?>("chip")
        override val samples = MutableSharedFlow<SensorSample>()
        override val deviceEvents = MutableSharedFlow<com.flowtimer.sensor.domain.DeviceEvent>()
        override val health = MutableStateFlow(SensorHealth(connectionState = SensorConnectionState.STREAMING))
        override suspend fun connect(deviceId: String?) = SensorResult.Success(Unit)
        override suspend fun disconnect() { connectionState.value = SensorConnectionState.DISCONNECTED }
        override suspend fun startStreaming() = Unit
        override suspend fun stopStreaming() = Unit
    }

    private val key = CounterSetKey("session", "set1", "exercise")
    private val now = object : SensorClock {
        override fun elapsedRealtimeMs() = 1000L
        override fun epochMillis() = 1000L
    }
    private fun profile() = CalibrationProfile(
        "exercise", "chip", listOf(1.0, 0.0, 0.0), listOf(0.0, 0.0, 0.0), emptyList(), 30.0,
        detectionThreshold = 10.0, noiseFloor = 1.0, expectedDurationMs = 2000.0,
    )

    @Test
    fun `disabled feature gate refuses every start without touching state`() = runTest {
        val controller = RepCounterController(
            Provider(), { _, _ -> profile() }, now, backgroundScope,
            StandardTestDispatcher(testScheduler),
            counterEnabled = { false },
        )
        assertFalse(controller.start(key))
        assertEquals(RepCounterPhase.IDLE, controller.phase.value)
        controller.close()
    }

    @Test
    fun `stream loss after stop invalidates the retained result on resume`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(
            provider, { _, _ -> profile() }, now, backgroundScope,
            StandardTestDispatcher(testScheduler),
        )
        assertTrue(controller.start(key))
        runCurrent()
        val stopped = controller.stopCounting(key)!!
        assertEquals(null, stopped.abortReason)

        // Revocation/disconnect between stop and resume: revalidation must
        // refuse the stale result instead of resurrecting it.
        provider.disconnect()
        val resumed = controller.stopCounting(key)!!
        assertEquals(com.flowtimer.sensor.domain.SetAbortReason.DISCONNECT, resumed.abortReason)
        controller.close()
    }
}
