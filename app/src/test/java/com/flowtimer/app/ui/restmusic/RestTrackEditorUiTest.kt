package com.flowtimer.app.ui.restmusic

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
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
 * suggested. Rendering it for real is the point: a nudge that moves by 9 ms,
 * a clamp that lets a marker go negative, or a save that writes the old list
 * would all pass a compile check.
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
        compose.onNodeWithText("65000 ms · 1:05").assertIsDisplayed()
    }

    @Test
    fun nudgingLaterMovesTheSelectedDropByExactlyTenMilliseconds() {
        render(track())

        compose.onNodeWithTag("nudge_later").performClick()

        compose.onNodeWithText("65010 ms · 1:05").assertIsDisplayed()
    }

    @Test
    fun nudgingEarlierAtTheStartClampsAtZero() {
        render(track(dropsMsCsv = "0,30000", primaryDropMs = 0))
        compose.onNodeWithText("0 ms · 0:00").assertIsDisplayed()

        compose.onNodeWithTag("nudge_earlier").performClick()

        compose.onNodeWithText("0 ms · 0:00").assertIsDisplayed()
    }

    @Test
    fun removingADropReducesTheCount() {
        render(track())

        compose.onNodeWithTag("remove_drop").performClick()

        compose.onNodeWithText("3:05 · 2 drops").assertIsDisplayed()
    }

    @Test
    fun makingTheSelectedDropPrimaryMovesThePrimaryMarker() {
        render(track())
        compose.onNodeWithText("Primary").assertIsDisplayed()

        // Die Waveform ist die Zeitleiste: 120000 ms von 185000 ms.
        compose.onNodeWithTag("waveform").performTouchInput {
            click(Offset(width * (120_000f / 185_000f), height / 2f))
        }

        compose.onNodeWithText("120000 ms · 2:00").assertIsDisplayed()
        assertTrue(compose.onAllNodesWithText("Primary").fetchSemanticsNodes().isEmpty())

        compose.onNodeWithTag("make_primary").performClick()

        compose.onNodeWithText("Primary").assertIsDisplayed()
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

        compose.onNodeWithTag("nudge_later").performClick()
        compose.onNodeWithTag("save").performScrollTo().performClick()
        compose.waitUntil(5_000) { saved != null }

        // Der Haupt-Drop wandert mit seinem Marker, die Liste ist sortiert.
        assertEquals(Triple(7L, listOf(12_000L, 65_010L, 120_000L), 65_010L), saved)
        assertTrue(closed)
    }

    @Test
    fun previewingNeedsAMarker() {
        render(track = track(dropsMsCsv = "", primaryDropMs = 0))

        compose.onNodeWithTag("preview").assertIsNotEnabled()
    }

    @Test
    fun previewingPlaysTheSelectedDropAfterTheFirstNudge() {
        var preview: Pair<Long, Long>? = null
        render(
            track = track(),
            onPreview = { id, dropMs -> preview = id to dropMs },
        )

        compose.onNodeWithTag("preview").assertIsEnabled().performClick()
        assertEquals(7L to 65_000L, preview)

        // Gehoert wird der Marker, der gerade ausgewaehlt ist — nach dem Nudge.
        compose.onNodeWithTag("nudge_later").performClick()
        compose.onNodeWithTag("preview").performClick()
        assertEquals(7L to 65_010L, preview)
    }

    @Test
    fun leavingTheEditorStopsThePreview() {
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
                            onStopPreview = { stopped = true },
                        )
                    }
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("waveform").fetchSemanticsNodes().isNotEmpty()
        }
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
        onPreview: (Long, Long) -> Unit = { _, _ -> },
    ) {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    RestTrackEditorContent(
                        trackId = track.id,
                        onBack = onBack,
                        loadTrack = { track },
                        saveDrops = { id, drops, primary -> onSave(id, drops, primary) },
                        onPreview = onPreview,
                    )
                }
            }
        }
        compose.waitUntil(5_000) {
            compose.onAllNodesWithTag("waveform").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
