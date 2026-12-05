package com.flowtimer.app.ui.session

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.*
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.recording.*
import com.flowtimer.app.domain.*
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.sensor.*
import com.flowtimer.app.service.*
import com.flowtimer.sensor.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.test.*
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SessionSensorIntegrationTest {
    private lateinit var db: FlowtimerDatabase
    private lateinit var context: Context
    private lateinit var engine: Engine
    private lateinit var counter: Counter
    private lateinit var prefs: Prefs
    private val controllers = mutableListOf<SessionController>()
    @Before fun setup() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FlowtimerDatabase::class.java).allowMainThreadQueries().build()
        runBlocking { db.exerciseDao().insert(ExerciseEntity("e1", "Press", "CHEST")) }
        engine = Engine(); counter = Counter(); prefs = Prefs()
    }
    @After fun teardown() { controllers.forEach { it.dispose() }; db.close(); Dispatchers.resetMain() }
    private fun controller(sets: Int = 3): SessionController {
        val c = SessionController(listOf("e1"), "Workout", db, engine, prefs, context, counter,
            listOf(SessionItem("e1", "Press", "CHEST", sets, "10", 40.0)))
        controllers += c
        await { engine.trainingListener != null }
        return c
    }
    private fun await(condition: () -> Boolean) {
        val until = System.currentTimeMillis() + 5000
        while (!condition() && System.currentTimeMillis() < until) Thread.sleep(5)
        assertTrue("condition timed out", condition())
    }
    @Test fun `rest starts at phone boundary while slow recount is still pending`() {
        val c = controller()
        c.setWeight(42.5)
        engine.trainingListener!!.onSetStarted()
        engine.trainingListener!!.onSetCompleted(TriggerSource.SENSOR)
        val p = c.pendingProposal.value!!
        assertEquals(1, engine.restStarts)
        assertEquals(Phase.REST, c.sessionState.value!!.phase)
        assertFalse(p.ready)
        assertTrue(engine.events.filterIsInstance<SetCompleted>().isEmpty())
        c.setReps(7) // arrives during recount; must never be overwritten
        c.setWeight(100.0)
        c.logSet(); c.startCounter()
        engine.state.value = engine.state.value.copy(phase = TimerPhase.Overtime)
        c.skipRest(); c.skipRest()
        counter.release()
        await { c.pendingProposal.value?.ready == true }
        assertEquals(7, c.pendingProposal.value!!.confirmedReps)
        assertFalse(c.confirmPending("stale"))
        assertTrue(c.confirmPending(p.set.setToken))
        assertFalse(c.confirmPending(p.set.setToken))
        val event = engine.events.filterIsInstance<SetCompleted>().single()
        assertEquals(7, event.reps)
        assertEquals(42.5, event.weightKg, 0.0)
        assertEquals(8, event.sensorReps)
        assertEquals(RepSource.SENSOR_CORRECTED.name, event.repSource)
        // Plan §8.2: the edit happened while the counter was engaged and
        // its live value was visible — assisted, not blind truth. (The old
        // assertion expected the pre-truth-quality "edited = independent"
        // semantics.)
        assertFalse(event.learning!!.independentlyConfirmed)
        assertEquals(TruthQuality.ASSISTED_CORRECTION, event.learning!!.effectiveTruthQuality)
        assertEquals(p.completedAt, event.timestamp)
        assertEquals(p.timing.setStartedAt, event.setStartedAt)
        assertEquals(1, engine.restStarts)
        assertEquals(Phase.WORK, c.sessionState.value!!.phase)
        assertEquals(2, c.sessionState.value!!.setNum)
        assertEquals(1, counter.starts)
    }
    @Test fun `accepted live and recount are not independently confirmed even when equal to typed values`() {
        val c = controller()
        c.setReps(8)
        engine.trainingListener!!.onSetStarted(); c.logSet(); counter.release()
        await { c.pendingProposal.value?.ready == true }
        assertTrue(c.choosePending(RepConfirmationOrigin.LIVE_ACCEPTED))
        assertTrue(c.confirmPending(c.pendingProposal.value!!.set.setToken))
        val first = engine.events.filterIsInstance<SetCompleted>().single()
        assertEquals(RepSource.SENSOR.name, first.repSource)
        assertFalse(first.learning!!.independentlyConfirmed)
        c.skipRest()
        counter.gate = CompletableDeferred()
        engine.trainingListener!!.onSetStarted(); c.logSet(); counter.release()
        await { c.pendingProposal.value?.ready == true }
        assertTrue(c.choosePending(RepConfirmationOrigin.RECOUNT_ACCEPTED))
        assertTrue(c.confirmPending(c.pendingProposal.value!!.set.setToken))
        val second = engine.events.filterIsInstance<SetCompleted>().last()
        assertEquals(9, second.reps)
        assertEquals(RepSource.SENSOR.name, second.repSource)
        assertFalse(second.learning!!.independentlyConfirmed)
    }
    @Test fun `final pending set never adds rest or advances and close requires explicit choice`() {
        val c = controller(sets = 1)
        engine.trainingListener!!.onSetStarted(); c.logSet()
        assertEquals(0, engine.restStarts)
        assertEquals(Phase.DONE, c.sessionState.value!!.phase)
        assertEquals(0, c.sessionState.value!!.completedSets)
        assertFalse(c.finish())
        assertTrue(c.closeNeedsConfirmation.value)
        c.skipRest(); c.addSet()
        counter.release(); await { c.pendingProposal.value?.ready == true }
        c.choosePending(RepConfirmationOrigin.LIVE_ACCEPTED)
        assertTrue(c.confirmPending(c.pendingProposal.value!!.set.setToken))
        assertEquals(0, engine.restStarts)
        assertEquals(1, c.sessionState.value!!.completedSets)
        assertEquals(Phase.DONE, c.sessionState.value!!.phase)
    }
    @Test fun `unusable live defaults to high recount per plan 8-3, never zero`() {
        val c = controller()
        engine.trainingListener!!.onSetStarted(); c.logSet()
        counter.release(count = 0, quality = SignalQuality.UNRELIABLE)
        await { c.pendingProposal.value?.ready == true }
        assertFalse(c.choosePending(RepConfirmationOrigin.LIVE_ACCEPTED))
        assertFalse(c.choosePending(RepConfirmationOrigin.MANUAL_ENTRY))
        // Plan §8.3 rule 3: live unusable + HIGH recount (fake: 9) -> the
        // recount is the pre-fill. It is still only a proposal: saving
        // happens through the explicit confirm below, source stays SENSOR
        // (machine-accepted, never learning truth).
        assertEquals(9, c.pendingProposal.value!!.confirmedReps)
        c.confirmPending(c.pendingProposal.value!!.set.setToken)
        val event = engine.events.filterIsInstance<SetCompleted>().single()
        assertEquals(9, event.reps)
        assertEquals(RepSource.SENSOR.name, event.repSource)
        assertFalse(event.learning!!.independentlyConfirmed)
    }
    @Test fun `auto disabled still stops counter without starting rest or logging`() {
        prefs.autoMode.value = false
        val c = controller()
        engine.trainingListener!!.onSetStarted()
        engine.trainingListener!!.onSetCompleted(TriggerSource.SENSOR)
        assertEquals(1, counter.finishes)
        assertEquals(0, engine.restStarts)
        assertNull(c.pendingProposal.value)
        counter.release()
        assertEquals(Phase.WORK, c.sessionState.value!!.phase)
        assertTrue(engine.events.filterIsInstance<SetCompleted>().isEmpty())
    }
    @Test fun `dispose discards unconfirmed result and finalizes only previous committed sets`() {
        val c = controller()
        c.logSet(); c.skipRest() // no engaged counter: unchanged manual path
        engine.trainingListener!!.onSetStarted(); c.logSet()
        c.dispose(); counter.release()
        assertNull(c.pendingProposal.value)
        assertEquals(1, engine.events.filterIsInstance<SetCompleted>().size)
        assertEquals(1, engine.events.filterIsInstance<SessionEnded>().size)
    }
    @Test fun `missing asynchronous counter still follows original manual completion path`() {
        counter.available = false
        val c = controller()
        engine.trainingListener!!.onSetStarted(); c.logSet()
        assertNull(c.pendingProposal.value)
        assertEquals(1, engine.restStarts)
        assertEquals(RepSource.MANUAL.name, engine.events.filterIsInstance<SetCompleted>().single().repSource)
    }
    @Test fun `confirmation before rest end never restarts countdown or advances early`() {
        val c = controller()
        engine.trainingListener!!.onSetStarted(); c.logSet(); counter.release()
        await { c.pendingProposal.value?.ready == true }
        assertTrue(c.choosePending(RepConfirmationOrigin.LIVE_ACCEPTED))
        val before = engine.state.value
        c.confirmPending(c.pendingProposal.value!!.set.setToken)
        assertEquals(before, engine.state.value)
        assertEquals(1, engine.restStarts)
        assertEquals(Phase.REST, c.sessionState.value!!.phase)
        assertEquals(1, c.sessionState.value!!.setNum)
        engine.state.value = before.copy(phase = TimerPhase.Overtime)
        assertEquals(Phase.WORK, c.sessionState.value!!.phase)
        assertEquals(2, c.sessionState.value!!.setNum)
    }
    private class Counter : RepCounterCommands {
        override val phase = MutableStateFlow(RepCounterPhase.IDLE)
        override val countedReps = MutableStateFlow(0)
        override val signalQuality = MutableStateFlow(SignalQuality.GOOD)
        override val lastResult = MutableStateFlow<RepCountResult?>(null)
        override val waveform = MutableStateFlow<List<Float>>(emptyList())
        override val availability = MutableStateFlow(CounterAvailability.READY)
        override val lastDiagnostics = MutableStateFlow<com.flowtimer.sensor.domain.SetDiagnostics?>(null)
        var starts = 0; var finishes = 0
        var available = true
        lateinit var key: CounterSetKey
        var gate = CompletableDeferred<RepCountResult>()
        override suspend fun start(key: CounterSetKey): Boolean { this.key = key; starts++; return available }
        override suspend fun finish(key: CounterSetKey): RepCountResult { finishes++; return gate.await() }
        fun release(count: Int = 8, quality: SignalQuality = SignalQuality.GOOD) {
            gate.complete(RepCountResult(RepResultKey(key, "chip", 1, starts.toLong()), count, quality,
                recount = SetRecount.Result(9, count, 2000.0, SetRecount.Confidence.HIGH, 0.0, false)))
        }
        override fun abort(reason: SetAbortReason) { lastResult.value = null }
        override fun consume(key: RepResultKey): RepCountResult? = lastResult.value.also { lastResult.value = null }
        override fun close() = Unit
    }
    private class Prefs : SessionPreferences {
        override val autoMode = MutableStateFlow(true)
        override val restPerExercise = MutableStateFlow<Map<String, Int>>(emptyMap())
        override suspend fun saveRestForExercise(exerciseId: String, seconds: Int) = Unit
    }
    private class Engine : RestControl {
        override val state = MutableStateFlow(TimerState())
        override val sensorSignals = MutableSharedFlow<SensorSignal>()
        override val backgroundAnchorFailed = MutableStateFlow(false)
        override val restTrigger = MutableStateFlow(RestTrigger.PICK_UP)
        override var trainingListener: TrainingListener? = null
        val events = mutableListOf<SessionEvent>()
        var restStarts = 0
        override fun startSession() = Unit
        override fun endSession() = Unit
        override fun startRest(seconds: Int, label: String?) {
            restStarts++; state.value = state.value.copy(phase = TimerPhase.Running, remainingSeconds = seconds)
        }
        override fun stop() { state.value = state.value.copy(phase = TimerPhase.Idle) }
        override fun pause() = Unit
        override fun resume() = Unit
        override fun emitTrainingEvent(event: SessionEvent) { events += event }
    }
}
