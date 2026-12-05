package com.flowtimer.app.ui.history

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.data.recording.SessionRecorder
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import com.flowtimer.app.ui.theme.FlowtimerTheme
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §4.7: history shows the counter provenance separately from the
 * phone trigger; MANUAL rows get no extra label.
 */
@RunWith(RobolectricTestRunner::class)
// Tall phone viewport: the default Robolectric display is too short for the
// set rows to compose inside the lazy list.
@org.robolectric.annotation.Config(qualifiers = "w411dp-h891dp")
class RepSourceHistoryUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: FlowtimerApp
        get() = ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp

    @Before
    fun seed() {
        runBlocking {
            val db = app.database
            db.exerciseDao().insert(ExerciseEntity("ex1", "Press", "CHEST"))
            db.sessionDao().insertSession(
                WorkoutSessionEntity(
                    id = "s1",
                    dateMs = 1_700_000_000_000L,
                    endedAt = 1_700_000_600_000L,
                    status = SessionRecorder.STATUS_COMPLETED,
                    name = "Workout",
                    durationSec = 600,
                    totalSets = 4,
                    volumeKg = 0.0,
                    prs = 0,
                ),
            )
            fun set(index: Int, source: String) =
                SessionSetEntity(
                    sessionId = "s1",
                    exerciseId = "ex1",
                    name = "Press",
                    setIndex = index,
                    weightKg = 40.0,
                    reps = 10,
                    restTargetSeconds = 90,
                    restActualSeconds = 95,
                    overtimeSeconds = 0,
                    trigger = "SENSOR",
                    isPr = false,
                    dateMs = 1_700_000_000_000L + index * 100_000L,
                    repSource = source,
                    sensorReps = 11,
                )
            db.sessionDao().insertSet(set(1, "SENSOR"))
            db.sessionDao().insertSet(set(2, "SENSOR_CORRECTED"))
            db.sessionDao().insertSet(set(3, "MANUAL"))
            db.sessionDao().insertSet(set(4, "SENSOR_UNUSABLE"))
            // Seed sanity: the detail query must see exactly these rows.
            val loaded = db.sessionDao().sessionWithSets("s1")
            check(loaded != null) { "seeded session missing" }
            check(loaded.sets.size == 4) { "seeded sets=${loaded.sets.size}" }
            check(loaded.sets[0].repSource == "SENSOR") { "repSource=${loaded.sets[0].repSource}" }
        }
    }

    @Test
    fun provenanceLinesRenderPerSource() {
        compose.setContent {
            FlowtimerTheme {
                SessionDetailScreen(sessionId = "s1", onBack = {})
            }
        }
        // Room flow emits asynchronously; wait for the first provenance line.
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Reps confirmed by counter").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Reps confirmed by counter").assertIsDisplayed()
        compose.onNodeWithText("Reps corrected after counter").performScrollTo().assertIsDisplayed()
        // Last row composes only after scrolling the lazy list further.
        compose.onAllNodes(hasScrollAction()).onFirst().performTouchInput { swipeUp() }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Counter unusable · planned reps").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Counter unusable · planned reps").performScrollTo().assertIsDisplayed()
    }
}
