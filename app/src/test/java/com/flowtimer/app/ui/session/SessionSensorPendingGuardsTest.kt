package com.flowtimer.app.ui.session

import com.flowtimer.app.data.recording.SetCompleted
import com.flowtimer.app.data.recording.TriggerSource
import com.flowtimer.app.domain.Phase
import com.flowtimer.app.service.TimerPhase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §4.4/§8: while a pending proposal exists, pause/resume and skip stay
 * usable (skip defers exactly once), preset/nudge stay locked, and the
 * notification edits the pending number without ever saving by itself.
 */
@RunWith(RobolectricTestRunner::class)
class SessionSensorPendingGuardsTest {
    private val harness = SensorSessionHarness()

    @Before fun setUp() = harness.setUp()
    @After fun tearDown() = harness.tearDown()

    @Test
    fun `pause and resume work during pending, preset and nudge stay locked`() {
        val controller = harness.controller()
        harness.driveToPending(controller)
        assertEquals(Phase.REST, controller.sessionState.value!!.phase)
        assertEquals(TimerPhase.Running, harness.engine.state.value.phase)

        controller.pauseRest()
        assertEquals(1, harness.engine.pauseCalls)
        controller.resumeRest()
        assertEquals(1, harness.engine.resumeCalls)

        val restBefore = controller.sessionState.value!!.restTotal
        controller.selectRest(60)
        controller.nudgeRest(30)
        assertEquals("preset/nudge must not move during pending", restBefore, controller.sessionState.value!!.restTotal)
    }

    @Test
    fun `skip during pending defers exactly once and advances after confirm`() {
        val controller = harness.controller()
        harness.driveToPending(controller)
        controller.skipRest()
        controller.skipRest()
        assertEquals(Phase.REST, controller.sessionState.value!!.phase)
        assertTrue(controller.pendingProposal.value!!.advanceDeferred)

        val token = controller.pendingProposal.value!!.set.setToken
        assertTrue(controller.confirmPending(token))
        // Deferred advance landed exactly once: WORK set 2.
        assertEquals(Phase.WORK, controller.sessionState.value!!.phase)
        assertEquals(2, controller.sessionState.value!!.setNum)
    }

    @Test
    fun `notification edit changes the pending number but never saves`() {
        val controller = harness.controller()
        harness.driveToPending(controller, count = 8, recountCount = 9)
        val listener = harness.engine.trainingListener!!

        listener.onPendingValuesChanged(weightKg = null, reps = 5)
        assertEquals(5, controller.pendingProposal.value!!.confirmedReps)
        assertTrue(harness.engine.events.filterIsInstance<SetCompleted>().isEmpty())

        // "Satz loggen" from the notification must not save during pending.
        listener.onLogSetFromNotification()
        assertTrue(harness.engine.events.filterIsInstance<SetCompleted>().isEmpty())
        assertEquals(5, controller.pendingProposal.value!!.confirmedReps)
    }

    @Test
    fun `weight stays frozen during pending`() {
        val controller = harness.controller()
        harness.driveToPending(controller)
        val frozenWeight = controller.pendingProposal.value!!.weightKg
        controller.setWeight(100.0)
        controller.adjustWeight(1)
        assertEquals(frozenWeight, controller.pendingProposal.value!!.weightKg, 0.0)
        assertFalse(controller.sessionState.value!!.curW == 100.0)
    }

    @Test
    fun `manual set without engaged counter never creates a pending proposal`() {
        val controller = harness.controller()
        harness.counter.available = false
        controller.logSet()
        assertEquals(null, controller.pendingProposal.value)
        assertEquals(1, harness.engine.events.filterIsInstance<SetCompleted>().size)
        assertEquals(TriggerSource.MANUAL, harness.engine.events.filterIsInstance<SetCompleted>().single().trigger)
    }
}
