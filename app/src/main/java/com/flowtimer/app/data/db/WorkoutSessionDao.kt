package com.flowtimer.app.data.db

import androidx.room3.Dao
import androidx.room3.Embedded
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Transaction
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.Flow

/**
 * Workout session DAO (v2). Write-ahead contract carried over from v1:
 * INSERT open session at start, one row per set, FINALIZE (endedAt +
 * aggregates + status) at the end; recovery at boot finalizes open rows
 * as RECOVERED.
 */
@Dao
interface WorkoutSessionDao {
    @Insert
    suspend fun insertSession(session: WorkoutSessionEntity)

    @Insert
    suspend fun insertSet(set: SessionSetEntity)

    @Query(
        "UPDATE sessions SET endedAt = :endedAt, status = :status, durationSec = :durationSec, " +
            "totalSets = :totalSets, volumeKg = :volumeKg, prs = :prs WHERE id = :id",
    )
    suspend fun finalizeSession(
        id: String,
        endedAt: Long,
        status: String,
        durationSec: Int,
        totalSets: Int,
        volumeKg: Double,
        prs: Int,
    )

    @Query("SELECT * FROM sessions WHERE endedAt IS NULL")
    suspend fun openSessions(): List<WorkoutSessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun sessionById(id: String): WorkoutSessionEntity?

    /**
     * Writes the user's note for a finished session. Deliberately its own
     * statement instead of a full-row update: [finalizeSession] owns the
     * aggregates, and a note edit must never be able to overwrite them with a
     * stale in-memory copy.
     */
    @Query("UPDATE sessions SET note = :note WHERE id = :id")
    suspend fun updateNote(id: String, note: String)

    /** Approximate completion of the last recorded set (its log timestamp). */
    @Query("SELECT MAX(dateMs) FROM session_sets WHERE sessionId = :sessionId")
    suspend fun lastSetAt(sessionId: String): Long?

    @Query("SELECT * FROM session_sets WHERE sessionId = :sessionId ORDER BY rowId")
    suspend fun setsFor(sessionId: String): List<SessionSetEntity>

    @Query("SELECT * FROM session_sets WHERE exerciseId = :exerciseId ORDER BY rowId DESC LIMIT 1")
    suspend fun latestSetFor(exerciseId: String): SessionSetEntity?

    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun sessionWithSets(id: String): SessionWithSets?

    /**
     * Reactive variant for the detail screen. The screen used to load the
     * session imperatively in a `LaunchedEffect`, so it rendered a blank frame
     * until the query returned and never noticed a later change to its own row.
     */
    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id")
    fun observeSessionWithSets(id: String): Flow<SessionWithSets?>

    @Transaction
    @Query("SELECT * FROM sessions WHERE endedAt IS NOT NULL ORDER BY dateMs DESC")
    suspend fun sessionsWithSets(): List<SessionWithSets>

    @Transaction
    @Query("SELECT * FROM sessions WHERE endedAt IS NOT NULL ORDER BY dateMs DESC")
    fun observeSessionsWithSets(): Flow<List<SessionWithSets>>

    /**
     * Finalized sessions only. Home used to observe every row including the
     * currently open (ACTIVE) one — so Home counted a running session in its
     * week/streak numbers while the Fortschritt tab did not.
     */
    @Query("SELECT * FROM sessions WHERE endedAt IS NOT NULL ORDER BY dateMs DESC")
    fun observeCompleted(): Flow<List<WorkoutSessionEntity>>

    /** HIST-03: deleting a session cascades to its sets (FK). */
    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM session_sets")
    suspend fun clearSets()
}

data class SessionWithSets(
    @Embedded val session: WorkoutSessionEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["sessionId"])
    val sets: List<SessionSetEntity>,
)
