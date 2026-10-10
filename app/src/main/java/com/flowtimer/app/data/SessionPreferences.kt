package com.flowtimer.app.data

import kotlinx.coroutines.flow.Flow

/**
 * The slice of [TimerPreferences] a running training session actually reads.
 *
 * Same reasoning as `RestControl`: the orchestrator used to take the concrete
 * store, and a concrete store means a `Context`, a DataStore file and a real
 * `Dispatchers.IO` read before the session cycle (work / rest / skip / pause /
 * finish) can be exercised at all — so it never was. Depending on the three
 * members that matter turns that cycle into a plain JVM test.
 *
 * Deliberately *not* the whole store: if this interface grows to mirror
 * [TimerPreferences] it stops narrowing anything.
 */
interface SessionPreferences {

    /** Auto-Modus: pick-up logs the set. Collected live, never read once. */
    val autoMode: Flow<Boolean>

    /** Remembered rest duration per exercise id, in seconds. */
    val restPerExercise: Flow<Map<String, Int>>

    /** Persists the rest that was actually used for an exercise. */
    suspend fun saveRestForExercise(exerciseId: String, seconds: Int)
}
