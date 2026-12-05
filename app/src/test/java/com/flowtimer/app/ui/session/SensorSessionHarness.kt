package com.flowtimer.app.ui.session

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.SessionPreferences
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.recording.SessionEvent
import com.flowtimer.app.data.recording.TriggerSource
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.sensor.CounterAvailability
import com.flowtimer.app.sensor.CounterSetKey
import com.flowtimer.app.sensor.RepCountResult
import com.flowtimer.app.sensor.RepCounterCommands
import com.flowtimer.app.sensor.RepCounterPhase
import com.flowtimer.app.sensor.RepResultKey
import com.flowtimer.app.service.RestControl
import com.flowtimer.app.service.SensorSignal
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.service.TrainingListener
import com.flowtimer.sensor.domain.DeviceEvent
import com.flowtimer.sensor.domain.SensorSample
import com.flowtimer.sensor.domain.SetAbortReason
import com.flowtimer.sensor.domain.SetDiagnostics
import com.flowtimer.sensor.domain.SetRecount
import com.flowtimer.sensor.domain.SignalQuality
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain

/**
 * Shared harness for sensor session tests (Wave 3): in-memory DB, fake
 * engine (records rest starts/pauses), fake counter (gate-released result).
 * Mirrors the fakes in SessionSensorIntegrationTest.
 */
class SensorSessionHarness {
    lateinit var db: FlowtimerDatabase
    lateinit var context: Context
    lateinit var engine: FakeEngine
    lateinit var counter: FakeCounter
    lateinit var prefs: FakePrefs
    val controllers = mutableListOf<SessionController>()

    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FlowtimerDatabase::class.java).allowMainThreadQueries().build()
        runBlocking { db.exerciseDao().insert(ExerciseEntity("e1", "Press", "CHEST")) }
        engine = FakeEngine()
        counter = FakeCounter()
        prefs = FakePrefs()
    }

    fun tearDown() {
        controllers.forEach { it.dispose() }
        db.close()
        Dispatchers.resetMain()
    }

    fun controller(sets: Int = 3): SessionController {
        val c = SessionController(
            listOf("e1"), "Workout", db, engine, prefs, context, counter,
            listOf(SessionItem("e1", "Press", "CHEST", sets, "10", 40.0)),
        )
        controllers += c
        awaitCondition { engine.trainingListener != null }
        return c
    }

    fun awaitCondition(condition: () -> Boolean) {
        val until = System.currentTimeMillis() + 5_000
        while (!condition() && System.currentTimeMillis() < until) Thread.sleep(5)
        check(condition()) { "condition timed out" }
    }

    /** Drives a set into pending and releases the counter result. */
    fun driveToPending(
        controller: SessionController,
        count: Int = 8,
        quality: SignalQuality = SignalQuality.GOOD,
        recountCount: Int = 9,
    ) {
        engine.trainingListener!!.onSetStarted()
        controller.logSet()
        counter.release(count = count, quality = quality, recountCount = recountCount)
        awaitCondition { controller.pendingProposal.value?.ready == true }
    }

    class FakeEngine : RestControl {
        override val state = MutableStateFlow(TimerState())
        override val sensorSignals = MutableSharedFlow<SensorSignal>()
        override val backgroundAnchorFailed = MutableStateFlow(false)
        override val restTrigger = MutableStateFlow(com.flowtimer.app.data.RestTrigger.PICK_UP)
        override var trainingListener: TrainingListener? = null

        val events = mutableListOf<SessionEvent>()
        var restStarts = 0
        var pauseCalls = 0
        var resumeCalls = 0

        override fun startSession() = Unit
        override fun endSession() = Unit
        override fun startRest(seconds: Int, label: String?) {
            restStarts++
            state.value = state.value.copy(phase = TimerPhase.Running, remainingSeconds = seconds, restLabel = label)
        }
        override fun stop() { state.value = state.value.copy(phase = TimerPhase.Idle) }
        override fun pause() {
            pauseCalls++
            state.value = state.value.copy(phase = TimerPhase.Paused)
        }
        override fun resume() {
            resumeCalls++
            state.value = state.value.copy(phase = TimerPhase.Running)
        }
        override fun emitTrainingEvent(event: SessionEvent) { events += event }
    }

    class FakeCounter : RepCounterCommands {
        override val phase = MutableStateFlow(RepCounterPhase.IDLE)
        override val countedReps = MutableStateFlow(0)
        override val signalQuality = MutableStateFlow(SignalQuality.GOOD)
        override val lastResult = MutableStateFlow<RepCountResult?>(null)
        override val waveform = MutableStateFlow<List<Float>>(emptyList())
        override val availability = MutableStateFlow(CounterAvailability.READY)
        override val lastDiagnostics: StateFlow<SetDiagnostics?> = MutableStateFlow(null)
        var starts = 0
        var finishes = 0
        var available = true
        lateinit var key: CounterSetKey
        var gate = CompletableDeferred<RepCountResult>()

        override suspend fun start(key: CounterSetKey): Boolean {
            this.key = key
            starts++
            if (available) phase.value = RepCounterPhase.COUNTING
            return available
        }

        override suspend fun finish(key: CounterSetKey): RepCountResult {
            finishes++
            return gate.await()
        }

        fun release(count: Int = 8, quality: SignalQuality = SignalQuality.GOOD, recountCount: Int = 9) {
            gate.complete(
                RepCountResult(
                    RepResultKey(key, "chip", 1, starts.toLong()),
                    count,
                    quality,
                    recount = SetRecount.Result(recountCount, count, 2000.0, SetRecount.Confidence.HIGH, 0.0, false),
                    diagnostics = SetDiagnostics(countedReps = count, largeGapCount = 2, measuredSampleRateHz = 48.0),
                ),
            )
        }

        override fun abort(reason: SetAbortReason) { lastResult.value = null }
        override fun consume(key: RepResultKey): RepCountResult? = lastResult.value.also { lastResult.value = null }
        override fun close() = Unit
    }

    class FakePrefs : SessionPreferences {
        override val autoMode = MutableStateFlow(true)
        override val restPerExercise = MutableStateFlow<Map<String, Int>>(emptyMap())
        override suspend fun saveRestForExercise(exerciseId: String, seconds: Int) = Unit
    }

}
