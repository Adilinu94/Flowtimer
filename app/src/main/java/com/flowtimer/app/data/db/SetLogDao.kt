package com.flowtimer.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import com.flowtimer.app.entity.SetLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SetLogDao {
    @Insert
    suspend fun insert(log: SetLogEntity)

    @Insert
    suspend fun insertAll(logs: List<SetLogEntity>)

    @Query("SELECT * FROM set_logs ORDER BY dateMs ASC")
    fun observeAll(): Flow<List<SetLogEntity>>

    @Query("SELECT * FROM set_logs WHERE exerciseId = :id ORDER BY dateMs ASC")
    suspend fun forExercise(id: String): List<SetLogEntity>

    @Query("SELECT * FROM set_logs WHERE exerciseId = :id ORDER BY dateMs DESC LIMIT 1")
    suspend fun latest(id: String): SetLogEntity?

    @Query("DELETE FROM set_logs")
    suspend fun clear()

    @Query("DELETE FROM set_logs WHERE exerciseId = :id")
    suspend fun deleteForExercise(id: String)
}
