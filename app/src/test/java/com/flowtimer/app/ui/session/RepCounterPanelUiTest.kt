package com.flowtimer.app.ui.session

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.sensor.CounterAvailability
import com.flowtimer.app.sensor.RepCounterPhase
import com.flowtimer.app.ui.theme.FlowtimerTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §4.3 panel states: feature off renders nothing, no-chip is a slim
 * line, counting shows one semantics number, no-profile offers calibration.
 */
@RunWith(RobolectricTestRunner::class)
class RepCounterPanelUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val harness = SensorSessionHarness()
    private val app: FlowtimerApp
        get() = ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp

    @Before fun setUp() = harness.setUp()
    @After fun tearDown() = harness.tearDown()

    private fun renderPanel(controller: SessionController) {
        compose.setContent {
            FlowtimerTheme {
                RepCounterPanel(
                    controller = controller,
                    exerciseId = "e1",
                    onOpenSettings = {},
                    onOpenCalibration = {},
                )
            }
        }
    }

    @Test
    fun `feature off renders no panel at all`() {
        runBlocking { app.timerPreferences.saveRepCounterEnabled(false) }
        val controller = harness.controller()
        harness.counter.availability.value = CounterAvailability.READY
        renderPanel(controller)
        compose.onNodeWithText("No counter connected").assertDoesNotExist()
        compose.onNodeWithText("READY").assertDoesNotExist()
    }

    @Test
    fun `no chip shows the slim connect line`() {
        runBlocking { app.timerPreferences.saveRepCounterEnabled(true) }
        val controller = harness.controller()
        harness.counter.availability.value = CounterAvailability.NO_CHIP
        renderPanel(controller)
        // Panel gates on the DataStore enabled flow — wait for it to land.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithContentDescription("No counter connected").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("No counter connected").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("No counter connected").assertIsDisplayed()
        compose.onNodeWithText("CONNECT").assertIsDisplayed()
    }

    @Test
    fun `counting shows one semantics number and signal quality`() {
        runBlocking { app.timerPreferences.saveRepCounterEnabled(true) }
        val controller = harness.controller()
        harness.counter.phase.value = RepCounterPhase.COUNTING
        harness.counter.countedReps.value = 10
        harness.counter.waveform.value = listOf(0.4f, 1.2f, 2.4f, 1.0f)
        renderPanel(controller)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithContentDescription("10 reps counted").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("10 reps counted").assertIsDisplayed()
        compose.onNodeWithText("Signal good").assertIsDisplayed()
        compose.onNodeWithText("STOP COUNTING").assertIsDisplayed()
        assertTrue(true)
    }

    @Test
    fun `no profile offers calibration`() {
        runBlocking { app.timerPreferences.saveRepCounterEnabled(true) }
        val controller = harness.controller()
        harness.counter.availability.value = CounterAvailability.NO_PROFILE
        renderPanel(controller)
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Not calibrated for this exercise").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Not calibrated for this exercise").assertIsDisplayed()
        compose.onNodeWithText("CALIBRATE").assertIsDisplayed()
    }
}
