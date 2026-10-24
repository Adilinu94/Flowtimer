package com.flowtimer.sensor

import com.flowtimer.sensor.domain.SensorFailure
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.CalibrationProfileRepository
import com.flowtimer.sensor.domain.DeviceEvent
import com.flowtimer.sensor.domain.PromotionResult
import com.flowtimer.sensor.domain.SensorConnectionState
import com.flowtimer.sensor.domain.SensorHealth
import com.flowtimer.sensor.domain.SensorProvider
import com.flowtimer.sensor.domain.SensorSample
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Steuerbarer [SensorProvider]-Fake (Testinfra-Umbau Schritt 2).
 *
 * Liefert einen injizierbaren Sample-Stream; der Verbindungsstatus bleibt
 * konfigurierbar. Rein JVM — kein Android, kein BLE.
 */
class FakeSensorProvider : SensorProvider {
    private val _samples = MutableSharedFlow<SensorSample>(extraBufferCapacity = 64)
    private val _connectionState = MutableStateFlow(SensorConnectionState.DISCONNECTED)
    private val _connectedDeviceId = MutableStateFlow<String?>(null)
    private val _health = MutableStateFlow(SensorHealth())

    override val connectionState = _connectionState
    override val samples: Flow<SensorSample> = _samples
    override val deviceEvents: Flow<DeviceEvent> = emptyFlow()
    override val connectedDeviceId = _connectedDeviceId
    override val health: Flow<SensorHealth> = _health

    fun emitSample(gyro: Double) {
        _samples.tryEmit(
            SensorSample(timestampMs = 0L, ax = 0.0, ay = 0.0, az = 9.8, gx = gyro, gy = 0.0, gz = 0.0),
        )
    }

    fun emit(sample: SensorSample) {
        _samples.tryEmit(sample)
    }

    fun setConnectionState(state: SensorConnectionState) {
        _connectionState.value = state
        // Konsistent mit der echten Provider-Strecke: der Health-Flow folgt
        // dem Verbindungszustand (sonst meldet UNRELIABLE-Health fae lschlich
        // einen Abbruch, obwohl der Test STREAMING gesetzt hat).
        _health.value = _health.value.copy(connectionState = state)
    }

    fun setConnectedDeviceId(id: String?) {
        _connectedDeviceId.value = id
    }

    fun setHealth(health: SensorHealth) {
        _health.value = health
    }

    override suspend fun connect(deviceId: String?): SensorResult<Unit> = SensorResult.Success(Unit)

    override suspend fun disconnect() = Unit

    override suspend fun startStreaming() = Unit

    override suspend fun stopStreaming() = Unit
}

/**
 * [CalibrationProfileRepository]-Fake: hält Profile im Speicher,
 * steuerbar über [profiles]. Lädt standardmäßig `null` (kein Profil).
 * Revision-aware: [noteValidatedSet] promoted nach 3 validierten Sets,
 * [rollback] aktiviert die parentRevision.
 */
class FakeCalibrationProfileRepository(
    private val profiles: MutableMap<Pair<String, String>, CalibrationProfile> = mutableMapOf(),
) : CalibrationProfileRepository {
    val saved = mutableListOf<CalibrationProfile>()
    var promotionSets = 3
    var noteValidatedSetCalls = 0
    var rollbackCalls = 0

    /** T-10: steuerbarer Fehler fuer [load]; null = Erfolg. */
    var loadFailure: SensorFailure? = null

    /** T-10: steuerbarer Fehler fuer [save]; null = Erfolg. */
    var saveFailure: SensorFailure? = null

    fun put(profile: CalibrationProfile) {
        profiles[profile.exerciseId to profile.deviceId] = profile
    }

    override suspend fun load(
        exerciseId: String,
        deviceId: String,
    ): SensorResult<CalibrationProfile?> {
        loadFailure?.let { return SensorResult.failure(it) }
        return SensorResult.Success(profiles[exerciseId to deviceId])
    }

    override suspend fun loadHistory(
        exerciseId: String,
        deviceId: String,
    ): SensorResult<List<CalibrationProfile>> =
        SensorResult.Success(
            profiles.values.filter { it.exerciseId == exerciseId && it.deviceId == deviceId },
        )

    override suspend fun save(profile: CalibrationProfile): SensorResult<Unit> {
        saveFailure?.let { return SensorResult.failure(it) }
        profiles[profile.exerciseId to profile.deviceId] = profile
        saved += profile
        return SensorResult.Success(Unit)
    }

    override suspend fun noteValidatedSet(
        exerciseId: String,
        deviceId: String,
    ): SensorResult<PromotionResult> {
        noteValidatedSetCalls++
        val candidate = profiles[exerciseId to deviceId] ?: return SensorResult.Success(PromotionResult.NO_CANDIDATE)
        if (candidate.status != com.flowtimer.sensor.domain.ProfileStatus.CANDIDATE) {
            return SensorResult.Success(PromotionResult.NO_CANDIDATE)
        }
        val incremented = candidate.copy(validatedSetCount = candidate.validatedSetCount + 1)
        return if (incremented.validatedSetCount >= promotionSets) {
            profiles[exerciseId to deviceId] =
                incremented.copy(
                    status = com.flowtimer.sensor.domain.ProfileStatus.ACTIVE,
                    validatedSetCount = 0,
                )
            SensorResult.Success(PromotionResult.PROMOTED)
        } else {
            profiles[exerciseId to deviceId] = incremented
            SensorResult.Success(PromotionResult.PENDING)
        }
    }

    override suspend fun rollback(
        exerciseId: String,
        deviceId: String,
    ): SensorResult<Boolean> {
        rollbackCalls++
        val active = profiles[exerciseId to deviceId] ?: return SensorResult.Success(false)
        val parentRevision = active.parentRevision ?: return SensorResult.Success(false)
        // Einfacher Fake: setzt parentRevision auf ACTIVE; der Parameter des
        // Profiles bleibt als Hinweis erhalten.
        profiles[exerciseId to deviceId] =
            active.copy(revision = parentRevision, status = com.flowtimer.sensor.domain.ProfileStatus.ACTIVE)
        return SensorResult.Success(true)
    }

    override suspend fun delete(
        exerciseId: String,
        deviceId: String,
    ): SensorResult<Unit> {
        profiles.remove(exerciseId to deviceId)
        return SensorResult.Success(Unit)
    }
}
