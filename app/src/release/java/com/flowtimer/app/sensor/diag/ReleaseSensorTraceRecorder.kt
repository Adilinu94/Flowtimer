package com.flowtimer.app.sensor.diag

import android.content.Context
import com.flowtimer.app.sensor.RepCountResult

/**
 * Release twin of the debug recorder (plan §10.2): a hard no-op without
 * any write path. Raw traces can never be recorded or exported from a
 * release build, regardless of flags or intents.
 */
class ReleaseSensorTraceRecorder : SensorTraceRecorder {
    override val enabled: Boolean = false

    override fun setEnabled(enabled: Boolean) = Unit

    override fun recordSet(result: RepCountResult) = Unit

    override fun clearTraces() = Unit
}

/** Release factory (debug source set provides the JSONL-writing twin). */
object SensorTraceRecorders {
    fun create(context: Context): SensorTraceRecorder = ReleaseSensorTraceRecorder()
}
