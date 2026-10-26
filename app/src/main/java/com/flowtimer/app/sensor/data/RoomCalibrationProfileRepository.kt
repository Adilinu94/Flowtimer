package com.flowtimer.app.sensor.data

import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.CalibrationProfileRepository
import com.flowtimer.sensor.domain.ProfileStatus
import com.flowtimer.sensor.domain.PromotionResult
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.RepSignalKind
import com.flowtimer.sensor.domain.SensorFailure
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.calibration.ProfileLearningPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.map

/**
 * Room-basierte Implementierung des [CalibrationProfileRepository] (B-11).
 *
 * Ersetzt Fusion DataStoreCalibrationProfileRepository — selbst getestet,
 * revisionensicher, per Room-Tabelle mit Fremdschlüssel-Integrität.
 */
class RoomCalibrationProfileRepository(
    private val dao: CalibrationProfileDao,
) : CalibrationProfileRepository {
    fun observeActive(exerciseId: String, deviceId: String) =
        dao.observeActive(exerciseId, deviceId).map { it?.toDomain() }

    override suspend fun load(exerciseId: String, deviceId: String): SensorResult<CalibrationProfile?> =
        try {
            val entity = dao.activeFor(exerciseId, deviceId)
            SensorResult.Success(entity?.toDomain())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SensorResult.failure(SensorFailure.Unknown("calibration load: ${e.message}"))
        }

    override suspend fun loadHistory(exerciseId: String, deviceId: String): SensorResult<List<CalibrationProfile>> =
        try {
            SensorResult.Success(dao.historyFor(exerciseId, deviceId).map { it.toDomain() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SensorResult.failure(SensorFailure.Unknown("calibration history: ${e.message}"))
        }

    override suspend fun save(profile: CalibrationProfile): SensorResult<Unit> =
        try {
            when (profile.status) {
                ProfileStatus.ACTIVE -> {
                    val old = dao.activeFor(profile.exerciseId, profile.deviceId)
                    if (old != null && old.revision != profile.revision) {
                        dao.update(old.copy(status = ProfileStatus.RETIRED.name))
                    }
                    val existing = dao.byRevision(profile.exerciseId, profile.deviceId, profile.revision)
                    if (existing != null) {
                        dao.update(profile.toEntity(existing.rowId))
                    } else {
                        dao.insert(profile.toEntity())
                    }
                }
                ProfileStatus.CANDIDATE -> {
                    val existing = dao.byRevision(profile.exerciseId, profile.deviceId, profile.revision)
                    if (existing != null) {
                        dao.update(profile.toEntity(existing.rowId))
                    } else {
                        dao.insert(profile.toEntity())
                    }
                }
                ProfileStatus.RETIRED -> {
                    val existing = dao.byRevision(profile.exerciseId, profile.deviceId, profile.revision)
                    if (existing != null) {
                        dao.update(profile.toEntity(existing.rowId))
                    } else {
                        dao.insert(profile.toEntity())
                    }
                }
            }
            SensorResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SensorResult.failure(SensorFailure.Unknown("calibration save: ${e.message}"))
        }

    override suspend fun noteValidatedSet(exerciseId: String, deviceId: String): SensorResult<PromotionResult> =
        try {
            val candidate = dao.candidateFor(exerciseId, deviceId)
                ?: return SensorResult.Success(PromotionResult.NO_CANDIDATE)
            val incremented = candidate.copy(validatedSetCount = candidate.validatedSetCount + 1)
            if (incremented.validatedSetCount >= ProfileLearningPolicy.PROMOTION_SETS) {
                val oldActive = dao.activeFor(exerciseId, deviceId)
                if (oldActive != null) {
                    dao.update(oldActive.copy(status = ProfileStatus.RETIRED.name))
                }
                dao.update(incremented.copy(status = ProfileStatus.ACTIVE.name, validatedSetCount = 0))
                SensorResult.Success(PromotionResult.PROMOTED)
            } else {
                dao.update(incremented)
                SensorResult.Success(PromotionResult.PENDING)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SensorResult.failure(SensorFailure.Unknown("calibration promotion: ${e.message}"))
        }

    override suspend fun rollback(exerciseId: String, deviceId: String): SensorResult<Boolean> =
        try {
            val active = dao.activeFor(exerciseId, deviceId)
                ?: return SensorResult.Success(false)
            val parentRev = active.parentRevision
                ?: return SensorResult.Success(false)
            val parent = dao.byRevision(exerciseId, deviceId, parentRev)
                ?: return SensorResult.Success(false)
            dao.update(active.copy(status = ProfileStatus.RETIRED.name))
            dao.update(parent.copy(status = ProfileStatus.ACTIVE.name))
            SensorResult.Success(true)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SensorResult.failure(SensorFailure.Unknown("calibration rollback: ${e.message}"))
        }

    override suspend fun delete(exerciseId: String, deviceId: String): SensorResult<Unit> =
        try {
            dao.deleteAll(exerciseId, deviceId)
            SensorResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SensorResult.failure(SensorFailure.Unknown("calibration delete: ${e.message}"))
        }
}

private fun CalibrationProfileEntity.toDomain(): CalibrationProfile =
    CalibrationProfile(
        exerciseId = exerciseId,
        deviceId = deviceId,
        rotationAxis = rotationAxis.split(",").mapNotNull { it.toDoubleOrNull() },
        gyroBias = gyroBias.split(",").mapNotNull { it.toDoubleOrNull() },
        repTemplate = repTemplate.split(",").mapNotNull { it.toDoubleOrNull() },
        expectedProminence = expectedProminence,
        qualityScore = qualityScore,
        schemaVersion = schemaVersion,
        engineVersion = RepEngineVersion.entries.firstOrNull { it.name == engineVersion }
            ?: RepEngineVersion.V2_RELIABLE,
        signalKind = RepSignalKind.entries.firstOrNull { it.name == signalKind }
            ?: RepSignalKind.SIGNED_GYRO_PROJECTION,
        detectionThreshold = detectionThreshold,
        noiseFloor = noiseFloor,
        expectedDurationMs = expectedDurationMs,
        revision = revision,
        parentRevision = parentRevision,
        status = ProfileStatus.entries.firstOrNull { it.name == status } ?: ProfileStatus.ACTIVE,
        validatedSetCount = validatedSetCount,
        accelThreshold = accelThreshold,
        templateThreshold = templateThreshold,
        minQualityScore = minQualityScore,
        dtwBand = dtwBand,
    )

private fun CalibrationProfile.toEntity(rowId: Long = 0): CalibrationProfileEntity =
    CalibrationProfileEntity(
        rowId = rowId,
        exerciseId = exerciseId,
        deviceId = deviceId,
        revision = revision,
        parentRevision = parentRevision,
        status = status.name,
        validatedSetCount = validatedSetCount,
        schemaVersion = schemaVersion,
        engineVersion = engineVersion.name,
        signalKind = signalKind.name,
        rotationAxis = rotationAxis.joinToString(","),
        gyroBias = gyroBias.joinToString(","),
        repTemplate = repTemplate.joinToString(","),
        expectedProminence = expectedProminence,
        qualityScore = qualityScore,
        detectionThreshold = detectionThreshold,
        noiseFloor = noiseFloor,
        expectedDurationMs = expectedDurationMs,
        accelThreshold = accelThreshold,
        templateThreshold = templateThreshold,
        minQualityScore = minQualityScore,
        dtwBand = dtwBand,
        updatedAtMs = System.currentTimeMillis(),
    )
