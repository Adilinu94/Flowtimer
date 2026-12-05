package com.flowtimer.app.sensor.diag

import com.flowtimer.app.sensor.RepCountResult

/**
 * Raw-trace recording seam (plan §10.2).
 *
 * Contract: debug source set writes bounded JSONL under
 * `filesDir/sensor-traces/` ONLY while explicitly enabled in a debug
 * build; the release source set is a no-op without any write path.
 * Implementations are provided per build type by
 * [SensorTraceRecorders] (same factory object, one per source set).
 */
interface SensorTraceRecorder {
    /** Whether recording is currently armed (always false in release). */
    val enabled: Boolean

    /** Arms/disarms recording (debug builds only; release ignores this). */
    fun setEnabled(enabled: Boolean)

    /** Records one finished set including its trace, when enabled. */
    fun recordSet(result: RepCountResult)

    /** Deletes all recorded trace files (debug settings hygiene). */
    fun clearTraces()
}
