package com.flowtimer.app.ui

import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.R
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.ui.components.muscleLabel
import com.flowtimer.app.ui.session.REST_PRESETS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Regression guards for the fixes that came out of the device stress test
 * on 2026-10-20.
 *
 * The muscle-chip bug is the one that is easy to reintroduce: the storage
 * key ("CHEST") and the display label ("Brust") are different things, and
 * only the display label belongs on the screen.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de")
class StressFixesTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `a muscle key becomes the German label`() {
        compose.setContent { Text(muscleLabel("CHEST")) }
        compose.onNodeWithText("Brust").assertIsDisplayed()
    }

    @Test
    fun `an unknown muscle key survives unchanged`() {
        compose.setContent { Text(muscleLabel("SONSTIGES")) }
        compose.onNodeWithText("SONSTIGES").assertIsDisplayed()
    }

    @Test
    fun `the workout count agrees with its label`() {
        val res = ApplicationProvider.getApplicationContext<android.content.Context>().resources
        assertEquals("Workout", res.getQuantityString(R.plurals.home_stat_workouts, 1))
        assertEquals("Workouts", res.getQuantityString(R.plurals.home_stat_workouts, 4))
    }

    @Test
    fun `the default rest is one of the offered presets`() {
        // The engine's default rest (90 s) has to be selectable in the stage,
        // otherwise the row can never mark the rest that is running while the
        // notification announces a different length.
        assertTrue(
            "the default rest ${TimerState().selectedPreset} s is missing from $REST_PRESETS",
            REST_PRESETS.contains(TimerState().selectedPreset),
        )
    }
}
