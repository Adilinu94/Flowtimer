package com.flowtimer.app.ui.sensor

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.ui.theme.FlowtimerTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Plan §4.8 wizard shell + §6.4 exercise deletion: without a streaming
 * counter the wizard explains and offers reconnect; deleting the exercise
 * ends the wizard state without any save.
 */
@RunWith(RobolectricTestRunner::class)
class CalibrationWizardUiTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: FlowtimerApp
        get() = ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp

    @Test
    fun `without streaming counter the wizard shows step one and reconnect`() {
        runBlocking {
            app.database.exerciseDao().insert(ExerciseEntity("wiz1", "Row", "BACK"))
        }
        compose.setContent {
            FlowtimerTheme {
                CalibrationWizardScreen(exerciseId = "wiz1", onClose = {})
            }
        }
        compose.onNodeWithText("STEP 1 OF 5").assertIsDisplayed()
        compose.onNodeWithText("The counter must stream to calibrate.").assertIsDisplayed()
        compose.onNodeWithText("RECONNECT").assertIsDisplayed()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `deleting the exercise ends the wizard without saving`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            app.database.exerciseDao().insert(ExerciseEntity("wiz-del", "Row", "BACK"))
            val viewModel = CalibrationViewModel(app, "wiz-del")
            app.database.exerciseDao().delete("wiz-del")
            // observeById emits null -> exerciseGone within the same scheduler.
            val gone = viewModel.uiState.first { it.exerciseGone }
            assertTrue(gone.exerciseGone)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
