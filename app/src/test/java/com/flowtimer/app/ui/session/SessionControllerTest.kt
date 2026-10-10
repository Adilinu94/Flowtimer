package com.flowtimer.app.ui.session

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.RestTrigger
import com.flowtimer.app.data.SessionPreferences
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.recording.SessionEnded
import com.flowtimer.app.data.recording.SessionEvent
import com.flowtimer.app.data.recording.SessionStarted
import com.flowtimer.app.data.recording.SetCompleted
import com.flowtimer.app.data.recording.TriggerSource
import com.flowtimer.app.domain.Phase
import com.flowtimer.app.domain.SessionState
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.service.RestControl
import com.flowtimer.app.service.SensorSignal
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.service.TrainingListener
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The session cycle — work, log, rest, skip, pause, finish — is where a bug
 * costs the user a workout, and until [RestControl] and [SessionPreferences]
 * existed it could not be exercised off a device at all (V4 §2.8).
 *
 * Robolectric only for the `Context` Room needs; the engine and the preference
 * store are fakes, so nothing here depends on sensors, a foreground service or
 * a DataStore file.
 *
 * No `runTest`: the controller starts its session from `init` in a
 * fire-and-forget coroutine, and the assertions are about the state that
 * coroutine leaves behind. `runTest`'s virtual clock would report an unfinished
 * session as a failure instead of waiting a millisecond for it.
 */
@RunWith(RobolectricTestRunner::class)
class SessionControllerTest {

    private lateinit var db: FlowtimerDatabase
    private lateinit var context: Context
    private lateinit var engine: FakeEngine
    private lateinit var preferences: FakePreferences

    @Before
    fun setUp() {
        // Unconfined, so the controller's own scope runs eagerly and the tests
        // do not have to drive a main looper by hand.
        Dispatchers.setMain(UnconfinedTestDispatcher())
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FlowtimerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        engine = FakeEngine()
        preferences = FakePreferences()
    }

    @After
    fun tearDown() {
        db.close()
        Dispatchers.resetMain()
    }

    private fun controller(
        vararg exercises: Pair<String, String>,
        name: String = "Push",
        preview: List<com.flowtimer.app.domain.SessionItem> = emptyList(),
    ): SessionController {
        val controller = SessionController(
            exerciseIds = exercises.map { it.first },
            sessionName = name,
            db = db,
            engine = engine,
            preferences = preferences,
            context = context,
            previewItems = preview,
        )
        // `start()` is asynchronous by design; wait for the session state it
        // builds rather than guessing at a delay.
        awaitState(controller)
        return controller
    }

    private fun awaitState(controller: SessionController): SessionState {
        val deadline = System.currentTimeMillis() + 5_000
        while (System.currentTimeMillis() < deadline) {
            controller.sessionState.value?.let { return it }
            Thread.sleep(5)
        }
        throw AssertionError("the session never reached a state")
    }

