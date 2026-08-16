package com.flowtimer.app.data.db

import android.content.Context
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Embedded
import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Relation
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.Transaction
import androidx.room3.Upsert

/**
 * Session recording schema (Phase 5, REC-01..03). One row per started
 * workout session, one row per completed set — write-ahead style:
 * INSERT at session start, UPSERT per completed set, FINALIZE
 * (endedAt/status) before the engine resets its state. See
 * 05-RESEARCH.md for the event contract.
 *
 * Note the Room 3 namespace: imports are androidx.room3.* (04-05).
 */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long, // epoch ms
    val endedAt: Long?, // null = open session (status ACTIVE)
    val presetSeconds: Int, // selected preset at session start
    val status: String, // ACTIVE | COMPLETED | RECOVERED
)

@Entity(
    tableName = "sets",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("sessionId"),
        // REC-03: DB-level duplicate protection — one row per (session, set).
        Index(value = ["sessionId", "setIndex"], unique = true),
    ],
)
data class SetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val setIndex: Int, // 1-based, follows state.currentSet
    val startedAt: Long, // epoch ms — set start (put-down)
    val restTargetSeconds: Int,
    val restActualSeconds: Int,
    val overtimeSeconds: Int,
    val trigger: String, // SENSOR | MANUAL
)

@Dao
interface SessionDao {
    @Insert
    suspend fun insertSession(entity: SessionEntity): Long

    @Query("UPDATE sessions SET endedAt = :endedAt, status = :status WHERE id = :id")
    suspend fun finalizeSession(id: Long, endedAt: Long, status: String)

    @Upsert
    suspend fun upsertSet(entity: SetEntity)

    @Query("SELECT * FROM sessions WHERE endedAt IS NULL")
    suspend fun openSessions(): List<SessionEntity>

    /** Approximate completion time of the last completed set (start + actual rest). */
    @Query("SELECT MAX(startedAt + restActualSeconds * 1000) FROM sets WHERE sessionId = :sessionId")
    suspend fun lastCompletedAt(sessionId: Long): Long?

    // Debug-dump support; Phase 6/7 extend here for the real read paths.
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    suspend fun allSessions(): List<SessionEntity>

    @Query("SELECT * FROM sets WHERE sessionId = :sessionId ORDER BY setIndex")
    suspend fun setsFor(sessionId: Long): List<SetEntity>

    /** Summary read path (06-01): a session with all its completed sets. */
    @Transaction
    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun sessionWithSets(id: Long): SessionWithSets?

    /** History read path (07-01): all sessions, newest first. */
    @Transaction
    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    suspend fun sessionsWithSets(): List<SessionWithSets>

    /** HIST-03: deleting a session cascades to its sets (FK). */
    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: Long)
}

data class SessionWithSets(
    @Embedded val session: SessionEntity,
    @Relation(parentColumns = ["id"], entityColumns = ["sessionId"])
    val sets: List<SetEntity>,
)

@Database(entities = [SessionEntity::class, SetEntity::class], version = 1, exportSchema = true)
abstract class FlowtimerDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        fun build(context: Context): FlowtimerDatabase =
            Room.databaseBuilder(context, FlowtimerDatabase::class.java, "flowtimer.db").build()
    }
}
