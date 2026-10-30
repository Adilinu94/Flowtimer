package com.flowtimer.app.ui.restmusic

import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.ui.theme.FlowtimerTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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

    private fun render() {
        compose.setContent {
            FlowtimerTheme(isDark = true) {
                Surface {
                    RestMusicLibraryScreen(onBack = {}, onOpenTrack = {})
                }
            }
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
