package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.height
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.restmusic.RestMusicUiState
import com.flowtimer.app.ui.theme.FlowtimerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The rest card is the only place the running pause says which song is playing
 * and where its drop sits. Rendering it for real is the point: a state that
 * added a third line, a badge that pushed the text down, or a long press that
 * never opened the dialog would all pass a compile check.
 */
@RunWith(RobolectricTestRunner::class)
class RestMusicCardUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun offStateOffersTheSetup() {
        render(state = RestMusicUiState.Off, mode = RestMusicMode.OFF)

        compose.onNodeWithText("Rest music off").assertIsDisplayed()
        compose.onNodeWithText("Tap to pick a song").assertIsDisplayed()
    }

    @Test
    fun unplayableStateInvitesAnImport() {
        render(state = RestMusicUiState.NoTracks, mode = RestMusicMode.FIXED)

        compose.onNodeWithText("No playable song").assertIsDisplayed()
        compose.onNodeWithText("Tap to import or analyse one").assertIsDisplayed()
    }

    @Test
    fun playingNamesTheSongAndBothTimes() {
        render(state = RestMusicUiState.Playing("Bass Drop", dropMs = 65_000, startMs = 45_000))

        compose.onNodeWithText("Bass Drop").assertIsDisplayed()
        compose.onNodeWithText("Drop at 1:05 · starts at 0:45").assertIsDisplayed()
    }

    @Test
    fun noFitNamesTheLongestUsableRest() {
        render(state = RestMusicUiState.NoFit("Bass Drop", maxRestSec = 45))

        compose.onNodeWithText("Bass Drop").assertIsDisplayed()
        compose.onNodeWithText("No drop fits · at most 45 s rest").assertIsDisplayed()
    }

    @Test
    fun playbackFailedStateNamesTheSong() {
        render(state = RestMusicUiState.PlaybackFailed("Bass Drop"))

        compose.onNodeWithText("Bass Drop").assertIsDisplayed()
        compose.onNodeWithText("Cannot be played · pick another song").assertIsDisplayed()
    }

    @Test
    fun tappingTheCardOpensTheLibrary() {
        var opened = false
        render(state = RestMusicUiState.Off, onOpenLibrary = { opened = true })

        compose.onNodeWithTag("rest_music_card").performClick()

        assertTrue(opened)
    }

    @Test
    fun longPressingTheCardOpensTheModeDialogAndReportsTheChoice() {
        var reported: RestMusicMode? = null
        render(state = RestMusicUiState.Off, onSelectMode = { reported = it })

        compose.onNodeWithTag("rest_music_card").performTouchInput { longClick() }
        compose.onNodeWithText("RANDOM").performClick()

        assertEquals(RestMusicMode.RANDOM, reported)
    }

    @Test
    fun fixedSongIsNotSelectableWithoutASong() {
        render(state = RestMusicUiState.Off, fixedTrackTitle = null)

        compose.onNodeWithTag("rest_music_card").performTouchInput { longClick() }

        compose.onNodeWithText("FIXED SONG").assertIsNotEnabled()
        compose.onNodeWithText("Pick a fixed song in the library first").assertIsDisplayed()
    }

    @Test
    fun fixedSongBecomesSelectableWithASong() {
        render(state = RestMusicUiState.NoTracks, fixedTrackTitle = "Bass Drop")

        compose.onNodeWithTag("rest_music_card").performTouchInput { longClick() }

        compose.onNodeWithText("FIXED SONG").assertIsEnabled()
    }

    @Test
    fun everyStateHasTheSameHeight() {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    Column {
                        RestMusicCard(RestMusicUiState.Off, RestMusicMode.OFF, null, {}, {})
                        RestMusicCard(RestMusicUiState.NoTracks, RestMusicMode.FIXED, "Bass Drop", {}, {})
                        RestMusicCard(
                            RestMusicUiState.Playing("Bass Drop", dropMs = 65_000, startMs = 45_000),
                            RestMusicMode.RANDOM,
                            null,
                            {},
                            {},
                        )
                        RestMusicCard(RestMusicUiState.NoFit("Bass Drop", maxRestSec = 45), RestMusicMode.OFF, null, {}, {})
                    }
                }
            }
        }

        val cards = compose.onAllNodesWithTag("rest_music_card")
        val heights = (0 until 4).map { cards[it].getUnclippedBoundsInRoot().height }

        assertEquals(heights[0], heights[1])
        assertEquals(heights[0], heights[2])
        assertEquals(heights[0], heights[3])
    }

    private fun render(
        state: RestMusicUiState,
        mode: RestMusicMode = RestMusicMode.OFF,
        fixedTrackTitle: String? = null,
        onOpenLibrary: () -> Unit = {},
        onSelectMode: (RestMusicMode) -> Unit = {},
    ) {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    RestMusicCard(
                        state = state,
                        mode = mode,
                        fixedTrackTitle = fixedTrackTitle,
                        onOpenLibrary = onOpenLibrary,
                        onSelectMode = onSelectMode,
                    )
                }
            }
        }
    }
}
