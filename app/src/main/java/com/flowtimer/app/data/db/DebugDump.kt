package com.flowtimer.app.data.db

import android.util.Log

/**
 * Debug-only DB dump (05-01, Research Pattern 6): lists sessions and
 * their sets as logcat tables so phase verifications need no sqlite3 on
 * the host. Callers must gate this behind FLAG_DEBUGGABLE — release
 * builds never touch it.
 */
object DebugDump {
    private const val TAG = "SessionDb"

    suspend fun dump(dao: SessionDao) {
        val sessions = dao.allSessions()
        Log.d(TAG, "sessions: ${sessions.size}")
        sessions.forEach { session ->
            Log.d(
                TAG,
                "session id=${session.id} status=${session.status} started=${session.startedAt} " +
                    "ended=${session.endedAt ?: "-"} preset=${session.presetSeconds}s",
            )
            dao.setsFor(session.id).forEach { set ->
                Log.d(
                    TAG,
                    "  set #${set.setIndex} start=${set.startedAt} target=${set.restTargetSeconds}s " +
                        "actual=${set.restActualSeconds}s overtime=${set.overtimeSeconds}s trigger=${set.trigger}",
                )
            }
        }
    }
}
