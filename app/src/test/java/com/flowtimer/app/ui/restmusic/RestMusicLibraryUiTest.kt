package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.ui.theme.FlowtimerTheme
import com.flowtimer.audio.AnalysisLimits
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.util.concurrent.atomic.AtomicReference

/**
 * The library screen is the only place Phase 22 becomes visible. A compile
 * check says nothing about whether an empty library offers a way in or whether
 * a row's delete asks before it deletes, so both are rendered for real —
 * Robolectric with the real app, database and repository, no mocks.
 */
@RunWith(RobolectricTestRunner::class)
class RestMusicLibraryUiTest {

    @get:Rule
    val compose = createComposeRule()

    private val app: FlowtimerApp = ApplicationProvider.getApplicationContext()

    @Test
    fun anEmptyLibraryOffersTheImport() {
        render()

        compose.onNodeWithText("No songs yet").assertIsDisplayed()
        compose.onNodeWithText("IMPORT SONG").assertIsDisplayed()
    }

    @Test
    fun importFailureTextNamesTheLimit() {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    Column {
                        Text(importFailureText(AnalysisLimits.TOO_LONG))
                        Text(importFailureText(AnalysisLimits.TOO_SHORT))
                        Text(importFailureText(null))
                    }
                }
            }
        }

        compose.onNodeWithText("Too long — at most 12 min").assertIsDisplayed()
        compose.onNodeWithText("Too short — at least 25 s").assertIsDisplayed()
        compose.onNodeWithText("Import failed. The file was not added.").assertIsDisplayed()
    }

    @Test
    fun aTrackIsListedAsUnanalysedAndDeleteAsksFirst() {
        insertTrack("Bankdruecken Beat")
        render()

        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Bankdruecken Beat").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Not analysed yet · 3:05").assertIsDisplayed()

        compose.onNodeWithContentDescription("Remove").performClick()
        compose.onNodeWithText("Remove song?").assertIsDisplayed()
    }

    @Test
    fun afixedSongIsMarkedAndSwitchesTheMode() {
        // One long-lived collector instead of polling: DataStore reads the file
        // once and then emits from memory, so the assertion never races the
        // pending write for the same file.
        val seen = AtomicReference<RestMusicMode?>(null)
        val watcher = CoroutineScope(Dispatchers.IO).launch {
            app.restMusicSettings.mode.collect { seen.set(it) }
        }
        try {
            insertAnalysedTrack("Bass Drop")
            render()

            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("Bass Drop").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithContentDescription("Set as fixed song").performClick()

            // Two writes in a row: the marker only proves the first one.
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText("ACTIVE").fetchSemanticsNodes().isNotEmpty()
            }
            compose.waitUntil(5_000) { seen.get() == RestMusicMode.FIXED }
        } finally {
            watcher.cancel()
        }
        assertEquals(RestMusicMode.FIXED, seen.get())
    }

    private fun render() {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    RestMusicLibraryScreen(onBack = {}, onOpenTrack = {})
                }
            }
        }
    }

    private fun insertAnalysedTrack(title: String) {
        runBlocking(Dispatchers.IO) {
            app.database.restTrackDao().insert(
                RestTrackEntity(
                    title = title,
                    fileName = "ui-test-fixed.mp3",
                    durationMs = 185_000,
                    waveform = ByteArray(0),
                    dropsMsCsv = "65000",
                    primaryDropMs = 65_000,
                    analysisVersion = RestTrackEntity.ANALYSIS_CURRENT,
                    createdAt = 2,
                ),
            )
        }
    }

    private fun insertTrack(title: String) {
        runBlocking(Dispatchers.IO) {
            app.database.restTrackDao().insert(
                RestTrackEntity(
                    title = title,
                    fileName = "ui-test.mp3",
                    durationMs = 185_000,
                    waveform = ByteArray(0),
                    dropsMsCsv = "",
                    primaryDropMs = 0,
                    createdAt = 1,
                ),
            )
        }
    }
}
