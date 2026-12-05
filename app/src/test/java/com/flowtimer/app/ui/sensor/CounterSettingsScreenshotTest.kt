package com.flowtimer.app.ui.sensor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTheme
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/**
 * Wave-3 screenshot review for the non-stage counter surfaces (plan §11):
 * settings section (enabled) and the wizard shell, Dark/Light × 100 %/200 %.
 * PNGs land in `build/test-results/screenshots/` next to the session ones.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class CounterSettingsScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val app: FlowtimerApp
        get() = ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp

    private val darkState = mutableStateOf(true)
    private val scaleState = mutableFloatStateOf(1f)

    @Before
    fun setUp() {
        runBlocking {
            app.timerPreferences.saveRepCounterEnabled(true)
            app.database.exerciseDao().insert(ExerciseEntity("wiz-shot", "Row", "BACK"))
        }
    }

    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/test-results/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    private fun shot(name: String, isDark: Boolean, fontScale: Float) {
        compose.runOnIdle {
            darkState.value = isDark
            scaleState.value = fontScale
        }
        compose.waitForIdle()
        capture(name)
    }

    private fun themed(content: @Composable () -> Unit) {
        compose.setContent {
            FlowtimerTheme(isDark = darkState.value) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = 1f, fontScale = scaleState.value),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.md),
                    ) { content() }
                }
            }
        }
    }

    @Test
    fun settingsSectionDarkLight100And200() {
        themed { RepCounterSettingsSection() }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("Use rep counter").fetchSemanticsNodes().isNotEmpty()
        }
        shot("settings-section-dark-100", isDark = true, fontScale = 1f)
        shot("settings-section-light-100", isDark = false, fontScale = 1f)
        shot("settings-section-dark-200", isDark = true, fontScale = 2f)
        shot("settings-section-light-200", isDark = false, fontScale = 2f)
    }

    /**
     * Device finding 2026-12-05: the review fact rows showed raw "%1$s"
     * placeholders in the labels (strings were full sentences, code used
     * them as plain labels) and long values squeezed the label into a
     * vertical letter column. Guards both: labels render plain, values
     * carry the units, and no placeholder text reaches the screen.
     */
    @Test
    fun reviewFactRowsShowPlainLabelsAndValues() {
        themed {
            Column {
                WizardFactRow(
                    label = stringResource(R.string.calib_known_title),
                    value = "Detected: 5 of 5 repetitions",
                )
                WizardFactRow(
                    label = stringResource(R.string.calib_interval_cv),
                    value = "3 %",
                )
                WizardFactRow(
                    label = stringResource(R.string.calib_threshold_noise),
                    value = "107.0×",
                )
                WizardFactRow(
                    label = stringResource(R.string.calib_axis_quality),
                    value = "90 %",
                )
                WizardFactRow(
                    label = stringResource(R.string.calib_expected_duration),
                    value = "4.07 s",
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Pacing variation").assertIsDisplayed()
        compose.onNodeWithText("90 %").assertIsDisplayed()
        check(
            compose.onAllNodesWithText("%1\$s", substring = true)
                .fetchSemanticsNodes().isEmpty(),
        ) { "raw format placeholder leaked into the review labels" }
        shot("wizard-review-facts-dark-100", isDark = true, fontScale = 1f)
        shot("wizard-review-facts-dark-200", isDark = true, fontScale = 2f)
    }

    @Test
    fun wizardShellDarkLight100And200() {
        themed { CalibrationWizardScreen(exerciseId = "wiz-shot", onClose = {}) }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("STEP 1 OF 5").fetchSemanticsNodes().isNotEmpty()
        }
        shot("wizard-shell-dark-100", isDark = true, fontScale = 1f)
        shot("wizard-shell-light-100", isDark = false, fontScale = 1f)
        shot("wizard-shell-dark-200", isDark = true, fontScale = 2f)
        shot("wizard-shell-light-200", isDark = false, fontScale = 2f)
    }
}
