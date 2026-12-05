package com.flowtimer.app.sensor

import android.content.pm.ServiceInfo

/**
 * Live inputs for the foreground-service type decision (plan §5.6). Produced
 * centrally in `FlowtimerApp` — never per screen — so the timer service and
 * the UI can never disagree about why the service is foreground.
 */
data class ForegroundNeeds(
    /** A guided session is running (phone sensor rest timer). */
    val timerSessionActive: Boolean = false,
    /** Rest music is actually playing (not merely configured). */
    val mediaPlaybackActive: Boolean = false,
    /** The BLE counter is streaming samples right now. */
    val counterStreaming: Boolean = false,
    /** The calibration wizard is collecting samples right now. */
    val calibrationActive: Boolean = false,
    /** The BLE permissions for the requested operation are granted. */
    val blePermissionsGranted: Boolean = false,
    val sdkInt: Int = 0,
)

/**
 * Pure type-mask calculation (plan §5.6):
 * - `specialUse` is the timer's base type (existing subtype "rest timer").
 * - `mediaPlayback` joins only while rest music actually plays.
 * - `connectedDevice` joins ONLY while a counter really streams (or a
 *   calibration collects) AND the BLE permissions are granted. Connecting
 *   alone does not justify the type.
 *
 * A type once promoted inside one service lifetime is never claimed to be
 * removed again; dropping out of the mask only stops *new* promotions.
 */
object SensorForegroundPolicy {
    const val TYPE_SPECIAL_USE = ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
    const val TYPE_MEDIA_PLAYBACK = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
    const val TYPE_CONNECTED_DEVICE = ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE

    fun requiredTypes(needs: ForegroundNeeds): Int {
        var types = TYPE_SPECIAL_USE
        if (needs.mediaPlaybackActive) types = types or TYPE_MEDIA_PLAYBACK
        val bleActive = needs.counterStreaming || needs.calibrationActive
        if (bleActive && needs.blePermissionsGranted) {
            types = types or TYPE_CONNECTED_DEVICE
        }
        return types
    }

    /** True when the mask asks for the connected-device type. */
    fun needsConnectedDeviceType(needs: ForegroundNeeds): Boolean =
        requiredTypes(needs) and TYPE_CONNECTED_DEVICE != 0
}
