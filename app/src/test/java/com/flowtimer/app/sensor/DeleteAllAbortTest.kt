package com.flowtimer.app.sensor

import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.SetTrace
import com.flowtimer.sensor.domain.SignalQuality
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §6.4: "delete all data" aborts counter + trace store + shadow queue
 * BEFORE the wipe event, so no learner can resurrect anything afterwards.
 */
@RunWith(RobolectricTestRunner::class)
class DeleteAllAbortTest {
    private val app: FlowtimerApp
        get() = ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp

    @Test
    fun deleteAllAbortsCounterClearsTracesAndWipes() = runBlocking {
        app.database.exerciseDao().insert(ExerciseEntity("del1", "Press", "CHEST"))
        val setKey = CounterSetKey("session", "set", "del1")
        val resultKey = RepResultKey(setKey, "chip", 1, 1L)
        app.traceStore.put(
            resultKey,
            SetTrace(
                exerciseId = "del1", deviceId = "chip", engineVersion = RepEngineVersion.V2_RELIABLE,
                profileRevision = 1, samples = emptyList(), repEvents = emptyList(), predictedReps = 8,
                signalQuality = SignalQuality.GOOD, startedAtMs = 0L, durationMs = 1000L,
            ),
        )
        assertEquals(1, app.traceStore.size)

        app.deleteAllTrainingData()

        // Synchronous part: counter aborted, store empty (before async wipe).
        assertEquals(RepCounterPhase.IDLE, app.repCounterController.phase.value)
        assertEquals(0, app.traceStore.size)
        assertNullReport()

        // Async wipe through the recorder clears the library.
        withTimeout(10_000) {
            while (app.database.exerciseDao().observeAll().first().isNotEmpty()) {
                Thread.sleep(25)
            }
        }
        assertTrue(app.database.exerciseDao().observeAll().first().isEmpty())
    }

    private fun assertNullReport() {
        // No shadow report may appear from a wiped session.
        assertEquals(null, app.profileLearner.lastReport.value)
    }
}
