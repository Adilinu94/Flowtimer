package com.flowtimer.app.ui.restmusic

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.restmusic.WaveformCodec
import com.flowtimer.app.ui.theme.FlowtimerTheme
import com.flowtimer.audio.Waveform
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The editor is the only place the user can correct what the detector
 * suggested. Rendering it for real is the point: a slider that moves by 10 ms,
 * a preview that does not follow the marker, or a save that writes the old
 * list would all pass a compile check.
 */
@RunWith(RobolectricTestRunner::class)
class RestTrackEditorUiTest {

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun aWaveformWithThreeMarkersRenders() {
        render(track())

        compose.onNodeWithTag("waveform").assertIsDisplayed()
        compose.onNodeWithText("3:05 · 3 drops").assertIsDisplayed()
        compose.onNodeWithText("1:05.000").assertIsDisplayed()
    }

    @Test
    fun removingADropReducesTheCount() {
        render(track())

        compose.onNodeWithTag("remove_drop").performScrollTo().performClick()

        compose.onNodeWithText("3:05 · 2 drops").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun addingADropSelectsANewMarkerThatCanBecomePrimary() {
        render(track())

        compose.onNodeWithTag("add_drop").performScrollTo().performClick()
        compose.onNodeWithText("1:06.000").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("Primary").fetchSemanticsNodes().isEmpty())

        compose.onNodeWithTag("make_primary").performScrollTo().performClick()
        compose.onNodeWithText("Primary").assertIsDisplayed()
    }

    @Test
    fun theSliderMovesTheSelectedDropAndSeeksThePreview() {
        var seeked: Long? = null
        render(track = track(), onSeekPreview = { seeked = it })

        compose.onNodeWithTag("drop_slider").performSemanticsAction(SemanticsActions.SetProgress) {
            it(100_000f)
        }

        compose.onNodeWithText("1:40.000").assertIsDisplayed()
        assertEquals(100_000L, seeked)
    }

    @Test
    fun aMarkerStopsOneSecondBeforeItsNeighbourInsteadOfMerging() {
        var saved: List<Long>? = null
        render(track = track(), onSave = { _, drops, _ -> saved = drops })

        compose.onNodeWithTag("drop_slider").performSemanticsAction(SemanticsActions.SetProgress) {
            it(120_000f)
        }
        compose.onNodeWithText("1:59.000").assertIsDisplayed()
        compose.onNodeWithText("3:05 · 3 drops").assertIsDisplayed()

        compose.onNodeWithTag("save").performScrollTo().performClick()
        compose.waitUntil(5_000) { saved != null }
        assertEquals(listOf(12_000L, 119_000L, 120_000L), saved)
    }

    @Test
    fun theFineStepsMoveTheDropAndRestartThePreview() {
        val seeks = mutableListOf<Long>()
        render(track = track(), onSeekPreview = { seeks += it })

        compose.onNodeWithTag("nudge_-20").performScrollTo().performClick()
        compose.onNodeWithText("1:04.980").assertIsDisplayed()

        compose.onNodeWithTag("nudge_100").performScrollTo().performClick()
        compose.onNodeWithText("1:05.080").assertIsDisplayed()

        assertEquals(listOf(64_980L, 65_080L), seeks)
    }

    @Test
    fun thePlayPauseButtonTogglesThePreview() {
        var toggles = 0
        render(track = track(), onTogglePreview = { toggles++ })

        compose.onNodeWithTag("preview_toggle").assertIsEnabled().performClick()

        assertEquals(1, toggles)
    }

    @Test
    fun savingWritesTheChangedMarkersAndGoesBack() {
        var saved: Triple<Long, List<Long>, Long>? = null
        var closed = false
        render(
            track = track(),
            onBack = { closed = true },
            onSave = { id, drops, primary -> saved = Triple(id, drops, primary) },
        )

        compose.onNodeWithTag("drop_slider").performSemanticsAction(SemanticsActions.SetProgress) {
            it(65_010f)
        }
        compose.onNodeWithTag("save").performScrollTo().performClick()
        compose.waitUntil(5_000) { saved != null }

        // Der Haupt-Drop wandert mit seinem Marker, die Liste ist sortiert.
        assertEquals(Triple(7L, listOf(12_000L, 65_010L, 120_000L), 65_010L), saved)
        assertTrue(closed)
    }

    @Test
    fun withoutMarkersThereIsNoPreviewButton() {
        render(track = track(dropsMsCsv = "", primaryDropMs = 0))

        compose.onAllNodesWithTag("preview_toggle").assertCountEquals(0)
    }

    @Test
    fun leavingTheEditorStopsThePreview() {
        var started = false
        var stopped = false
        var visible by mutableStateOf(true)
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    if (visible) {
                        RestTrackEditorContent(
                            trackId = 7,
                            onBack = {},
                            loadTrack = { track() },
                            saveDrops = { _, _, _ -> },
                            onStartPreview = { _, _ -> started = true },
                            onStopPreview = { stopped = true },
                        )
                    }
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("waveform").fetchSemanticsNodes().isNotEmpty()
        }
        assertTrue(started)
        assertFalse(stopped)

        compose.runOnIdle { visible = false }
        compose.waitForIdle()

        assertTrue(stopped)
    }

    private fun track(
        durationMs: Long = 185_000,
        dropsMsCsv: String = "65000,120000,12000",
        primaryDropMs: Long = 65_000,
    ): RestTrackEntity = RestTrackEntity(
        id = 7,
        title = "Song",
        fileName = "song.mp3",
        durationMs = durationMs,
        waveform = WaveformCodec.encode(List(Waveform.COLUMN_COUNT) { 1_000 }),
        dropsMsCsv = dropsMsCsv,
        primaryDropMs = primaryDropMs,
        createdAt = 1,
    )

    private fun render(
        track: RestTrackEntity,
        onBack: () -> Unit = {},
        onSave: (Long, List<Long>, Long) -> Unit = { _, _, _ -> },
        onSeekPreview: (Long) -> Unit = {},
        onTogglePreview: () -> Unit = {},
    ) {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    RestTrackEditorContent(
                        trackId = track.id,
                        onBack = onBack,
                        loadTrack = { track },
                        saveDrops = { id, drops, primary -> onSave(id, drops, primary) },
                        onSeekPreview = onSeekPreview,
                        onTogglePreview = onTogglePreview,
                    )
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("waveform").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
