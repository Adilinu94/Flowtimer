package com.flowtimer.app.ui.sensor

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.res.stringResource
import com.flowtimer.app.R
import com.flowtimer.sensor.domain.SensorErrorReason
import com.flowtimer.sensor.domain.SignalQuality

/**
 * Navigation/permissions actions owned by `AppRoot` (plan §4.10). Provided
 * once at the root so deep composables (settings section, WORK panel) can
 * trigger permission requests and overlay routes without exploding the
 * existing screen signatures.
 */
data class RepCounterNavActions(
    /** Open the calibration-management overlay. */
    val openProfiles: () -> Unit = {},
    /** Open the calibration wizard for [exerciseId] (stage minimised first). */
    val openCalibration: (String) -> Unit = {},
    /** Ask for BLE permissions via the AppRoot permission host. */
    val requestPermissions: () -> Unit = {},
)

val LocalRepCounterNav = staticCompositionLocalOf { RepCounterNavActions() }

/**
 * Short, privacy-safe device label (plan §5.7): last four hex chars of the
 * BLE address, e.g. "A1B2". The full address is a technical key and is
 * never shown in UI, logs or exports.
 */
fun shortDeviceLabel(deviceId: String): String =
    deviceId.filter { it.isLetterOrDigit() }.takeLast(4).uppercase()

@Composable
fun counterShortLabel(deviceId: String): String =
    stringResource(R.string.rep_counter_short_label, shortDeviceLabel(deviceId))

/** Localized, classified counter errors — never raw exception text (plan §14). */
@Composable
fun sensorErrorReasonText(reason: SensorErrorReason): String =
    stringResource(
        when (reason) {
            SensorErrorReason.PERMISSION_DENIED -> R.string.rep_error_permission
            SensorErrorReason.BLUETOOTH_OFF -> R.string.rep_error_bluetooth_off
            SensorErrorReason.ADAPTER_UNAVAILABLE -> R.string.rep_error_adapter_unavailable
            SensorErrorReason.NOT_FOUND -> R.string.rep_error_not_found
            SensorErrorReason.TIMEOUT -> R.string.rep_error_timeout
            SensorErrorReason.DISCONNECTED -> R.string.rep_error_disconnected
            SensorErrorReason.SERVICE_MISSING -> R.string.rep_error_service_missing
            SensorErrorReason.PROTOCOL -> R.string.rep_error_protocol
            SensorErrorReason.UNKNOWN,
            SensorErrorReason.PROFILE_STALE,
            SensorErrorReason.PROFILE_INVALID,
            -> R.string.rep_error_unknown
        },
    )

@Composable
fun signalQualityText(quality: SignalQuality): String =
    stringResource(
        when (quality) {
            SignalQuality.GOOD -> R.string.rep_counter_quality_good
            SignalQuality.DEGRADED -> R.string.rep_counter_quality_degraded
            SignalQuality.UNRELIABLE -> R.string.rep_counter_quality_unreliable
        },
    )
