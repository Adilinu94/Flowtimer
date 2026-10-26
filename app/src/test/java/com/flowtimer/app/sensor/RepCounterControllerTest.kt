package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class RepCounterControllerTest {
    private class Provider : SensorProvider {
        override val connectionState = MutableStateFlow(SensorConnectionState.STREAMING)
        override val connectedDeviceId = MutableStateFlow<String?>("chip")
        override val samples = MutableSharedFlow<SensorSample>()
        override val deviceEvents = MutableSharedFlow<DeviceEvent>()
        override val health = MutableStateFlow(SensorHealth(connectionState = SensorConnectionState.STREAMING))
        override suspend fun connect(deviceId: String?) = SensorResult.Success(Unit)
        override suspend fun disconnect() { connectionState.value = SensorConnectionState.DISCONNECTED }
        override suspend fun startStreaming() = Unit
        override suspend fun stopStreaming() = Unit
    }
    private val key = CounterSetKey("session", "set1", "exercise")
    private fun profile() = CalibrationProfile("exercise", "chip", listOf(1.0, 0.0, 0.0),
        listOf(0.0, 0.0, 0.0), emptyList(), 30.0, detectionThreshold = 10.0,
        noiseFloor = 1.0, expectedDurationMs = 2000.0)
    private fun clock() = object : SensorClock {
        override fun elapsedRealtimeMs() = 1000L
        override fun epochMillis() = 1000L
    }
    @Test fun `start is serialized immediate and finish is retained until consumed`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        assertTrue(controller.start(key))
        assertFalse(controller.start(key))
        runCurrent()
        assertEquals(RepCounterPhase.COUNTING, controller.phase.value)
        provider.samples.emit(SensorSample(0, 0.0, 0.0, 1.0, 0.0, 0.0, 0.0))
        runCurrent()
        val result = controller.finish(key)!!
        assertEquals(1, result.trace!!.samples.size)
        assertSame(result, controller.finish(key))
        assertSame(result, controller.consume(result.key))
        assertNull(controller.consume(result.key))
        controller.close()
    }
    @Test fun `abort cancels delayed lookup and never resurrects counting`() = runTest {
        val gate = CompletableDeferred<CalibrationProfile?>()
        val controller = RepCounterController(Provider(), { _, _ -> gate.await() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        val start = async { controller.start(key) }
        runCurrent()
        controller.abort(SetAbortReason.CLEARED)
        gate.complete(profile())
        assertFalse(start.await())
        assertEquals(RepCounterPhase.IDLE, controller.phase.value)
        assertNull(controller.lastResult.value)
        controller.close()
    }
    @Test fun `disconnect invalidates only previously engaged count and releases collectors`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        provider.disconnect(); runCurrent()
        assertEquals(CounterAvailability.ABORTED, controller.availability.value)
        assertEquals(SetAbortReason.DISCONNECT, controller.finish(key)!!.abortReason)
        controller.abort(SetAbortReason.CLEARED); runCurrent()
        assertEquals(0, provider.samples.subscriptionCount.value)
        controller.close()
        assertTrue(backgroundScope.isActive)
    }
    @Test fun `missing chip stream and profile are distinct`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> null }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        provider.connectedDeviceId.value = null
        assertFalse(controller.start(key)); assertEquals(CounterAvailability.NO_CHIP, controller.availability.value)
        controller.abort(SetAbortReason.CLEARED); provider.connectedDeviceId.value = "chip"
        provider.connectionState.value = SensorConnectionState.CONNECTED
        assertFalse(controller.start(key)); assertEquals(CounterAvailability.NOT_STREAMING, controller.availability.value)
        controller.abort(SetAbortReason.CLEARED); provider.connectionState.value = SensorConnectionState.STREAMING
        assertFalse(controller.start(key)); assertEquals(CounterAvailability.NO_PROFILE, controller.availability.value)
        controller.close()
    }
    @Test fun `concurrent starts allocate one generation and no extra collectors`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        val attempts = List(5) { async { controller.start(key) } }
        assertEquals(1, attempts.count { it.await() })
        runCurrent()
        assertEquals(1, provider.samples.subscriptionCount.value)
        assertFalse(controller.start(key.copy(setToken = "another")))
        controller.close(); runCurrent()
        assertEquals(0, provider.samples.subscriptionCount.value)
    }
    @Test fun `abort during finish cannot overwrite a later start`() = runTest {
        val provider = Provider()
        val stoppedLookup = CompletableDeferred<CalibrationProfile?>()
        var calls = 0
        val controller = RepCounterController(provider, { _, _ -> if (++calls == 2) stoppedLookup.await() else profile() },
            clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        val finish = async { controller.finish(key) }
        runCurrent()
        controller.abort(SetAbortReason.CLEARED)
        val next = async { controller.start(key.copy(setToken = "set2")) }
        assertNull(finish.await())
        assertTrue(next.await()); runCurrent()
        assertEquals(RepCounterPhase.COUNTING, controller.phase.value)
        assertNull(controller.lastResult.value)
        assertEquals(1, provider.samples.subscriptionCount.value)
        controller.close()
    }
    @Test fun `same WORK set can retry after chip and profile become available`() = runTest {
        val provider = Provider()
        var activeProfile: CalibrationProfile? = null
        val controller = RepCounterController(provider, { _, _ -> activeProfile }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        provider.connectedDeviceId.value = null
        assertFalse(controller.start(key))
        provider.connectedDeviceId.value = "chip"
        assertFalse(controller.start(key))
        activeProfile = profile()
        assertTrue(controller.start(key))
        controller.close()
    }
    @Test fun `profile revision change aborts counting and trace is discarded`() = runTest {
        val provider = Provider()
        val profiles = MutableStateFlow<CalibrationProfile?>(profile())
        val controller = RepCounterController(provider, { _, _ -> profiles.value }, clock(), backgroundScope,
            StandardTestDispatcher(testScheduler), { _, _ -> profiles })
        controller.start(key); runCurrent()
        profiles.value = profile().copy(revision = 2); runCurrent()
        val result = controller.finish(key)!!
        assertEquals(SetAbortReason.CALIBRATION_CHANGED, result.abortReason)
        assertFalse(result.usable)
        assertNull(result.trace)
        assertEquals(0, provider.samples.subscriptionCount.value)
        controller.close()
    }
    @Test fun `finish cancels pending start rather than counting after the phone boundary`() = runTest {
        val controller = RepCounterController(Provider(), { _, _ -> awaitCancellation() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        val start = async { controller.start(key) }; runCurrent()
        assertNull(controller.finish(key))
        assertFalse(start.await())
        assertEquals(RepCounterPhase.IDLE, controller.phase.value)
        controller.close()
    }
    @Test fun `button events outside bound work do nothing and duplicates do not restart counter`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        provider.deviceEvents.emit(DeviceEvent(1, DeviceEventId.COUNT_PRIMARY, 1000)); runCurrent()
        assertEquals(RepCounterPhase.IDLE, controller.phase.value)
        controller.start(key); runCurrent()
        provider.deviceEvents.emit(DeviceEvent(2, DeviceEventId.COUNT_PRIMARY, 1001)); runCurrent()
        val result = controller.lastResult.value!!
        provider.deviceEvents.emit(DeviceEvent(2, DeviceEventId.COUNT_PRIMARY, 1002)); runCurrent()
        assertSame(result, controller.lastResult.value)
        assertEquals(RepCounterPhase.STOPPED, controller.phase.value)
        controller.close()
    }
    @Test fun `primary button toggles counting only until physical set is finished`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        provider.deviceEvents.emit(DeviceEvent(10, DeviceEventId.COUNT_PRIMARY, 1000)); runCurrent()
        assertEquals(RepCounterPhase.STOPPED, controller.phase.value)
        provider.deviceEvents.emit(DeviceEvent(11, DeviceEventId.COUNT_PRIMARY, 1001)); runCurrent()
        assertEquals(RepCounterPhase.COUNTING, controller.phase.value)
        controller.finish(key); runCurrent()
        provider.deviceEvents.emit(DeviceEvent(12, DeviceEventId.COUNT_PRIMARY, 1002)); runCurrent()
        assertEquals(RepCounterPhase.STOPPED, controller.phase.value)
        assertEquals(0, provider.samples.subscriptionCount.value)
        controller.close()
    }
    @Test fun `waveform is bounded actual g values and ends with count lifecycle`() = runTest {
        val provider = Provider()
        var now = 0L
        val clock = object : SensorClock {
            override fun elapsedRealtimeMs() = now
            override fun epochMillis() = now
        }
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock, backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        repeat(300) { i ->
            now += 40
            provider.samples.emit(SensorSample(i * 20L, 0.0, 0.0, 2.0, 0.0, 0.0, 0.0)); runCurrent()
        }
        val snapshot = controller.waveform.value
        assertEquals(200, snapshot.size)
        assertTrue(snapshot.all { it == 2.0f })
        controller.finish(key); runCurrent()
        assertTrue(controller.waveform.value.isEmpty())
        assertEquals(200, snapshot.size)
        controller.close()
    }
    @Test fun `trace duration limit aborts and releases active collectors`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        advanceTimeBy(ActiveSetController.MAX_SET_DURATION_MS + 1); runCurrent()
        assertEquals(CounterAvailability.ABORTED, controller.availability.value)
        assertNull(controller.finish(key)!!.trace)
        assertEquals(0, provider.samples.subscriptionCount.value)
        controller.close()
    }
    @Test fun `stop freezes diagnostics recount and quality before trace clears core`() = runTest {
        val provider = Provider()
        val controller = RepCounterController(provider, { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        repeat(300) { i ->
            provider.samples.emit(SensorSample(i * 20L, 0.0, 0.0, 1.0,
                100 * kotlin.math.sin(i * 0.08), 0.0, 0.0)); runCurrent()
        }
        val result = controller.finish(key)!!
        assertEquals(SignalQuality.GOOD, result.signalQuality)
        assertNotNull(result.diagnostics)
        assertEquals(300, result.trace!!.samples.size)
        assertEquals(result.countedReps, result.trace.predictedReps)
        assertEquals(result.diagnostics, result.trace.diagnostics)
        assertSame(result, controller.finish(key))
        assertEquals(0, provider.samples.subscriptionCount.value)
        controller.close()
    }
    @Test fun `expiry releases stopped trace without cancelling parent scope`() = runTest {
        val controller = RepCounterController(Provider(), { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        val result = controller.finish(key)!!
        assertNotNull(result.trace)
        advanceTimeBy(RepCounterController.RESULT_RETENTION_MS + 1); runCurrent()
        assertNull(controller.lastResult.value!!.trace)
        assertFalse(controller.lastResult.value!!.usable)
        controller.close()
        assertTrue(backgroundScope.isActive)
    }
    @Test fun `stale keyed teardown cannot abort current generation`() = runTest {
        val controller = RepCounterController(Provider(), { _, _ -> profile() }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        controller.abortSet(key.copy(setToken = "old"), SetAbortReason.CLEARED)
        assertEquals(RepCounterPhase.COUNTING, controller.phase.value)
        controller.abortSet(key, SetAbortReason.CLEARED)
        assertEquals(RepCounterPhase.IDLE, controller.phase.value)
        controller.close()
    }
    @Test fun `profile replaced after counter stop cannot attach stale result at phone completion`() = runTest {
        var activeProfile = profile()
        val controller = RepCounterController(Provider(), { _, _ -> activeProfile }, clock(), backgroundScope, StandardTestDispatcher(testScheduler))
        controller.start(key); runCurrent()
        controller.stopCounting(key)
        activeProfile = activeProfile.copy(revision = 2)
        val result = controller.finish(key)!!
        assertEquals(SetAbortReason.CALIBRATION_CHANGED, result.abortReason)
        assertNull(result.trace)
        controller.close()
    }
}
