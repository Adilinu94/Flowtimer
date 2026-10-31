package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.ui.theme.FlowtimerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The settings block is where mode, fixed song and latency offset are set. The
 * latches matter: a stepper that moves by 9 ms, a clamp that lets the offset
 * run past ±200 ms, or a segment that reports the same mode it already had
 * would all pass a compile check.
 */
@RunWith(RobolectricTestRunner::class)
class RestMusicSettingsSectionUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theCurrentModeIsMarked() {
        render(mode = RestMusicMode.RANDOM)

        compose.onNodeWithText("RANDOM").assertIsSelected()
        compose.onNodeWithText("OFF").assertIsNotSelected()
    }

    @Test
    fun selectingAModeReportsIt() {
        var reported: RestMusicMode? = null
        render(mode = RestMusicMode.OFF, onModeSelected = { reported = it })

        compose.onNodeWithText("FIXED SONG").performClick()

        assertEquals(RestMusicMode.FIXED, reported)
    }

    @Test
    fun theLatencyStepperMovesInTenMillisecondSteps() {
        var reported: Int? = null
        render(latencyOffsetMs = 0, onLatencyChanged = { reported = it })

        compose.onNodeWithContentDescription("10 ms less").performClick()
        assertEquals(-10, reported)

        reported = null
        compose.onNodeWithContentDescription("10 ms more").performClick()
        assertEquals(10, reported)
    }

    @Test
    fun theStepperStopsAtTheLowerEnd() {
        render(latencyOffsetMs = -200)

        compose.onNodeWithContentDescription("10 ms less").assertIsNotEnabled()
    }

    @Test
    fun theStepperStopsAtTheUpperEnd() {
        render(latencyOffsetMs = 200)

        compose.onNodeWithContentDescription("10 ms more").assertIsNotEnabled()
    }

    @Test
    fun theFixedSongIsNamed() {
        render(trackTitle = "Bass Drop")

        compose.onNodeWithText("Bass Drop").assertIsDisplayed()
    }

    @Test
    fun theFixedSongSaysNoneWhenUnset() {
        render(trackTitle = null)

        compose.onNodeWithText("None").assertIsDisplayed()
    }

    @Test
    fun theLibraryButtonReportsTheTap() {
        var opened = false
        render(onOpenLibrary = { opened = true })

        compose.onNodeWithText("OPEN LIBRARY").performClick()

        assertTrue(opened)
    }

    @Test
    fun theSectionRendersInLightTheme() {
        render(dark = false)

        compose.onNodeWithText("OFF").assertIsDisplayed()
        compose.onNodeWithText("FIXED SONG").assertIsDisplayed()
        compose.onNodeWithText("RANDOM").assertIsDisplayed()
    }

    private fun render(
        mode: RestMusicMode = RestMusicMode.OFF,
        trackTitle: String? = null,
        trackCount: Int = 0,
        latencyOffsetMs: Int = 0,
        onModeSelected: (RestMusicMode) -> Unit = {},
        onLatencyChanged: (Int) -> Unit = {},
        onOpenLibrary: () -> Unit = {},
        dark: Boolean = true,
    ) {
        compose.setContent {
            FlowtimerTheme(isDark = dark) {
                Surface {
                    Column {
                        RestMusicSettingsContent(
                            mode = mode,
                            onModeSelected = onModeSelected,
                            trackTitle = trackTitle,
                            trackCount = trackCount,
                            latencyOffsetMs = latencyOffsetMs,
                            onLatencyChanged = onLatencyChanged,
                            onOpenLibrary = onOpenLibrary,
                        )
                    }
                }
            }
        }
    }
}
