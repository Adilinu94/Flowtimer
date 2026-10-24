package com.flowtimer.app.sensor.ble

import com.flowtimer.sensor.domain.DeviceEvent
import com.flowtimer.sensor.domain.SensorConnectionState
import com.flowtimer.sensor.domain.SensorHealth
import com.flowtimer.sensor.domain.SensorProvider
import com.flowtimer.sensor.domain.SensorSample
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.SensorTransport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow



/**
 * No-chip provider (Fusion Phase 4 step 4): bound while no FlowRep chip is
 * connected, so the Train tab falls back to manual +/- without null checks.
 * Emits no samples and no device events.
 */
class FakeSensorProvider
        constructor() : SensorProvider {
        private val _connectionState = MutableStateFlow(SensorConnectionState.DISCONNECTED)
        override val connectionState: StateFlow<SensorConnectionState> = _connectionState.asStateFlow()

        override val samples: Flow<SensorSample> = emptyFlow()
        override val deviceEvents: Flow<DeviceEvent> = emptyFlow()

        override val connectedDeviceId: StateFlow<String?> = MutableStateFlow(null)

        // P2-17/RC-7: der Fake hat keinen Funkweg - das Diagnose-Panel soll
        // ihn als solchen zeigen, nicht als unbekannt.
        private val _health = MutableStateFlow(SensorHealth(transport = SensorTransport.FAKE))
        override val health: StateFlow<SensorHealth> = _health.asStateFlow()

        override suspend fun connect(deviceId: String?): SensorResult<Unit> = SensorResult
                .success(Unit)

        override suspend fun disconnect() = Unit

        override suspend fun startStreaming() = Unit

        override suspend fun stopStreaming() = Unit
    }
