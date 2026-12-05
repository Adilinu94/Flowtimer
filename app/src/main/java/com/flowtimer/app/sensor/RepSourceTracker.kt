package com.flowtimer.app.sensor

/**
 * Per-set intent, never inferred from numerical equality with a machine.
 *
 * Tracks WHEN the user edited relative to machine visibility (plan §8.2):
 * edits before any live value was visible are blind; edits while the live
 * count (WORK panel) or a finished proposal (pending card) could be seen
 * are assisted corrections. Callers pass [noteUserEdit]'s flag from the
 * actual engagement state — the tracker itself knows no UI.
 */
class RepSourceTracker {
    private var editedBeforeLive = false
    private var editedAfterLive = false

    /** Any edit in this set (pre-boundary default selection, plan §8.3). */
    val edited: Boolean
        get() = editedBeforeLive || editedAfterLive

    fun noteUserEdit(afterLiveVisible: Boolean = false) {
        if (afterLiveVisible) editedAfterLive = true else editedBeforeLive = true
    }

    fun reset() {
        editedBeforeLive = false
        editedAfterLive = false
    }

    fun source(engaged: Boolean, origin: RepConfirmationOrigin): RepSource = when {
        !engaged -> RepSource.MANUAL
        origin == RepConfirmationOrigin.MANUAL_ENTRY -> RepSource.SENSOR_CORRECTED
        origin == RepConfirmationOrigin.PLANNED_FALLBACK -> RepSource.SENSOR_UNUSABLE
        else -> RepSource.SENSOR
    }

    /**
     * Truth quality of the eventual confirmation (plan §8.2). A manual entry
     * made before the live value existed stays blind even if the counter
     * engaged afterwards; any edit after visibility is assisted.
     */
    fun truthQuality(engaged: Boolean, origin: RepConfirmationOrigin): TruthQuality = when (origin) {
        RepConfirmationOrigin.PLANNED_FALLBACK -> TruthQuality.PLANNED_FALLBACK
        RepConfirmationOrigin.LIVE_ACCEPTED,
        RepConfirmationOrigin.RECOUNT_ACCEPTED,
        -> TruthQuality.MACHINE_ACCEPTED

        RepConfirmationOrigin.MANUAL_ENTRY ->
            if (editedAfterLive) TruthQuality.ASSISTED_CORRECTION else TruthQuality.BLIND_MANUAL
    }
}
