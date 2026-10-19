package com.flowtimer.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.R
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.MinSetDurationSelector
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.SensitivitySelector
import com.flowtimer.app.ui.components.SetDots
import com.flowtimer.app.ui.components.muscleLabel
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.Doto
import com.flowtimer.app.ui.theme.DarkFlowtimerColors
import com.flowtimer.app.ui.theme.LightFlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTheme
import com.flowtimer.app.ui.theme.FlowtimerTypography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The first Compose UI tests this app has ever had (V4 §2.8).
 *
 * Two things are checked, and both are the kind that only fail on a real layout
 * pass — a review of the source cannot catch either:
 *
 * 1. **The theme × font-scale matrix renders at all.** Light/dark × 100 %/200 %
 *    is four layouts no one looks at manually. 200 % is where fixed-size rings
 *    and dense rows used to clip the text they were built around.
 * 2. **The 48 dp touch-target floor actually holds.** Several of these controls
 *    draw a 40 dp pill; whether the *hit area* is 48 dp depends on
 *    `minimumInteractiveComponentSize()` / `defaultMinSize()` surviving future
 *    edits, and a silent regression here is invisible until someone mis-taps.
 *
 * Robolectric instead of an emulator, so this runs in the same `test` task as
 * everything else rather than in a job nobody starts.
 */
@RunWith(RobolectricTestRunner::class)
class ComponentGalleryUiTest {

    @get:Rule
    val compose = createComposeRule()

