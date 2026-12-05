package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.RepCountPlausibility
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.SensorSample
import com.flowtimer.sensor.domain.SetTrace
import com.flowtimer.sensor.domain.SignalQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Plan §9.1 shadow learner: computes candidates and reports, but NEVER
 * persists or activates a profile. Trace-level gates (missing/stale/empty
 * trace, implausible set, assisted truth) skip without touching the refiner.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileLearnerShadowTest {
    private val setKey = CounterSetKey("session", "set-1", "exercise")
    private val resultKey = RepResultKey(setKey, "chip", 1, 7L)
    private val profile = CalibrationProfile(
        exerciseId = "exercise",
        deviceId = "chip",
        rotationAxis = listOf(1.0, 0.0, 0.0),
        gyroBias = listOf(0.0, 0.0, 0.0),
        repTemplate = List(64) { 0.1 },
        expectedProminence = 50.0,
        detectionThreshold = 10.0,
        noiseFloor = 1.0,
        expectedDurationMs = 2000.0,
        revision = 1,
    )

    private fun trace(
        revision: Int = 1,
        samples: List<SensorSample> = listOf(SensorSample(0L, 0.0, 0.0, 1.0, 10.0, 0.0, 0.0)),
        plausibility: RepCountPlausibility.Result? = null,
    ) = SetTrace(
        exerciseId = "exercise",
        deviceId = "chip",
        engineVersion = RepEngineVersion.V2_RELIABLE,
        profileRevision = revision,
        samples = samples,
        repEvents = emptyList(),
        predictedReps = 8,
        signalQuality = SignalQuality.GOOD,
        startedAtMs = 0L,
        durationMs = 1000L,
        plausibility = plausibility,
    )

    private fun payload(
        truth: TruthQuality = TruthQuality.BLIND_MANUAL,
        source: RepSource = RepSource.SENSOR_CORRECTED,
        origin: RepConfirmationOrigin = RepConfirmationOrigin.MANUAL_ENTRY,
    ) = ConfirmedSetLearning(
        set = setKey,
        confirmedReps = 8,
        source = source,
        origin = origin,
        independentlyConfirmed = truth == TruthQuality.BLIND_MANUAL,
        result = RepCountResult(resultKey, 8, SignalQuality.GOOD),
        truthQuality = truth,
    )

    @Test
    fun `blind truth with trace computes a shadow candidate and stores nothing`() = runTest {
        val store = TraceStore()
        store.put(resultKey, trace())
        var refineCalls = 0
        val learner = ProfileLearner(
            scope = CoroutineScope(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)),
            traceStore = store,
            profileFor = { _, _ -> profile },
            workerDispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler),
            refine = { _, _, p -> refineCalls++; p },
        )
        learner.onCommitted(payload())
        advanceUntilIdle()
        assertEquals(1, refineCalls)
        assertEquals(ShadowLearningOutcome.CANDIDATE_COMPUTED, learner.lastReport.value?.outcome)
        // The trace was taken exactly once; nothing was persisted anywhere.
        assertNull(store.peek(resultKey))
    }

    @Test
    fun `missing trace skips without calling the refiner`() = runTest {
        val store = TraceStore()
        var refineCalls = 0
        val learner = ProfileLearner(
            scope = CoroutineScope(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)),
            traceStore = store,
            profileFor = { _, _ -> profile },
            workerDispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler),
            refine = { _, _, p -> refineCalls++; p },
        )
        learner.onCommitted(payload())
        advanceUntilIdle()
        assertEquals(0, refineCalls)
        assertEquals(ShadowLearningOutcome.SKIPPED_NOT_ELIGIBLE, learner.lastReport.value?.outcome)
    }

    @Test
    fun `assisted correction and machine acceptance never reach the refiner`() = runTest {
        val store = TraceStore()
        var refineCalls = 0
        val learner = ProfileLearner(
            scope = CoroutineScope(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)),
            traceStore = store,
            profileFor = { _, _ -> profile },
            workerDispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler),
            refine = { _, _, p -> refineCalls++; p },
        )
        store.put(resultKey, trace())
        learner.onCommitted(payload(truth = TruthQuality.ASSISTED_CORRECTION))
        advanceUntilIdle()
        assertEquals(0, refineCalls)
        assertEquals(ShadowLearningOutcome.SKIPPED_NOT_ELIGIBLE, learner.lastReport.value?.outcome)

        store.put(resultKey, trace())
        learner.onCommitted(
            payload(
                truth = TruthQuality.MACHINE_ACCEPTED,
                source = RepSource.SENSOR,
                origin = RepConfirmationOrigin.LIVE_ACCEPTED,
            ),
        )
        advanceUntilIdle()
        assertEquals(0, refineCalls)
    }

    @Test
    fun `suspicious plausibility and stale trace revision skip distinctly`() = runTest {
        val store = TraceStore()
        var refineCalls = 0
        val learner = ProfileLearner(
            scope = CoroutineScope(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)),
            traceStore = store,
            profileFor = { _, _ -> profile },
            workerDispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler),
            refine = { _, _, p -> refineCalls++; p },
        )
        val suspicious = RepCountPlausibility.Result(2.0, 3, 0.9, RepCountPlausibility.Verdict.SUSPICIOUS, 8)
        store.put(resultKey, trace(plausibility = suspicious))
        learner.onCommitted(payload())
        advanceUntilIdle()
        assertEquals(ShadowLearningOutcome.SKIPPED_IMPLAUSIBLE, learner.lastReport.value?.outcome)

        store.put(resultKey, trace(revision = 99))
        learner.onCommitted(payload())
        advanceUntilIdle()
        assertEquals(ShadowLearningOutcome.SKIPPED_NOT_ELIGIBLE, learner.lastReport.value?.outcome)
        assertEquals(0, refineCalls)
    }

    @Test
    fun `non-reproducible count reports skipped-not-reproducible`() = runTest {
        val store = TraceStore()
        store.put(resultKey, trace())
        val learner = ProfileLearner(
            scope = CoroutineScope(kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler)),
            traceStore = store,
            profileFor = { _, _ -> profile },
            workerDispatcher = kotlinx.coroutines.test.UnconfinedTestDispatcher(testScheduler),
            refine = { _, _, _ -> null },
        )
        learner.onCommitted(payload())
        advanceUntilIdle()
        assertEquals(ShadowLearningOutcome.SKIPPED_NOT_REPRODUCIBLE, learner.lastReport.value?.outcome)
    }

    @Test
    fun `clearQueue empties the trace store`() {
        val store = TraceStore()
        val learner = ProfileLearner(
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Unconfined),
            traceStore = store,
            profileFor = { _, _ -> profile },
        )
        store.put(resultKey, trace())
        learner.clearQueue()
        assertEquals(0, store.size)
        assertTrue(learner.droppedCount.value == 0)
    }
}
