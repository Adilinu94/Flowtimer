package com.flowtimer.app.sensor

import android.util.Log
import com.flowtimer.app.sensor.data.RoomCalibrationProfileRepository
import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.RepCountPlausibility
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.calibration.CalibrationRefiner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Outcome of one shadow-learning evaluation (plan §9.1). */
enum class ShadowLearningOutcome {
    SKIPPED_NOT_ELIGIBLE,
    SKIPPED_IMPLAUSIBLE,
    SKIPPED_NOT_REPRODUCIBLE,
    CANDIDATE_COMPUTED,
}

/** Compact, trace-free shadow report (settings/diagnostics surface). */
data class ShadowLearningReport(
    val outcome: ShadowLearningOutcome,
    val setToken: String,
    val profileRevision: Int,
)

/**
 * Shadow-first learner (plan §1.4/§9.1): consumes post-commit payloads from
 * a bounded queue, replays the confirmed count against the stored profile
 * and reports whether a candidate WOULD be computable — it never persists
 * or activates anything. The recorder loop only enqueues (non-blocking);
 * all replay work happens here, serialized, on a worker dispatcher.
 */
class ProfileLearner(
    scope: CoroutineScope,
    private val traceStore: TraceStore,
    private val profileFor: suspend (exerciseId: String, deviceId: String) -> CalibrationProfile?,
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.Default,
    /** Refine seam for tests; production uses the rollout-locked refiner. */
    private val refine: (
        samples: List<com.flowtimer.sensor.domain.SensorSample>,
        correctedReps: Int,
        profile: CalibrationProfile,
    ) -> CalibrationProfile? = CalibrationRefiner::refine,
) : ConfirmedSetLearningSink {

    private val queue = Channel<ConfirmedSetLearning>(QUEUE_CAPACITY)
    private val _lastReport = MutableStateFlow<ShadowLearningReport?>(null)
    val lastReport: StateFlow<ShadowLearningReport?> = _lastReport.asStateFlow()
    private val _droppedCount = MutableStateFlow(0)
    val droppedCount: StateFlow<Int> = _droppedCount.asStateFlow()

    /** Bumped by [clearQueue]; in-flight evaluations discard their result. */
    @Volatile
    private var generation = 0L

    init {
        scope.launch {
            for (item in queue) {
                try {
                    process(item)
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    // Learning must never kill the processing loop (and the
                    // recorder is already decoupled from it by design).
                    Log.w(TAG, "shadow learning failed for set ${item.set.setToken}", t)
                    _lastReport.value =
                        ShadowLearningReport(
                            ShadowLearningOutcome.SKIPPED_NOT_REPRODUCIBLE,
                            item.set.setToken,
                            item.profileRevision,
                        )
                }
            }
        }
    }

    /** Non-blocking enqueue; a full queue drops the shadow evaluation only. */
    override suspend fun onCommitted(set: ConfirmedSetLearning) {
        if (!queue.trySend(set).isSuccess) {
            _droppedCount.value += 1
        }
    }

    /**
     * Wipe path (plan §6.4): invalidate in-flight work, drain the queue and
     * empty the trace store BEFORE the database wipe runs, so no learner
     * can write a trace/profile object back afterwards.
     */
    fun clearQueue() {
        generation++
        while (queue.tryReceive().isSuccess) {
            // drain
        }
        traceStore.clear()
    }

    private suspend fun process(item: ConfirmedSetLearning) {
        val gen = generation
        val key = item.resultKey
        val trace = key?.let { traceStore.take(it) }
        if (key == null || !item.eligibleWithTrace(trace)) {
            report(ShadowLearningOutcome.SKIPPED_NOT_ELIGIBLE, item)
            return
        }
        // Eligible implies a present trace; keep the compiler honest.
        val validTrace = trace ?: run {
            report(ShadowLearningOutcome.SKIPPED_NOT_ELIGIBLE, item)
            return
        }
        if (validTrace.plausibility?.verdict == RepCountPlausibility.Verdict.SUSPICIOUS) {
            report(ShadowLearningOutcome.SKIPPED_IMPLAUSIBLE, item)
            return
        }
        val profile =
            try {
                profileFor(item.set.exerciseId, key.deviceId)
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w(TAG, "profile load failed for shadow learning", t)
                null
            }
        if (profile == null || profile.revision != key.profileRevision ||
            profile.exerciseId != item.set.exerciseId || profile.deviceId != key.deviceId
        ) {
            report(ShadowLearningOutcome.SKIPPED_NOT_ELIGIBLE, item)
            return
        }
        val candidate =
            withContext(workerDispatcher) {
                refine(validTrace.samples, item.confirmedReps, profile)
            }
        if (gen != generation) return // wiped mid-flight: discard silently
        report(
            if (candidate != null) ShadowLearningOutcome.CANDIDATE_COMPUTED else ShadowLearningOutcome.SKIPPED_NOT_REPRODUCIBLE,
            item,
        )
    }

    private fun report(outcome: ShadowLearningOutcome, item: ConfirmedSetLearning) {
        _lastReport.value = ShadowLearningReport(outcome, item.set.setToken, item.profileRevision)
    }

    companion object {
        private const val TAG = "ProfileLearner"
        const val QUEUE_CAPACITY = 16

        /** Convenience factory wiring the Room repository loader. */
        fun withRepository(
            scope: CoroutineScope,
            traceStore: TraceStore,
            repository: RoomCalibrationProfileRepository,
            workerDispatcher: CoroutineDispatcher = Dispatchers.Default,
        ): ProfileLearner =
            ProfileLearner(
                scope = scope,
                traceStore = traceStore,
                profileFor = { exerciseId, deviceId ->
                    (repository.load(exerciseId, deviceId) as? SensorResult.Success)?.value
                },
                workerDispatcher = workerDispatcher,
            )
    }
}
