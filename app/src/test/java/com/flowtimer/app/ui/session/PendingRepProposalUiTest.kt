package com.flowtimer.app.ui.session

import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.data.recording.SetCompleted
import com.flowtimer.app.ui.theme.FlowtimerTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §4.4: the pending card offers live/recount/planned choices, a tap
 * only selects (never saves), and "Save set" is the single writing action.
 */
@RunWith(RobolectricTestRunner::class)
class PendingRepProposalUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val harness = SensorSessionHarness()

    @Before fun setUp() = harness.setUp()
    @After fun tearDown() = harness.tearDown()

    @Test
    fun `evaluating state disables save until the result lands`() {
        val controller = harness.controller()
        harness.engine.trainingListener!!.onSetStarted()
        controller.logSet()
        compose.setContent {
            FlowtimerTheme {
                val proposal by controller.pendingProposal.collectAsStateWithLifecycle()
                proposal?.let { PendingRepProposalCard(it, controller) }
            }
        }
        compose.onNodeWithText("Counter is evaluating…").assertIsDisplayed()
        compose.onNodeWithText("SAVE SET").assertIsNotEnabled()
        assertTrue(harness.engine.events.filterIsInstance<SetCompleted>().isEmpty())
    }

    @Test
    fun `recount selection pre-fills only - save writes exactly once`() {
        val controller = harness.controller()
        harness.driveToPending(controller, count = 8, recountCount = 9)
        compose.setContent {
            FlowtimerTheme {
                val proposal by controller.pendingProposal.collectAsStateWithLifecycle()
                proposal?.let { PendingRepProposalCard(it, controller) }
            }
        }
        compose.onNodeWithText("Live count: 8").assertIsDisplayed()
        compose.onNodeWithText("Recount: 9").assertIsDisplayed()

        // §8.3 default pre-fill is the usable live count (8).
        assertEquals(8, controller.pendingProposal.value!!.confirmedReps)

        compose.onNodeWithText("Recount: 9").performClick()
        assertEquals(9, controller.pendingProposal.value!!.confirmedReps)
        assertTrue(
            "selection alone must not save",
            harness.engine.events.filterIsInstance<SetCompleted>().isEmpty(),
        )
        compose.onNodeWithContentDescription("9 reps counted").assertIsDisplayed()

        compose.onNodeWithText("SAVE SET").performClick()
        val saved = harness.engine.events.filterIsInstance<SetCompleted>()
        assertEquals(1, saved.size)
        assertEquals(9, saved.single().reps)
    }
}
