package com.flowtimer.sensor.domain

/**
 * Typisiertes Ergebnis der Sensor-Schicht — Gegenstück zu Fusion [AppResult],
 * ohne Abhängigkeit auf :core:common.
 *
 * Flowtimer hat keinen geschlossenen App-Fehlervertrag (ADR B-8), deshalb
 * bekommt die Sensor-Schicht ihren eigenen.
 */
sealed interface SensorResult<out T> {
    data class Success<T>(val value: T) : SensorResult<T>
    data class Failure(val error: SensorFailure) : SensorResult<Nothing>

    companion object {
        fun <T> success(value: T): SensorResult<T> = Success(value)
        fun failure(error: SensorFailure): SensorResult<Nothing> = Failure(error)
    }
}

sealed interface SensorFailure {
    data class PermissionDenied(val permission: String) : SensorFailure
    data class Reason(val reason: SensorErrorReason) : SensorFailure
    data class Unknown(val debugMessage: String?) : SensorFailure

    /** Profile state moved on (stale expected revision / payload conflict). */
    data class ProfileStale(val debugMessage: String?) : SensorFailure

    /** Stored or incoming profile failed strict validation (recalibrate). */
    data class ProfileInvalid(val debugMessage: String?) : SensorFailure
}

inline fun <T, R> SensorResult<T>.map(transform: (T) -> R): SensorResult<R> =
    when (this) {
        is SensorResult.Success -> SensorResult.Success(transform(value))
        is SensorResult.Failure -> this
    }

inline fun <T, R> SensorResult<T>.flatMap(transform: (T) -> SensorResult<R>): SensorResult<R> =
    when (this) {
        is SensorResult.Success -> transform(value)
        is SensorResult.Failure -> this
    }

inline fun <T> SensorResult<T>.onSuccess(action: (T) -> Unit): SensorResult<T> {
    if (this is SensorResult.Success) action(value)
    return this
}

inline fun <T> SensorResult<T>.onFailure(action: (SensorFailure) -> Unit): SensorResult<T> {
    if (this is SensorResult.Failure) action(error)
    return this
}

fun <T> SensorResult<T>.getOrNull(): T? = (this as? SensorResult.Success)?.value
fun <T> SensorResult<T>.errorOrNull(): SensorFailure? = (this as? SensorResult.Failure)?.error
