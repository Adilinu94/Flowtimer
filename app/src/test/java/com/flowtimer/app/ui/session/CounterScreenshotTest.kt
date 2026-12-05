package com.flowtimer.app.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.sensor.CounterAvailability
import com.flowtimer.app.sensor.RepCounterPhase
import com.flowtimer.app.ui.theme.FlowtimerTheme
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import kotlinx.coroutines.runBlocking
import org.junit.After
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
 * Wave-3 screenshot review captures (plan §11 Welle 3): WORK panel in
 * COUNTING state and the pending card, each in Dark/Light at 100 % and
 * 200 % font scale. PNGs land in `build/test-results/screenshots/` for
 * manual Nothing-contract review; failures here mean the surface could
 * not even render at that scale.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp")
class CounterScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private val harness = SensorSessionHarness()
    private val app: FlowtimerApp
        get() = ApplicationProvider.getApplicationContext<android.content.Context>() as FlowtimerApp

    @Before fun setUp() = harness.setUp()
    @After fun tearDown() = harness.tearDown()

    private fun capture(name: String) {
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File("build/test-results/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    // One setContent per activity: variants are driven by snapshot state.
    private val darkState = androidx.compose.runtime.mutableStateOf(true)
    private val scaleState = androidx.compose.runtime.mutableFloatStateOf(1f)

    private fun themed(content: @Composable () -> Unit) {
        compose.setContent {
            FlowtimerTheme(isDark = darkState.value) {
                CompositionLocalProvider(
                    LocalDensity provides Density(density = 1f, fontScale = scaleState.value),
                ) {
                    // Stage surfaces sit on the black stage room in prod
                    // (AppTab forces the dark stage theme) — capture them
                    // on that ground, not on the test's transparent root.
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (darkState.value) {
                                    com.flowtimer.app.ui.theme.FlowtimerColors.Black
                                } else {
                                    androidx.compose.ui.graphics.Color.White
                                },
                            ),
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
    }

    private fun shot(name: String, isDark: Boolean, fontScale: Float) {
        compose.runOnIdle {
            darkState.value = isDark
            scaleState.value = fontScale
        }
        compose.waitForIdle()
        capture(name)
    }

    private fun countingController(): SessionController {
        runBlocking { app.timerPreferences.saveRepCounterEnabled(true) }
        val controller = harness.controller()
        harness.counter.phase.value = RepCounterPhase.COUNTING
        harness.counter.countedReps.value = 10
        harness.counter.waveform.value = List(60) { (it % 17) / 6f }
        harness.counter.availability.value = CounterAvailability.ACTIVE
        return controller
    }

    @Test
    fun panelCountingDarkLight100And200() {
        val controller = countingController()
        themed {
            RepCounterPanel(controller = controller, exerciseId = "e1", onOpenSettings = {}, onOpenCalibration = {})
        }
        shot("panel-counting-dark-100", isDark = true, fontScale = 1f)
        shot("panel-counting-light-100", isDark = false, fontScale = 1f)
        shot("panel-counting-dark-200", isDark = true, fontScale = 2f)
        shot("panel-counting-light-200", isDark = false, fontScale = 2f)
    }

    @Test
    fun pendingCardDarkLight100And200() {
        val controller = harness.controller()
        harness.driveToPending(controller, count = 8, recountCount = 9)
        themed {
            val proposal by controller.pendingProposal.collectAsStateWithLifecycle()
            proposal?.let { PendingRepProposalCard(it, controller) }
        }
        shot("pending-dark-100", isDark = true, fontScale = 1f)
        shot("pending-light-100", isDark = false, fontScale = 1f)
        shot("pending-dark-200", isDark = true, fontScale = 2f)
        shot("pending-light-200", isDark = false, fontScale = 2f)
    }
}
