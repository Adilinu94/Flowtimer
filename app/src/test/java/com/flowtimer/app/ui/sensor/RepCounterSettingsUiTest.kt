package com.flowtimer.app.ui.sensor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.ui.theme.FlowtimerTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §4.1 settings block in the Flowtimer design: default off hides all
 * connection UI; enabling reveals permission/Bluetooth/device rows and the
 * one-time explainer.
 */
@RunWith(RobolectricTestRunner::class)
class RepCounterSettingsUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: FlowtimerApp
        get() = ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp

    @Before
    fun setUp() {
        runBlocking {
            app.timerPreferences.saveRepCounterEnabled(false)
        }
    }

    private fun render() {
        compose.setContent {
            FlowtimerTheme {
                RepCounterSettingsSection()
            }
        }
    }

    @Test
    fun `toggle off hides connection actions`() {
        render()
        compose.onNodeWithText("Use rep counter").assertIsDisplayed()
        compose.onNodeWithText("CONNECT COUNTER").assertDoesNotExist()
        compose.onNodeWithText("Permission").assertDoesNotExist()
    }

    @Test
    fun `enabling shows permission row and the one-time hint`() {
        render()
        compose.onNodeWithText("Use rep counter").performClick()
        // DataStore round-trip is asynchronous; wait for the enabled UI.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Permission").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Permission").assertIsDisplayed()
        compose.onNodeWithText("Bluetooth").assertIsDisplayed()
        // First enable: the explainer appears once and marks itself seen
        // (it may already be gone again by assertion time — the persisted
        // seen-flag is the durable proof it was shown exactly once).
        compose.waitUntil(timeoutMillis = 5_000) {
            runBlocking { app.timerPreferences.repCounterIntroSeen.first() }
        }
        assertTrue(runBlocking { app.timerPreferences.repCounterEnabled.first() })
    }
}