    /** A screen's worth of the shared components, in one scrollable column. */
    private fun renderGallery(isDark: Boolean, fontScale: Float) {
        compose.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(base.density, fontScale),
            ) {
                FlowtimerTheme(isDark = isDark) {
                    Surface(color = FlowtimerColors.Background) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(FlowtimerSpacing.md),
                            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
                        ) {
                            PrimaryButton(text = "Satz loggen", onClick = {})
                            GhostButton(text = "Workout wiederholen", onClick = {})
                            SensitivitySelector(selected = 0, onSelect = {})
                            MinSetDurationSelector(selectedSeconds = 0, onSelect = {})
                            SetDots(totalSets = 4, currentSet = 2, completedSets = 1)
                            // One known key and one unknown value: the unknown
                            // one must survive as-is instead of blanking out.
                            Text(muscleLabel("CHEST"))
                            Text(muscleLabel("SOMETHING_ELSE"))
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `the dark theme renders the whole gallery at the default font scale`() {
        renderGallery(isDark = true, fontScale = 1f)
        assertGalleryIsOnScreen()
    }

    @Test
    fun `the light theme renders the whole gallery at the default font scale`() {
        renderGallery(isDark = false, fontScale = 1f)
        assertGalleryIsOnScreen()
    }

    @Test
    fun `the dark theme renders the whole gallery at 200 percent font scale`() {
        renderGallery(isDark = true, fontScale = 2f)
        assertGalleryIsOnScreen()
    }

    @Test
    fun `the light theme renders the whole gallery at 200 percent font scale`() {
        renderGallery(isDark = false, fontScale = 2f)
        assertGalleryIsOnScreen()
    }

    /**
     * Auto-Modus off is the setting that turns the sensor into a hint, so the
     * manual button beside it is the only way to log a set — it must never be
     * the control that got smaller to save space.
     */
    @Test
    fun `every shared control keeps a 48 dp touch target`() {
        renderGallery(isDark = true, fontScale = 1f)

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val floor = FlowtimerSize.touchTarget

        compose.onNode(hasText("SATZ LOGGEN") and hasClickAction())
            .assertHeightIsAtLeast(floor)
        compose.onNode(hasText("WORKOUT WIEDERHOLEN") and hasClickAction())
            .assertHeightIsAtLeast(floor)
        compose.onNode(hasText(context.getString(R.string.sensitivity_low).uppercase()) and hasClickAction())
            .assertHeightIsAtLeast(floor)
        compose.onNode(
            hasText(context.getString(R.string.settings_min_set_duration_off).uppercase()) and hasClickAction(),
        ).assertHeightIsAtLeast(floor)
    }

    /**
     * The muscle column stores stable keys since v6 and the label is resolved at
     * render time (V4 §2.4). Two ways this can go wrong, both user-visible: the
     * raw key leaks into the UI (the migration did not run, or the label was
     * never wired), and an unrecognised value renders as a blank cell instead of
     * staying readable.
     */
    @Test
    fun `a known muscle key is translated while an unknown one passes through`() {
        renderGallery(isDark = true, fontScale = 1f)

        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val translated = context.getString(R.string.muscle_chest)
        assertNotEquals("the key must not be its own label", "CHEST", translated)

        compose.onNodeWithText(translated).assertIsDisplayed()
        compose.onNodeWithText("SOMETHING_ELSE").assertIsDisplayed()
        // The raw key is what the user must never see.
        compose.onAllNodesWithText("CHEST").assertCountEquals(0)
    }

    /**
     * The 48 dp floor is set in exactly one place, so a change to it changes
     * every control that relies on it — including the two selectors whose hit
     * area is deliberately larger than the 40 dp pill they draw.
     */
    @Test
    fun `the touch target floor is the documented 48 dp`() {
        assertEquals(48.dp, FlowtimerSize.touchTarget)
    }

    @Test
    fun `dark primary and selected text stays black on the white signal`() {
        assertSignalText(isDark = true)
    }

    @Test
    fun `light primary and selected text stays legible on the dark signal`() {
        assertSignalText(isDark = false)
    }

    private fun assertSignalText(isDark: Boolean) {
        renderGallery(isDark = isDark, fontScale = 1f)
        val scheme = if (isDark) DarkFlowtimerColors else LightFlowtimerColors
        val expected = if (isDark) scheme.Black else scheme.OnPrimary
        assertNotEquals(scheme.TextDisplay, expected)
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        listOf(
            "SATZ LOGGEN",
            context.getString(R.string.sensitivity_low).uppercase(),
            context.getString(R.string.settings_min_set_duration_off).uppercase(),
        ).forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(text, useUnmergedTree = true)
                .performScrollTo()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertEquals(1, layouts.size)
            assertEquals(expected, layouts.single().layoutInput.style.color)
        }
    }

    @Test
    @OptIn(ExperimentalTextApi::class)
    fun `Doto pins Medium and SemiBold axes independently of the file default`() {
        val fonts = (Doto as FontListFontFamily).fonts.map { it as ResourceFont }
        assertEquals(listOf(FontWeight.Medium, FontWeight.SemiBold), fonts.map { it.weight })
        assertEquals(listOf(R.font.doto_variable, R.font.doto_variable), fonts.map { it.resId })
        assertEquals(FontVariation.Settings(FontVariation.weight(500)), fonts[0].variationSettings)
        assertEquals(FontVariation.Settings(FontVariation.weight(600)), fonts[1].variationSettings)
    }

    @Test
    fun `implicit Material text roles use Nothing typography in dark mode`() {
        assertMaterialTypography(isDark = true)
    }

    @Test
    fun `implicit Material text roles use Nothing typography in light mode`() {
        assertMaterialTypography(isDark = false)
    }

    private fun assertMaterialTypography(isDark: Boolean) {
        compose.setContent {
            FlowtimerTheme(isDark = isDark) {
                val typography = MaterialTheme.typography
                assertEquals(FlowtimerTypography.displayXl, typography.displayLarge)
                assertEquals(FlowtimerTypography.displayLg, typography.displayMedium)
                assertEquals(FlowtimerTypography.displayMd, typography.displaySmall)
                assertEquals(FlowtimerTypography.heading, typography.headlineLarge)
                assertEquals(FlowtimerTypography.heading, typography.headlineMedium)
                assertEquals(FlowtimerTypography.heading, typography.headlineSmall)
                assertEquals(FlowtimerTypography.heading, typography.titleLarge)
                assertEquals(FlowtimerTypography.subheading, typography.titleMedium)
                assertEquals(FlowtimerTypography.bodyStrong, typography.titleSmall)
                assertEquals(FlowtimerTypography.body, typography.bodyLarge)
                assertEquals(FlowtimerTypography.body, typography.bodyMedium)
                assertEquals(FlowtimerTypography.bodySm, typography.bodySmall)
                assertEquals(FlowtimerTypography.action, typography.labelLarge)
                assertEquals(FlowtimerTypography.label, typography.labelMedium)
                assertEquals(FlowtimerTypography.label, typography.labelSmall)
            }
        }
        compose.waitForIdle()
    }

    private fun assertGalleryIsOnScreen() {
        // `waitForIdle` is implicit in the assertions; the point is that the
        // whole tree composed and laid out without throwing.
        compose.onNodeWithText("SATZ LOGGEN").assertIsDisplayed()
        compose.onNodeWithText("WORKOUT WIEDERHOLEN").assertIsDisplayed()
    }
}
