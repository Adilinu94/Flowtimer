package com.flowtimer.app.data.db

import android.util.Log

/**
 * Debug-only DB dump (05-01, Research Pattern 6): lists exercises, set
 * logs, sessions and their sets as logcat tables so phase verifications
 * need no sqlite3 on the host. Callers must gate this behind
 * FLAG_DEBUGGABLE — release builds never touch it.
 */
object DebugDump {
    private const val TAG = "SessionDb"

    suspend fun dump(db: FlowtimerDatabase) {
        val exercises = db.exerciseDao().count()
        Log.d(TAG, "exercises: $exercises")
        val sessions = db.sessionDao().sessionsWithSets()
        Log.d(TAG, "sessions: ${sessions.size}")
        sessions.forEach { entry ->
            val s = entry.session
            Log.d(
                TAG,
                "session id=${s.id.take(8)} status=${s.status} start=${s.dateMs} " +
                    "ended=${s.endedAt ?: "-"} name=${s.name} dur=${s.durationSec}s " +
                    "sets=${s.totalSets} vol=${s.volumeKg}kg prs=${s.prs}",
            )
            entry.sets.forEach { set ->
                Log.d(
                    TAG,
                    "  set #${set.setIndex} ex=${set.exerciseId.take(8)} ${set.weightKg}kg×${set.reps} " +
                        "rest=${set.restTargetSeconds}s/${set.restActualSeconds}s " +
                        "ot=${set.overtimeSeconds}s trigger=${set.trigger} pr=${set.isPr}",
                )
            }
        }
    }
}
