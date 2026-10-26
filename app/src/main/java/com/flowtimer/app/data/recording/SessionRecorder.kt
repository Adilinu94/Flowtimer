package com.flowtimer.app.data.recording

import android.util.Log
import androidx.room3.withWriteTransaction
import com.flowtimer.app.data.db.DebugDump
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.domain.sessionVolumeKg
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import com.flowtimer.app.sensor.ConfirmedSetLearningSink
import com.flowtimer.app.sensor.NoConfirmedSetLearning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Single-writer write-ahead recorder for the v2 session model (05-02
 * pattern). Exactly one instance exists per process, wired in
 * FlowtimerApp — UI, ViewModels and the service never create their own
 * or subscribe to the engine's event flow.
 *
 * Write-ahead contract: the open session row exists before the first set
 * runs; every completed set appends a session_sets row (plus a set_logs
 * row when an exercise is bound — the canonical PR source); SessionEnded
 * finalizes duration/set/volume/PR aggregates. A killed process leaves
 * the row open — recoverOpenSessions() finalizes it as RECOVERED with a
 * best-effort end estimate.
 */
class SessionRecorder(
    private val db: FlowtimerDatabase,
    private val isDebugBuild: Boolean,
    private val learningSink: ConfirmedSetLearningSink = NoConfirmedSetLearning,
    parentScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val dao = db.sessionDao()
    private val logDao = db.setLogDao()

    private val scope = CoroutineScope(parentScope.coroutineContext + SupervisorJob(parentScope.coroutineContext[Job]))
    private val events = Channel<SessionEvent>(Channel.UNLIMITED)

    private var currentSessionId: String? = null
    private var currentSessionToken: String? = null
    private val committedTokens = LinkedHashSet<String>()

    // Monotonic start of the open session: only the durationSec delta uses it,
    // the persisted timestamps stay wall clock (P-5-5).
    private var sessionStartedElapsedMs: Long? = null

    // Read-side hook for the post-session summary: the id of the most
    // recently finalized session. Only the single consumer loop writes it.
    private val _lastEndedSessionId = MutableStateFlow<String?>(null)
    val lastEndedSessionId: StateFlow<String?> = _lastEndedSessionId.asStateFlow()

    init {
        scope.launch {
            for (event in events) {
                try {
                    handle(event)
                } catch (e: CancellationException) {
                    throw e
                } catch (t: Throwable) {
                    Log.w(TAG, "recording failed for ${event::class.simpleName}", t)
                }
            }
        }
    }

    fun onEvent(event: SessionEvent) {
        events.trySend(event)
    }

    fun close() { events.close(); scope.cancel() }

    /**
     * Production recovery: finalize sessions left open (endedAt IS NULL)
     * by a killed process. Called once at app start, BEFORE the event
     * collector subscribes. Idempotent.
     */
    suspend fun recoverOpenSessions() {
        for (session in dao.openSessions()) {
            val endedAt = dao.lastSetAt(session.id) ?: session.dateMs
            finalize(session.id, endedAt, STATUS_RECOVERED)
        }
    }

    private suspend fun handle(event: SessionEvent) {
        when (event) {
            is SessionStarted -> {
                val id = UUID.randomUUID().toString()
                dao.insertSession(
                    WorkoutSessionEntity(
                        id = id,
                        dateMs = event.timestamp,
                        endedAt = null,
                        status = STATUS_ACTIVE,
                        name = event.name,
                        durationSec = 0,
                        totalSets = 0,
                        volumeKg = 0.0,
                        prs = 0,
                    ),
                )
                currentSessionId = id
                currentSessionToken = event.sessionToken
                committedTokens.clear()
                sessionStartedElapsedMs = event.monotonicMs
            }

            is SetCompleted -> {
                val sessionId = currentSessionId ?: return
                if (event.sessionToken != null && event.sessionToken != currentSessionToken) return
                if (event.setToken != null && event.setToken in committedTokens) return
                // Single writer + serialized Room write transaction: duplicate delivery
                // cannot half-write or append a second set/log. setIndex is session-global.
                val committed = db.withWriteTransaction {
                    if (dao.setsFor(sessionId).any { it.setIndex == event.setIndex }) {
                        false
                    } else {
                        dao.insertSet(
                            SessionSetEntity(
                                sessionId = sessionId,
                                exerciseId = event.exerciseId,
                                name = event.exerciseName,
                                setIndex = event.setIndex,
                                weightKg = event.weightKg,
                                reps = event.reps,
                                restTargetSeconds = event.restTargetSeconds,
                                restActualSeconds = event.restActualSeconds,
                                overtimeSeconds = event.overtimeSeconds,
                                trigger = event.trigger.name,
                                isPr = event.isPr,
                                dateMs = event.timestamp,
                                repSource = event.repSource,
                                sensorReps = event.sensorReps,
                            ),
                        )
                        if (event.exerciseId.isNotBlank()) {
                            logDao.insert(
                                SetLogEntity(
                                    exerciseId = event.exerciseId,
                                    weightKg = event.weightKg,
                                    reps = event.reps,
                                    dateMs = event.timestamp,
                                    isPr = event.isPr,
                                ),
                            )
                        }
                        true
                    }
                }
                if (committed) {
                    event.setToken?.let { token ->
                        committedTokens += token
                        if (committedTokens.size > 256) committedTokens.remove(committedTokens.first())
                    }
                }
                if (committed) event.learning?.let { learning ->
                    // Cross-check payload identity before passing any trace onward.
                    if (learning.set.setToken != event.setToken || learning.set.exerciseId != event.exerciseId ||
                        learning.confirmedReps != event.reps || learning.source.name != event.repSource ||
                        (event.sessionToken != null && learning.set.sessionToken != event.sessionToken)) return@let
                    if (!learning.eligibleForLearning) return@let
                    try {
                        learningSink.onCommitted(learning)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // The record is already committed. Never retry/undo it for learning.
                        Log.w(TAG, "post-commit learning failed", e)
                    }
                }
            }

            is SessionEnded -> {
                val sessionId = currentSessionId
                val startedElapsed = sessionStartedElapsedMs
                currentSessionId = null
                currentSessionToken = null
                committedTokens.clear()
                sessionStartedElapsedMs = null
                if (sessionId != null) {
                    // Prefer the monotonic delta; fall back to wall clock when
                    // the session never carried one (recovered lean session).
                    val durationSec = if (event.monotonicMs != null && startedElapsed != null) {
                        ((event.monotonicMs - startedElapsed) / 1000L).toInt().coerceAtLeast(0)
                    } else {
                        null
                    }
                    finalize(sessionId, event.timestamp, STATUS_COMPLETED, durationSec)
                    _lastEndedSessionId.value = sessionId
                    if (isDebugBuild) {
                        DebugDump.dump(db)
                    }
                }
            }

            is TrainingDataWiped -> {
                // Ordered behind every queued recording event, so nothing can
                // re-create a row after the wipe. currentSessionId must be
                // dropped too, otherwise the next SetCompleted inserts against
                // an exercise/session that no longer exists and the FK failure
                // is silently swallowed in the loop's catch.
                currentSessionId = null
                currentSessionToken = null
                committedTokens.clear()
                sessionStartedElapsedMs = null
                _lastEndedSessionId.value = null
                db.clearAllTables()
            }
        }
    }

    /**
     * Aggregates (sets, weighted volume, PRs, duration) come from the recorded
     * sets. Runs in one write transaction so a process kill between the reads
     * and the UPDATE cannot leave a half-finalized row behind.
     */
    private suspend fun finalize(
        id: String,
        endedAt: Long,
        status: String,
        /** Monotonic duration when the caller has one; null = wall-clock estimate. */
        monotonicDurationSec: Int? = null,
    ) {
        db.withWriteTransaction {
            // sessionById instead of scanning openSessions(): the old code
            // re-queried every open session for each finalize call.
            val startMs = dao.sessionById(id)?.dateMs ?: endedAt
            val sets = dao.setsFor(id)
            dao.finalizeSession(
                id = id,
                endedAt = endedAt,
                status = status,
                durationSec = monotonicDurationSec
                    ?: ((endedAt - startMs) / 1000L).toInt().coerceAtLeast(0),
                // One shared, gram-exact volume implementation (domain/Volume.kt).
                volumeKg = sessionVolumeKg(sets),
                totalSets = sets.size,
                prs = sets.count { s -> s.isPr },
            )
        }
    }

    companion object {
        const val TAG = "SessionRecorder"
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_COMPLETED = "COMPLETED"

        /**
         * A session that was interrupted — the process died, the phone ran
         * out of battery. Public because the history has to tell the user
         * that this row was not a finished workout.
         */
        const val STATUS_RECOVERED = "RECOVERED"
    }
}
