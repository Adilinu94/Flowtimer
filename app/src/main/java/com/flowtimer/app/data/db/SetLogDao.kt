package com.flowtimer.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import com.flowtimer.app.entity.SetLogEntity
import kotlinx.coroutines.flow.Flow

/**
 * Heaviest set per exercise before a point in time. Not an entity — it is a
 * projection of `set_logs`, so it must not be registered with the database.
 */
data class ExerciseBest(
    val exerciseId: String,
    val weightKg: Double,
    val reps: Int,
    val dateMs: Long,
)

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

    /** Reactive per-exercise logs — the detail screen used to read them once. */
    @Query("SELECT * FROM set_logs WHERE exerciseId = :id ORDER BY dateMs ASC")
    fun observeForExercise(id: String): Flow<List<SetLogEntity>>

    @Query("SELECT * FROM set_logs WHERE exerciseId = :id ORDER BY dateMs DESC LIMIT 1")
    suspend fun latest(id: String): SetLogEntity?

    /**
     * Best (heaviest) set per exercise logged before [beforeMs] — the baseline a
     * finished session is compared against on the detail screen.
     *
     * `GROUP BY` plus a bare `reps`/`dateMs` is deliberate SQLite behaviour: in
     * an aggregate query the bare columns are taken from the row that produced
     * `MAX(weightKg)`, so the reps and date belong to the winning set without a
     * second query or a window function. One row comes back per exercise, which
     * keeps the flow small regardless of how much history exists.
     */
    @Query(
        "SELECT exerciseId, MAX(weightKg) AS weightKg, reps, dateMs FROM set_logs " +
            "WHERE dateMs < :beforeMs GROUP BY exerciseId",
    )
    fun observeBestsBefore(beforeMs: Long): Flow<List<ExerciseBest>>

    @Query("DELETE FROM set_logs")
    suspend fun clear()

    @Query("DELETE FROM set_logs WHERE exerciseId = :id")
    suspend fun deleteForExercise(id: String)
}
