package com.flowtimer.sensor.domain

/**
 * Klassifizierter Grund eines Sensor-Fehlers.
 *
 * Fusion-Übernahme P3-Fix #27: die Datenschicht liefert einen stabilen Grund,
 * die UI-Schicht wählt den passenden String aus `strings.xml`.
 *
 * Flowtimer-Anpassung (B-8): kein AppError/AppResult — [SensorFailure] trägt
 * den Grund direkt.
 */
enum class SensorErrorReason {
    /** BLUETOOTH_SCAN/BLUETOOTH_CONNECT nicht erteilt. */
    PERMISSION_DENIED,

    /** Bluetooth-Adapter vorhanden, aber ausgeschaltet. */
    BLUETOOTH_OFF,

    /** Kein Bluetooth-Adapter (Emulator, Gerät ohne BLE). */
    ADAPTER_UNAVAILABLE,

    /** Scan lief durch, ohne einen Chip zu finden. */
    NOT_FOUND,

    /** Verbunden, aber der GATT-Dienst/die Charakteristik fehlt. */
    SERVICE_MISSING,

    /** Eine GATT-Operation hat nie geantwortet. */
    TIMEOUT,

    /** Der Chip sendet Pakete, die der Parser nicht versteht. */
    PROTOCOL,

    /** Die Verbindung wurde (remote) getrennt. */
    DISCONNECTED,

    /** Nicht klassifizierbar. */
    UNKNOWN,

    /** Profilstand hat sich bewegt (erwartete Revision/Payload-Konflikt). */
    PROFILE_STALE,

    /** Gespeichertes Profil ist korrupt — Neukalibrierung nötig. */
    PROFILE_INVALID,

    ;

    /** Token für Diagnoselogs — mit Präfix, damit ein Log-Leser sofort sieht, dass es kein freier Text ist. */
    val token: String
        get() = "$TOKEN_PREFIX$name"

    companion object {
        const val TOKEN_PREFIX = "sensor:"

        fun fromToken(raw: String?): SensorErrorReason {
            val value = raw?.removePrefix(TOKEN_PREFIX) ?: return UNKNOWN
            return entries.firstOrNull { it.name == value } ?: UNKNOWN
        }

        fun fromFailure(failure: SensorFailure): SensorErrorReason =
            when (failure) {
                is SensorFailure.PermissionDenied -> PERMISSION_DENIED
                is SensorFailure.Reason -> failure.reason
                is SensorFailure.Unknown -> fromToken(failure.debugMessage)
                is SensorFailure.ProfileStale -> PROFILE_STALE
                is SensorFailure.ProfileInvalid -> PROFILE_INVALID
            }
    }
}
