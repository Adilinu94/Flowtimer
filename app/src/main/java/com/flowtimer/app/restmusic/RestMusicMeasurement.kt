package com.flowtimer.app.restmusic

/**
 * One timing sample per finished rest, written by the orchestrator at the
 * transition out of the rest and logged only by debuggable builds.
 *
 * [deltaMs] is the raw file position minus the drop. When the latency offset is
 * correct, it sits near `-offset`; [audibleDeltaMs] adds the offset back and is
 * the value the acceptance uses. The sample contains numbers only: no title,
 * no path.
 */
data class RestMusicMeasurement(
    val dropMs: Long,
    val deadlineElapsedMs: Long,
    val startMs: Long,
    val positionAtDeadlineMs: Long,
    val deltaMs: Long,
    val offsetMs: Int,
    val audibleDeltaMs: Long,
)
