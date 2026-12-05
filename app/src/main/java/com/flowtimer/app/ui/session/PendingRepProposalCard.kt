package com.flowtimer.app.ui.session

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.sensor.RepConfirmationOrigin
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.RollingText
import com.flowtimer.app.ui.components.rememberStageHaptics
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.sensor.domain.SetRecount
import java.util.Locale

private data class PendingOption(
    val label: String,
    val reps: Int,
    val origin: RepConfirmationOrigin,
)

/**
 * Pending confirmation card (plan §4.4/§4.5). Selection only pre-fills the
 * confirmed number; saving happens exclusively via
 * `SessionController.confirmPending` — the card never writes events itself.
 */
@Composable
fun PendingRepProposalCard(
    proposal: PendingRepProposal,
    controller: SessionController,
    modifier: Modifier = Modifier,
) {
    val haptics = rememberStageHaptics()
    var editReps by remember(proposal.set.setToken) { mutableStateOf(false) }
    val result = proposal.result
    val unusable = proposal.ready && (result == null || !result.usable)

    val options =
        buildList {
            if (proposal.userEdited) {
                add(PendingOption(stringResource(R.string.rep_pending_your_entry), proposal.confirmedReps, RepConfirmationOrigin.MANUAL_ENTRY))
            }
            if (result != null && result.usable) {
                add(PendingOption(stringResource(R.string.rep_pending_live), result.countedReps, RepConfirmationOrigin.LIVE_ACCEPTED))
            }
            val recount = result?.recount
            if (recount != null && recount.confidence == SetRecount.Confidence.HIGH && recount.isSuggestion && recount.count > 0) {
                add(PendingOption(stringResource(R.string.rep_pending_recount), recount.count, RepConfirmationOrigin.RECOUNT_ACCEPTED))
            }
            if (unusable) {
                add(PendingOption(stringResource(R.string.rep_pending_planned), proposal.plannedReps, RepConfirmationOrigin.PLANNED_FALLBACK))
            }
        }

    GlassSurface(
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.10f,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.md),
            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        ) {
            Text(
                text = stringResource(R.string.rep_pending_title).uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
            )
            Text(
                text = proposal.exerciseName,
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
            )
            if (proposal.finalSet) {
                Text(
                    text = stringResource(R.string.rep_pending_last_hint),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.session_reps).uppercase(),
                    style = FlowtimerTypography.label,
                    color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                    modifier = Modifier.weight(1f),
                )
                RoundStepButton("−", onClick = { controller.editPendingReps(proposal.confirmedReps - 1) })
                Spacer(Modifier.width(FlowtimerSpacing.sm))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.clickable { editReps = true },
                ) {
                    RollingText(
                        text = proposal.confirmedReps.toString(),
                        a11yText = pluralStringResource(
                            R.plurals.rep_counter_a11y_counted,
                            proposal.confirmedReps,
                            proposal.confirmedReps,
                        ),
                        style = FlowtimerTypography.counterValue,
                        color = FlowtimerColors.TextDisplay,
                    )
                }
                Spacer(Modifier.width(FlowtimerSpacing.sm))
                RoundStepButton("+", onClick = { controller.editPendingReps(proposal.confirmedReps + 1) })
            }

            if (!proposal.ready) {
                Text(
                    text = stringResource(R.string.rep_pending_evaluating),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                )
            } else if (unusable) {
                Text(
                    text = stringResource(R.string.rep_pending_unusable),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextDisplay,
                )
            }

            options.forEach { option ->
                val selected = proposal.origin == option.origin && proposal.confirmedReps == option.reps
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .minimumInteractiveComponentSize()
                        .background(
                            if (selected) FlowtimerColors.TextDisplay else FlowtimerColors.TextDisplay.copy(alpha = 0.10f),
                            FlowtimerRadius.pill,
                        )
                        .then(if (selected) Modifier else Modifier.border(1.dp, FlowtimerColors.Border, FlowtimerRadius.pill))
                        .clickable {
                            haptics.select()
                            controller.choosePending(option.origin, proposal.set.setToken)
                        }
                        .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.sm)
                        .semantics { role = Role.RadioButton },
                ) {
                    Text(
                        text = "${option.label}: ${option.reps}",
                        style = FlowtimerTypography.action,
                        // Token pairing (screenshot review): the selected pill
                        // surface is TextDisplay, so its text must be the
                        // theme's on-color for that surface — hard-coded
                        // Black disappears on the light TextDisplay.
                        color =
                            if (selected) {
                                if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
                            } else {
                                FlowtimerColors.TextDisplay
                            },
                    )
                }
            }

            val diagnostics = result?.diagnostics
            if (diagnostics != null && (diagnostics.largeGapCount > 0 || diagnostics.totalRejections > 0)) {
                Text(
                    text =
                        pluralStringResource(R.plurals.rep_counter_diag_gaps, diagnostics.largeGapCount, diagnostics.largeGapCount) +
                            " · " +
                            stringResource(
                                R.string.rep_counter_diag_rate,
                                String.format(Locale.US, "%.1f", diagnostics.measuredSampleRateHz),
                            ),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextDisplay.copy(alpha = 0.64f),
                )
            }

            PrimaryButton(
                text = stringResource(R.string.rep_pending_save),
                onClick = {
                    haptics.confirm()
                    controller.confirmPending(proposal.set.setToken)
                },
                enabled = proposal.ready,
            )
            if (unusable) {
                GhostButton(
                    text = stringResource(R.string.rep_pending_save_planned),
                    onClick = {
                        haptics.confirm()
                        controller.choosePending(RepConfirmationOrigin.PLANNED_FALLBACK, proposal.set.setToken)
                        controller.confirmPending(proposal.set.setToken)
                    },
                    enabled = proposal.ready,
                )
            }
        }
    }

    if (editReps) {
        NumberInputDialog(
            title = stringResource(R.string.session_reps),
            initial = proposal.confirmedReps.toString(),
            keyboardType = KeyboardType.Number,
            onConfirm = { text -> text.toIntOrNull()?.let { controller.editPendingReps(it) } },
            onDismiss = { editReps = false },
            onDone = { editReps = false },
        )
    }
}
