package com.flowtimer.app.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * Minimum set duration picker (V4 §2.3).
 *
 * The engine has honoured `minSetDurationSec` since v1 — `MotionDetector`
 * drops any pick-up that happens sooner than this after a put-down — but there
 * was no control anywhere in the UI, so the value could only ever be its
 * default of 0. It is the one knob that trades "detection is eager" against
 * "detection fires on a false positive", which makes it the first thing a
 * support conversation needs.
 *
 * Options are discrete on purpose: a slider would suggest precision that the
 * underlying accelerometer heuristic does not have. 0 = off (the historical
 * behaviour, and the default).
 */
@Composable
fun MinSetDurationSelector(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(0, 2, 3, 5, 8, 10)

    Row(
        horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        modifier = modifier
            // Six 48 dp targets need ~330 dp: on a compact phone the row
            // scrolls instead of shrinking the targets below the a11y floor.
            .horizontalScroll(rememberScrollState()),
    ) {
        options.forEach { seconds ->
            MinDurationPill(
                seconds = seconds,
                selected = selectedSeconds == seconds,
                onClick = { onSelect(seconds) },
            )
        }
    }
}

@Composable
private fun MinDurationPill(
    seconds: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val label = if (seconds == 0) {
        stringResource(R.string.settings_min_set_duration_off)
    } else {
        stringResource(R.string.settings_min_set_duration_seconds, seconds)
    }
    val state = if (seconds == 0) {
        stringResource(R.string.settings_toggle_off)
    } else {
        pluralStringResource(R.plurals.settings_min_set_duration_state, seconds, seconds)
    }
    val isSelected = selected

    Button(
        onClick = onClick,
        shape = FlowtimerRadius.pill,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) FlowtimerColors.TextDisplay else FlowtimerColors.SurfaceRaised,
            contentColor = if (isSelected) {
                if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
            } else FlowtimerColors.TextSecondary,
        ),
        contentPadding = PaddingValues(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.sm),
        modifier = Modifier
            .defaultMinSize(minHeight = FlowtimerSize.touchTarget)
            .height(FlowtimerSize.touchTarget)
            .semantics {
                role = Role.RadioButton
                this.selected = isSelected
                // "0 s" reads as a duration; the meaning is "off".
                stateDescription = state
            },
    ) {
        Text(text = label.uppercase(), style = FlowtimerTypography.action)
    }
}
