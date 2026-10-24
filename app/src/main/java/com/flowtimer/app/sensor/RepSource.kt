package com.flowtimer.app.sensor

/**
 * Herkunft der Reps-Zahl eines geloggten Satzes (T-5.2 / V-4).
 *
 * MANUAL ist der Normalfall (Handy-Ablegen zählt nur den Timer, nicht Reps).
 * SENSOR-Varianten entstehen nur, wenn ein kalibrierter Chip streamte.
 */
enum class RepSource {
    MANUAL,
    SENSOR,
    SENSOR_CORRECTED,
    SENSOR_UNUSABLE,
}
