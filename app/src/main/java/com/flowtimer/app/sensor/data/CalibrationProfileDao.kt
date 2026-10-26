package com.flowtimer.app.sensor.data

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Update

@Dao
interface CalibrationProfileDao {
    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId AND status = 'ACTIVE' LIMIT 1")
    fun observeActive(exerciseId: String, deviceId: String): kotlinx.coroutines.flow.Flow<CalibrationProfileEntity?>

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId AND status = 'ACTIVE' LIMIT 1")
    suspend fun activeFor(exerciseId: String, deviceId: String): CalibrationProfileEntity?

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId ORDER BY revision DESC")
    suspend fun historyFor(exerciseId: String, deviceId: String): List<CalibrationProfileEntity>

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId AND status = 'CANDIDATE' LIMIT 1")
    suspend fun candidateFor(exerciseId: String, deviceId: String): CalibrationProfileEntity?

    @Query("SELECT * FROM calibration_profiles WHERE exerciseId = :exerciseId AND deviceId = :deviceId AND revision = :revision LIMIT 1")
    suspend fun byRevision(exerciseId: String, deviceId: String, revision: Int): CalibrationProfileEntity?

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
}
