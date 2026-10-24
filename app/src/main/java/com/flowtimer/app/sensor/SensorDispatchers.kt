package com.flowtimer.app.sensor

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * Dispatcher-Vertrag der Sensor-Schicht — Gegenstück zu Fusion [DispatcherProvider] (B-8).
 * Flowtimer hat keine zentrale Dispatcher-Abstraktion; hier reicht ein schlanker Vertrag.
 */
interface SensorDispatchers {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

object AppSensorDispatchers : SensorDispatchers {
    override val io: CoroutineDispatcher get() = Dispatchers.IO
    override val default: CoroutineDispatcher get() = Dispatchers.Default
    override val main: CoroutineDispatcher get() = Dispatchers.Main
}
