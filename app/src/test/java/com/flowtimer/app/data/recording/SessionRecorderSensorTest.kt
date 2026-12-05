package com.flowtimer.app.data.recording

import android.content.Context
import androidx.room3.Room
import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.sensor.*
import com.flowtimer.sensor.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SessionRecorderSensorTest {
    private lateinit var db: FlowtimerDatabase
    private lateinit var recorder: SessionRecorder
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext<Context>(),
            FlowtimerDatabase::class.java).allowMainThreadQueries().build()
    }
    @After fun teardown() { recorder.close(); db.close() }
    private fun await(condition: suspend () -> Boolean) = runBlocking {
        withTimeout(10000) { while (!condition()) delay(10) }
    }
    private fun event(index: Int, source: RepSource, independent: Boolean = false) : SetCompleted {
        val key = CounterSetKey("s", "set$index", "exercise")
        return SetCompleted(1000L + index, index, 900, 60, 70, 10, TriggerSource.SENSOR,
            "exercise", "Press", 42.5, 7, true, source.name, 8, key.setToken,
            ConfirmedSetLearning(key, 7, source,
                if (independent) RepConfirmationOrigin.MANUAL_ENTRY else RepConfirmationOrigin.LIVE_ACCEPTED,
                independent, RepCountResult(RepResultKey(key, "chip", 1, index.toLong()), 8, SignalQuality.GOOD,
                    trace = SetTrace("exercise", "chip", RepEngineVersion.V2_RELIABLE, 1,
                        listOf(SensorSample(1000, 0.0, 0.0, 1.0, 10.0, 0.0, 0.0)), emptyList(),
                        8, SignalQuality.GOOD, 900, 100))))
    }
    @Test fun `confirmed reps dual write once and sink observes committed rows before learning failure`() {
        val seen = mutableListOf<ConfirmedSetLearning>()
        recorder = SessionRecorder(db, false, ConfirmedSetLearningSink { learning ->
            val session = db.sessionDao().openSessions().single()
            assertEquals(learning.confirmedReps, db.sessionDao().setsFor(session.id).last().reps)
            assertEquals(learning.confirmedReps, db.setLogDao().forExercise("exercise").last().reps)
            synchronized(seen) { seen += learning }
            throw IllegalStateException("injected learner failure AFTER commit")
        })
        recorder.onEvent(SessionStarted(1000, 60))
        val e = event(1, RepSource.SENSOR_CORRECTED, true)
        recorder.onEvent(e); recorder.onEvent(e)
        recorder.onEvent(SessionEnded(3000))
        await { recorder.lastEndedSessionId.value != null }
        runBlocking {
            val session = db.sessionDao().sessionWithSets(recorder.lastEndedSessionId.value!!)!!
            assertEquals(1, session.sets.size)
            assertEquals(1, db.setLogDao().forExercise("exercise").size)
            assertEquals(7, session.sets.single().reps)
            assertEquals(8, session.sets.single().sensorReps)
            assertEquals(RepSource.SENSOR_CORRECTED.name, session.sets.single().repSource)
            assertEquals(297.5, session.session.volumeKg, 0.0)
            assertEquals(1, session.session.prs)
        }
        assertEquals(1, seen.size)
        assertTrue(seen.single().independentlyConfirmed)
    }
    @Test fun `all confirmed sources preserve trigger separately and only correction carries independent truth`() {
        val seen = mutableListOf<ConfirmedSetLearning>()
        recorder = SessionRecorder(db, false, ConfirmedSetLearningSink { synchronized(seen) { seen += it } })
        recorder.onEvent(SessionStarted(1000, 60))
        RepSource.entries.forEachIndexed { i, source -> recorder.onEvent(event(i + 1, source, source == RepSource.SENSOR_CORRECTED)) }
        recorder.onEvent(SessionEnded(6000))
        await { recorder.lastEndedSessionId.value != null }
        runBlocking {
            val session = db.sessionDao().sessionWithSets(recorder.lastEndedSessionId.value!!)!!
            assertEquals(RepSource.entries.map { it.name }, session.sets.map { it.repSource })
            assertTrue(session.sets.all { it.trigger == TriggerSource.SENSOR.name && it.reps == 7 })
            assertEquals(4, db.setLogDao().forExercise("exercise").size)
            assertEquals(1190.0, session.session.volumeKg, 0.0)
        }
        assertEquals(listOf(RepSource.SENSOR_CORRECTED), seen.filter { it.independentlyConfirmed }.map { it.source })
        assertEquals(1, seen.size) // accepted machine proposals never enter the learner
    }
    @Test fun `failed second insert rolls back first insert and cannot invoke learner`() {
        var learned = 0
        recorder = SessionRecorder(db, false, ConfirmedSetLearningSink { learned++ })
        runBlocking {
            db.useWriterConnection { connection ->
                connection.executeSQL("CREATE TRIGGER reject_log BEFORE INSERT ON set_logs BEGIN SELECT RAISE(ABORT, 'injected second insert failure'); END")
            }
        }
        recorder.onEvent(SessionStarted(1000, 60))
        recorder.onEvent(event(1, RepSource.SENSOR_CORRECTED, true))
        recorder.onEvent(SessionEnded(4000))
        await { recorder.lastEndedSessionId.value != null }
        runBlocking {
            val session = db.sessionDao().sessionWithSets(recorder.lastEndedSessionId.value!!)!!
            assertTrue(session.sets.isEmpty())
            assertTrue(db.setLogDao().forExercise("exercise").isEmpty())
            assertEquals(0.0, session.session.volumeKg, 0.0)
        }
        assertEquals(0, learned)
    }
    @Test fun `cancellation is rethrown and never swallowed as a recording failure`() {
        val parent = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val cancelled = CompletableDeferred<Unit>()
        recorder = SessionRecorder(db, false, ConfirmedSetLearningSink {
            cancelled.complete(Unit)
            throw CancellationException("injected cancellation after commit")
        }, parent)
        recorder.onEvent(SessionStarted(1000, 60))
        recorder.onEvent(event(1, RepSource.SENSOR_CORRECTED, true))
        recorder.onEvent(event(2, RepSource.SENSOR))
        runBlocking { withTimeout(10000) { cancelled.await(); parent.coroutineContext[Job]!!.children.single().children.toList().forEach { it.join() } } }
        runBlocking {
            val session = db.sessionDao().openSessions().single()
            assertEquals(1, db.sessionDao().setsFor(session.id).size)
            assertEquals(1, db.setLogDao().forExercise("exercise").size)
        }
        parent.cancel()
    }
    @Test fun `stable tokens deduplicate altered indices and stale session delivery`() {
        recorder = SessionRecorder(db, false)
        recorder.onEvent(SessionStarted(1000, 60, sessionToken = "s"))
        val e = event(1, RepSource.MANUAL).copy(sessionToken = "s")
        recorder.onEvent(e)
        recorder.onEvent(e.copy(setIndex = 2))
        recorder.onEvent(event(3, RepSource.SENSOR).copy(sessionToken = "old-session"))
        recorder.onEvent(SessionEnded(5000))
        await { recorder.lastEndedSessionId.value != null }
        runBlocking {
            assertEquals(1, db.sessionDao().setsFor(recorder.lastEndedSessionId.value!!).size)
            assertEquals(1, db.setLogDao().forExercise("exercise").size)
        }
    }
    @Test fun `recorder gates absent aborted and machine accepted payloads before the learner`() {
        // Plan §8.5/§9.1: the recorder gates trace-free (identity, abort,
        // truth quality); trace-level gates (stale revision, empty samples)
        // belong to the learner and are covered by ProfileLearnerShadowTest.
        var learned = 0
        recorder = SessionRecorder(db, false, ConfirmedSetLearningSink { learned++ })
        recorder.onEvent(SessionStarted(1000, 60))
        (1..4).forEach { i ->
            val e = event(i, RepSource.SENSOR_CORRECTED, true)
            val l = e.learning!!
            val result = l.result!!
            val invalid = when (i) {
                1 -> l.copy(result = null)
                2 -> l.copy(result = result.copy(abortReason = SetAbortReason.DISCONNECT))
                3 -> l.copy(origin = RepConfirmationOrigin.RECOUNT_ACCEPTED)
                else -> l.copy(origin = RepConfirmationOrigin.PLANNED_FALLBACK)
            }
            recorder.onEvent(e.copy(learning = invalid))
        }
        recorder.onEvent(SessionEnded(8000))
        await { recorder.lastEndedSessionId.value != null }
        assertEquals(0, learned)
        runBlocking { assertEquals(4, db.sessionDao().setsFor(recorder.lastEndedSessionId.value!!).size) }
    }
}
