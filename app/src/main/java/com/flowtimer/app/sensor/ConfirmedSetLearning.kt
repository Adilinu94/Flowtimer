package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.SetAbortReason
import com.flowtimer.sensor.domain.SetTrace
import com.flowtimer.sensor.domain.SignalQuality

/**
 * Post-commit learning payload (plan §8.5). In-process only: no raw trace
 * and no device key is persisted in training rows. The trace itself is
 * handed over through [TraceStore]; [result] in the live flow carries the
 * trace-free summary (key, quality, abort reason) so the recorder can gate
 * on identity/quality synchronously while the arm trace-needing decision
 * stays with the learner.
 */
data class ConfirmedSetLearning(
    val set: CounterSetKey,
    val confirmedReps: Int,
    val source: RepSource,
    val origin: RepConfirmationOrigin,
    val independentlyConfirmed: Boolean,
    val result: RepCountResult?,
    /** Explicit tracker verdict; null only for legacy constructions. */
    val truthQuality: TruthQuality? = null,
) {
    /** Tracker verdict, or the derived fallback for legacy payloads. */
    val effectiveTruthQuality: TruthQuality
        get() = truthQuality ?: deriveTruthQuality(source, origin, independentlyConfirmed)

    val resultKey: RepResultKey?
        get() = result?.key

    val profileRevision: Int
        get() = result?.key?.profileRevision ?: 0

    /**
     * Recorder-side gate (trace-free): identity, quality and truth must
     * already disqualify machine-accepted/planned/aborted payloads before
     * anything reaches the learner queue.
     */
    val eligibleForLearning: Boolean get() {
        val stopped = result ?: return false
        return effectiveTruthQuality == TruthQuality.BLIND_MANUAL &&
            origin == RepConfirmationOrigin.MANUAL_ENTRY &&
            source in setOf(RepSource.MANUAL, RepSource.SENSOR_CORRECTED) && confirmedReps > 0 &&
            stopped.abortReason == null && stopped.signalQuality != SignalQuality.UNRELIABLE &&
            stopped.key.set == set && stopped.key.profileRevision == profileRevision
    }

    /**
     * Learner-side gate (plan §9.1): same as [eligibleForLearning] plus a
     * complete, identity-matching trace from the [TraceStore].
     */
    fun eligibleWithTrace(trace: SetTrace?): Boolean {
        if (!eligibleForLearning || trace == null) return false
        val stopped = result ?: return false
        return trace.samples.isNotEmpty() && trace.signalQuality != SignalQuality.UNRELIABLE &&
            trace.exerciseId == set.exerciseId &&
            trace.deviceId == stopped.key.deviceId && trace.profileRevision == stopped.key.profileRevision
    }

    /** Abort reason carried by the trace-free result summary (diagnostics). */
    val abortReason: SetAbortReason?
        get() = result?.abortReason
}

fun interface ConfirmedSetLearningSink {
    suspend fun onCommitted(set: ConfirmedSetLearning)
}

/** Explicit disabled learning policy (tests/previews without a learner). */
object NoConfirmedSetLearning : ConfirmedSetLearningSink {
    override suspend fun onCommitted(set: ConfirmedSetLearning) = Unit
}