    @Test
    fun `a new session opens on the first exercise and arms the engine`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
            db.exerciseDao().insert(ExerciseEntity(id = "e2", name = "Rudern", muscle = "BACK"))
        }

        val controller = controller("e1" to "Bankdrücken", "e2" to "Rudern")
        val state = controller.sessionState.value!!

        assertEquals(Phase.WORK, state.phase)
        assertEquals("Bankdrücken", state.current.name)
        // Total sets is summed across the exercises, not per exercise: two
        // exercises at the 3-set default are six sets of work.
        assertEquals(6, state.totalSets)
        assertEquals(1, engine.startSessionCalls)

        // The recording is opened through the controller, not the engine, so it
        // carries the workout name.
        val started = engine.events.filterIsInstance<SessionStarted>().single()
        assertEquals("Push", started.name)
        // Attached before startSession, so the engine's own SessionStarted is
        // suppressed and cannot double-record the workout.
        assertNotNull(engine.trainingListener)
        controller.dispose()
    }

    @Test
    fun `logging a set records it, starts the rest and books the next work block`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
        }
        preferences.seedRest("e1", 120)

        val controller = controller("e1" to "Bankdrücken")
        controller.setWeight(85.0)
        controller.setReps(6)
        controller.logSet()

        val event = engine.events.filterIsInstance<SetCompleted>().single()
        assertEquals("e1", event.exerciseId)
        assertEquals(TriggerSource.MANUAL, event.trigger)
        assertEquals(85.0, event.weightKg, 0.001)
        assertEquals(6, event.reps)
        assertEquals(1, event.setIndex)

        // The remembered rest, not the 90 s default, drives the countdown.
        assertEquals(120, engine.lastRestSeconds)
        assertEquals(TimerPhase.Running, engine.state.value.phase)
        assertEquals("Bankdrücken", engine.state.value.restLabel)

        // The rest is persisted per exercise, so the next session remembers it.
        assertEquals(120, preferences.restPerExerciseValue()["e1"])
        controller.dispose()
    }

    @Test
    fun `skipping the rest advances to the next work block and can end the session`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
        }

        val controller = controller("e1" to "Bankdrücken")

        // First set -> rest -> skip -> second work block, still exercise 1.
        controller.logSet()
        assertEquals(Phase.REST, controller.sessionState.value!!.phase)
        controller.skipRest()
        assertEquals(Phase.WORK, controller.sessionState.value!!.phase)
        assertEquals(2, controller.sessionState.value!!.setNum)

        // Three sets is the default, so the third one ends the session.
        controller.logSet()
        controller.skipRest()
        controller.logSet()

        assertEquals(Phase.DONE, controller.sessionState.value!!.phase)
        // The session is over: no countdown should keep running behind the
        // summary screen.
        assertTrue(engine.stops >= 1)
        controller.dispose()
    }

    @Test
    fun `the rest running out advances the session too, not only the skip button`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
            db.exerciseDao().insert(ExerciseEntity(id = "e2", name = "Rudern", muscle = "BACK"))
        }
        preferences.seedRest("e1", 90)

        val controller = controller("e1" to "Bankdrücken", "e2" to "Rudern")
        controller.logSet()
        assertEquals(Phase.REST, controller.sessionState.value!!.phase)

        // The engine crossing into Overtime is the signal the controller
        // listens to; there is no second timer anywhere in the app.
        engine.state.value = engine.state.value.copy(phase = TimerPhase.Overtime)

        awaitCondition { controller.sessionState.value?.phase == Phase.WORK }
        assertEquals("Bankdrücken", controller.sessionState.value!!.current.name)
        assertEquals(2, controller.sessionState.value!!.setNum)

        // After the last set of exercise 1 the session moves on to exercise 2 —
        // and the rest remembered for it is the one that was just used.
        controller.logSet()
        controller.skipRest()
        controller.logSet()
        controller.skipRest()

        assertEquals("Rudern", controller.sessionState.value!!.current.name)
        assertEquals(1, controller.sessionState.value!!.setNum)
        controller.dispose()
    }

    @Test
    fun `auto mode off ignores sensor pick-ups but never the manual button`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
        }
        preferences.autoMode.value = false

        val controller = controller("e1" to "Bankdrücken")
        awaitCondition { controller.autoMode.value == false }

        engine.trainingListener!!.onSetCompleted(TriggerSource.SENSOR)
        assertTrue(engine.events.filterIsInstance<SetCompleted>().isEmpty())

        // The explicit user action is unconditional: turning Auto-Modus off must
        // not disable the button that replaces it.
        controller.logSet()
        assertEquals(1, engine.events.filterIsInstance<SetCompleted>().size)
        controller.dispose()
    }

    @Test
    fun `finishing is idempotent and detaches the engine listener`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
        }

        val controller = controller("e1" to "Bankdrücken")
        controller.finish()
        controller.finish()
        controller.dispose()

        assertEquals(1, engine.events.filterIsInstance<SessionEnded>().size)
        assertEquals(1, engine.endSessionCalls)
        assertNull(engine.trainingListener)
    }

    @Test
    fun `the optimistic preview is visible before the database answers`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
        }
        val preview = listOf(
            com.flowtimer.app.domain.SessionItem(
                id = "e1",
                name = "Bankdrücken",
                muscle = "CHEST",
                sets = 5,
                reps = "8",
                suggestW = 80.0,
            ),
        )

        // Constructed without awaiting: the point is that the state exists
        // synchronously, at construction.
        val controller = SessionController(
            exerciseIds = listOf("e1"),
            sessionName = "Push",
            db = db,
            engine = engine,
            preferences = preferences,
            context = context,
            previewItems = preview,
        )

        val previewState = controller.sessionState.value
        assertNotNull("the stage must not open empty", previewState)
        assertEquals("Bankdrücken", previewState!!.current.name)
        // Five sets, not the default three: a repeated workout keeps its shape.
        assertEquals(5, previewState.totalSets)
        controller.dispose()
    }

    @Test
    fun `prefill suggests the last logged weight and rep count`() {
        seed {
            db.exerciseDao().insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))
            db.setLogDao().insert(
                SetLogEntity(exerciseId = "e1", weightKg = 92.5, reps = 4, dateMs = 1_700_000_000_000),
            )
        }

        val controller = controller("e1" to "Bankdrücken")
        val state = controller.sessionState.value!!

        assertEquals(92.5, state.curW, 0.001)
        assertEquals(4, state.curR)
        // 92.5 kg is already the best, so nothing is a PR before the first set
        // is even logged.
        assertTrue(state.newPRs.isEmpty())
        assertEquals(92.5, state.preBest.getValue("e1").first, 0.001)
        controller.dispose()
    }

    private fun awaitCondition(timeoutMs: Long = 5_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return
            Thread.sleep(5)
        }
        throw AssertionError("condition never became true")
    }

    /** Seeds rows before the controller is built; Room writes are suspending. */
    private fun seed(block: suspend () -> Unit) {
        kotlinx.coroutines.runBlocking { block() }
    }

    private fun FakePreferences.restPerExerciseValue(): Map<String, Int> =
        (restPerExercise as MutableStateFlow<Map<String, Int>>).value

    /** Minimal stand-in for [com.flowtimer.app.service.TimerEngine]. */
    private class FakeEngine : RestControl {
        override val state = MutableStateFlow(TimerState())
        override val sensorSignals = MutableSharedFlow<SensorSignal>()
        override val backgroundAnchorFailed = MutableStateFlow(false)
        override val restTrigger = MutableStateFlow(RestTrigger.PICK_UP)
        override var trainingListener: TrainingListener? = null

        val events = mutableListOf<SessionEvent>()
        var startSessionCalls = 0
        var endSessionCalls = 0
        var lastRestSeconds: Int? = null
        var stops = 0

        override fun startSession() {
            startSessionCalls++
            state.value = state.value.copy(phase = TimerPhase.Running, sessionActive = true)
        }

        override fun endSession() {
            endSessionCalls++
            state.value = state.value.copy(phase = TimerPhase.Idle, sessionActive = false)
        }

        override fun startRest(seconds: Int, label: String?) {
            lastRestSeconds = seconds
            state.value = state.value.copy(
                phase = TimerPhase.Running,
                remainingSeconds = seconds,
                restLabel = label,
                restTargetSeconds = seconds,
            )
        }

        override fun stop() {
            stops++
            state.value = state.value.copy(phase = TimerPhase.Idle, restLabel = null)
        }

        override fun pause() {
            state.value = state.value.copy(phase = TimerPhase.Paused)
        }

        override fun resume() {
            state.value = state.value.copy(phase = TimerPhase.Running)
        }

        override fun emitTrainingEvent(event: SessionEvent) {
            events += event
        }
    }

    /** In-memory stand-in for [com.flowtimer.app.data.TimerPreferences]. */
    private class FakePreferences : SessionPreferences {
        override val autoMode = MutableStateFlow(true)

        private val rest = mutableMapOf<String, Int>()
        private val restFlow = MutableStateFlow<Map<String, Int>>(emptyMap())
        override val restPerExercise: Flow<Map<String, Int>> = restFlow

        override suspend fun saveRestForExercise(exerciseId: String, seconds: Int) {
            rest[exerciseId] = seconds
            restFlow.value = rest.toMap()
        }

        fun seedRest(exerciseId: String, seconds: Int) {
            rest[exerciseId] = seconds
            restFlow.value = rest.toMap()
        }
    }
}
