package com.flowtimer.app.sensor.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CalibrationProfileDao {
    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId AND status = 'ACTIVE' LIMIT 1")
    suspend fun activeFor(exerciseId: String, deviceId: String): CalibrationProfileEntity?

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId ORDER BY revision DESC")
    suspend fun historyFor(exerciseId: String, deviceId: String): List<CalibrationProfileEntity>

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId ORDER BY revision DESC")
    fun observeHistory(exerciseId: String, deviceId: String): Flow<List<CalibrationProfileEntity>>

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId AND status = 'CANDIDATE' LIMIT 1")
    suspend fun candidateFor(exerciseId: String, deviceId: String): CalibrationProfileEntity?

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId AND revision = :revision LIMIT 1")
    suspend fun byRevision(exerciseId: String, deviceId: String, revision: Int): CalibrationProfileEntity?

    /**
     * Höchste vergebene Revision über *alle* Status hinweg, RETIRED
     * eingeschlossen. Revisionsvergabe ist append-only: nach einem Rollback
     * darf die Nummer der zurückgerollten Revision nicht wiederverwendet
     * werden, sonst stimmt die parentRevision-Kette nicht mehr.
     */
    @Query("SELECT MAX(revision) FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId")
    suspend fun maxRevision(exerciseId: String, deviceId: String): Int?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entity: CalibrationProfileEntity): Long

    @Update
    suspend fun update(entity: CalibrationProfileEntity)

    @Query("DELETE FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId")
    suspend fun deleteAll(exerciseId: String, deviceId: String)

    @Query("DELETE FROM calibration_profiles WHERE exerciseId = :exerciseId")
    suspend fun deleteForExercise(exerciseId: String)

    @Query("DELETE FROM calibration_profiles WHERE deviceId = :deviceId")
    suspend fun deleteForDevice(deviceId: String)

    @Query("SELECT COUNT(*) FROM calibration_profiles")
    suspend fun count(): Int

    /** Whole history for management screens (grouped by the repository). */
    @Query("SELECT * FROM calibration_profiles ORDER BY exerciseId, deviceId, revision DESC")
    fun observeAll(): Flow<List<CalibrationProfileEntity>>

    /** Most recently updated device — direct-connect fallback for known chips. */
    @Query("SELECT deviceId FROM calibration_profiles ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun lastDeviceId(): String?
}
