package com.flowtimer.app.sensor

/** In-process only. No raw trace or device key is persisted in training rows. */
data class ConfirmedSetLearning(
    val set: CounterSetKey,
    val confirmedReps: Int,
    val source: RepSource,
    val origin: RepConfirmationOrigin,
    val independentlyConfirmed: Boolean,
    val result: RepCountResult?,
) {
    /** A machine proposal is provenance, never independent ground truth. */
    val eligibleForLearning: Boolean get() {
        val stopped = result ?: return false
        val trace = stopped.trace ?: return false
        return independentlyConfirmed && origin == RepConfirmationOrigin.MANUAL_ENTRY &&
            source in setOf(RepSource.MANUAL, RepSource.SENSOR_CORRECTED) && confirmedReps > 0 &&
            stopped.abortReason == null && stopped.signalQuality != com.flowtimer.sensor.domain.SignalQuality.UNRELIABLE &&
            trace.samples.isNotEmpty() && trace.signalQuality != com.flowtimer.sensor.domain.SignalQuality.UNRELIABLE &&
            stopped.key.set == set && trace.exerciseId == set.exerciseId &&
            trace.deviceId == stopped.key.deviceId && trace.profileRevision == stopped.key.profileRevision
    }
}

fun interface ConfirmedSetLearningSink {
    suspend fun onCommitted(set: ConfirmedSetLearning)
}

/** Group 2B replaces this explicit disabled learning policy, not the recorder. */
object NoConfirmedSetLearning : ConfirmedSetLearningSink {
    override suspend fun onCommitted(set: ConfirmedSetLearning) = Unit
}
