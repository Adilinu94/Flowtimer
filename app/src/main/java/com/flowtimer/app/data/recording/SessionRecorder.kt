package com.flowtimer.app.data.recording

import android.util.Log
import com.flowtimer.app.data.db.DebugDump
import com.flowtimer.app.data.db.SessionDao
import com.flowtimer.app.data.db.SessionEntity
import com.flowtimer.app.data.db.SetEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Single-writer write-ahead recorder (05-02). Exactly one instance exists
 * per process, wired in FlowtimerApp — UI, ViewModels and the service
 * never create their own or subscribe to the engine's event flow.
 *
 * Events are processed sequentially through a channel (single consumer),
 * so recorder state (currentSessionId) cannot race. Every write is
 * wrapped: a recording failure is logged and dropped — recording must
 * never break the core timer loop.
 */
class SessionRecorder(
    private val dao: SessionDao,
    private val isDebugBuild: Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val events = Channel<SessionEvent>(Channel.UNLIMITED)

    private var currentSessionId: Long? = null

    // Read-side hook for the post-session summary (06-01): the row id of the
    // most recently finalized session. Read-only for consumers — only the
    // single consumer loop writes it after FINALIZE, so no races.
    private val _lastEndedSessionId = MutableStateFlow<Long?>(null)
    val lastEndedSessionId: StateFlow<Long?> = _lastEndedSessionId.asStateFlow()

    init {
        scope.launch {
            for (event in events) {
                try {
                    handle(event)
                } catch (t: Throwable) {
                    Log.w(TAG, "recording failed for $event", t)
                }
            }
        }
    }

    fun onEvent(event: SessionEvent) {
        events.trySend(event)
    }

    /**
     * Production recovery (05-03): finalize sessions left open (endedAt IS
     * NULL) by a killed process. Called once at app start, BEFORE the event
     * collector subscribes, so a freshly started session can never be
     * mistaken for an orphan. Idempotent: a second run finds no open rows.
     */
    suspend fun recoverOpenSessions() {
        for (session in dao.openSessions()) {
            // Best available end estimate: completion of the last recorded
            // set, or the start timestamp when no set was ever recorded.
            val lastSetEnd = dao.lastCompletedAt(session.id)
            val endedAt = maxOf(lastSetEnd ?: 0L, session.startedAt)
            dao.finalizeSession(session.id, endedAt, STATUS_RECOVERED)
        }
    }

    private suspend fun handle(event: SessionEvent) {
        when (event) {
            is SessionStarted -> {
                // Write-ahead: the session row exists before any set runs.
                currentSessionId = dao.insertSession(
                    SessionEntity(
                        startedAt = event.timestamp,
                        endedAt = null,
                        presetSeconds = event.presetSeconds,
                        status = STATUS_ACTIVE,
                    ),
                )
            }

            is SetCompleted -> {
                val sessionId = currentSessionId ?: return
                // UNIQUE(sessionId, setIndex) makes this idempotent even if
                // an event fires twice (REC-03 last line of defense).
                dao.upsertSet(
                    SetEntity(
                        sessionId = sessionId,
                        setIndex = event.setIndex,
                        startedAt = event.setStartedAt,
                        restTargetSeconds = event.restTargetSeconds,
                        restActualSeconds = event.restActualSeconds,
                        overtimeSeconds = event.overtimeSeconds,
                        trigger = event.trigger.name,
                    ),
                )
            }

            is SessionEnded -> {
                val sessionId = currentSessionId
                currentSessionId = null
                if (sessionId != null) {
                    dao.finalizeSession(sessionId, event.timestamp, STATUS_COMPLETED)
                    _lastEndedSessionId.value = sessionId
                    if (isDebugBuild) {
                        DebugDump.dump(dao)
                    }
                }
            }
        }
    }

    private companion object {
        const val TAG = "SessionRecorder"
        const val STATUS_ACTIVE = "ACTIVE"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_RECOVERED = "RECOVERED"
    }
}
