package com.flowtimer.app.sensor

/** Per-set intent, never inferred from numerical equality with a machine. */
class RepSourceTracker {
    var edited: Boolean = false
        private set
    fun noteUserEdit() { edited = true }
    fun reset() { edited = false }
    fun source(engaged: Boolean, origin: RepConfirmationOrigin): RepSource = when {
        !engaged -> RepSource.MANUAL
        origin == RepConfirmationOrigin.MANUAL_ENTRY -> RepSource.SENSOR_CORRECTED
        origin == RepConfirmationOrigin.PLANNED_FALLBACK -> RepSource.SENSOR_UNUSABLE
        else -> RepSource.SENSOR
    }
}
