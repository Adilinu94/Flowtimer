package com.flowtimer.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import com.flowtimer.app.entity.TargetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TargetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(t: TargetEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(t: List<TargetEntity>)

    @Query("SELECT * FROM targets")
    fun observeAll(): Flow<List<TargetEntity>>

    @Query("SELECT * FROM targets WHERE exerciseId = :exerciseId")
    suspend fun forExercise(exerciseId: String): TargetEntity?

    @Query("DELETE FROM targets WHERE id = :id")
    suspend fun delete(id: String)

    @Query("DELETE FROM targets")
    suspend fun clear()
}