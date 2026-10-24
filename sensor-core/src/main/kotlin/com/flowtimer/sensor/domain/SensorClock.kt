package com.flowtimer.sensor.domain

/**
 * Zeitquelle der Sensor-Schicht — Flowtimer-Gegenstueck zu Fusion [Clock] (B-8).
 * Rein JVM: keine Android-Imports. Produktionsimplementierung liegt in :app.
 */
interface SensorClock {
    fun elapsedRealtimeMs(): Long
    fun epochMillis(): Long
}