package com.flowtimer.app.ui.sensor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.ui.AppRoot
import com.flowtimer.app.ui.theme.FlowtimerTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §4.10 smoke: the app shell (with permission host, nav actions and
 * calibration overlays wired) renders its tab bar without crashing.
 * Overlay open/close flows are covered by the wizard/settings tests.
 */
@RunWith(RobolectricTestRunner::class)
class SensorNavigationUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun appRootRendersTabBarWithCounterWiring() {
        val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp
        kotlinx.coroutines.runBlocking { app.timerPreferences.saveOnboardingDone() }
        compose.setContent {
            FlowtimerTheme {
                AppRoot()
            }
        }
        // Tab labels are content descriptions (icon-only bar): Home tab = "Today".
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithContentDescription("Today").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Today").assertIsDisplayed()
    }
}
