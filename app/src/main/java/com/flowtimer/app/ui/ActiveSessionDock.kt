package com.flowtimer.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.R
import com.flowtimer.app.domain.Phase
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.rememberStageHaptics
import com.flowtimer.app.ui.session.SessionController
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.theme.rememberReducedMotion

/**
 * V4 §3.2 — the state that did not exist before: *session running, stage
 * closed*. Without it, leaving the stage was the same as ending the workout, so
 * "let me quickly check the history" cost the training session.
 *
 * Deliberately reads as one line of information and two decisions: where the
 * workout stands, and whether to go back or end it. Ending asks first, because
 * it is the one irreversible action in the shell.
 */
@Composable
fun ActiveSessionDock(
    controller: SessionController,
    onResume: () -> Unit,
    onEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val session by controller.sessionState.collectAsStateWithLifecycle()
    val engineState by controller.engineState.collectAsStateWithLifecycle()
    val pendingProposal by controller.pendingProposal.collectAsStateWithLifecycle()
    val haptics = rememberStageHaptics()
    var confirmEnd by remember { mutableStateOf(false) }

    val st = session ?: return

    // The dock has to say something true about three different situations:
    // working (armed), resting (countdown) and paused. The old shell had no
    // vocabulary for any of them. A pending counter proposal outranks all
    // of them (plan §4.6): the set exists but is not saved yet.
    val status = when {
        pendingProposal != null -> stringResource(R.string.rep_dock_pending_status)
        st.phase == Phase.DONE -> stringResource(R.string.dock_finished)
        engineState.phase == TimerPhase.Paused ->
            stringResource(R.string.dock_paused, fmtClock(engineState.remainingSeconds))

        st.phase == Phase.REST ->
            stringResource(R.string.dock_resting, fmtClock(engineState.remainingSeconds))

        else -> stringResource(R.string.dock_working)
    }

    val name = st.current.name
    val counter = stringResource(R.string.session_set_counter, st.setNum, st.current.sets)
    val a11y = stringResource(R.string.dock_a11y, name, counter, status)

    val resumeInteraction = remember { MutableInteractionSource() }
    val endInteraction = remember { MutableInteractionSource() }

    GlassSurface(
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.38f,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.sm),
        ) {
            PulsingDot()
            Spacer(Modifier.width(FlowtimerSpacing.sm))

            Column(
                modifier = Modifier
                    .weight(1f)
                    // One TalkBack stop for the whole block: the three texts are
                    // one sentence in a screen reader's ear.
                    .clearAndSetSemantics { contentDescription = a11y },
            ) {
                Text(
                    text = name,
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = "$counter · $status",
                    // Countdown/status line: mono by the numbers rule (the
                    // divider-row treatment follows in Phase 20).
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.TextSecondary,
                    maxLines = 1,
                    // The line was hard-clipped mid-word ("Bereit für …") when
                    // the status was longer than the column; an ellipsis is
                    // the honest version of that cut.
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.width(FlowtimerSpacing.sm))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(56.dp)
                    .background(FlowtimerColors.TextDisplay, FlowtimerRadius.pill)
                    .clickable(interactionSource = resumeInteraction, indication = null) {
                        haptics.confirm()
                        onResume()
                    },
            ) {
                Text(
                    text = stringResource(
                        if (pendingProposal != null) R.string.rep_dock_check_short else R.string.dock_resume_short,
                    ).uppercase(),
                    style = FlowtimerTypography.action,
                    color = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                )
            }

            Spacer(Modifier.width(FlowtimerSpacing.xs))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(FlowtimerSize.touchTarget)
                    .border(
                        width = 1.dp,
                        color = FlowtimerColors.TextSecondary.copy(alpha = 0.4f),
                        shape = FlowtimerRadius.pill,
                    )
                    .clickable(interactionSource = endInteraction, indication = null) {
                        haptics.select()
                        confirmEnd = true
                    },
            ) {
                Text(
                    text = stringResource(R.string.dock_end_short).uppercase(),
                    style = FlowtimerTypography.label,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }
    }

    if (confirmEnd) {
        if (pendingProposal != null) {
            // Plan §4.6: ending with an unsaved counted set needs its own
            // choice — check it, discard it deliberately, or abort ending.
            AlertDialog(
                onDismissRequest = { confirmEnd = false },
                title = { Text(stringResource(R.string.rep_pending_end_title)) },
                text = { Text(stringResource(R.string.rep_pending_end_text)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmEnd = false
                            onResume()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextPrimary),
                    ) { Text(stringResource(R.string.rep_dock_check_short).uppercase(), style = FlowtimerTypography.action) }
                },
                dismissButton = {
                    Row {
                        TextButton(
                            onClick = { confirmEnd = false },
                            colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextSecondary),
                        ) { Text(stringResource(R.string.exercise_create_cancel).uppercase(), style = FlowtimerTypography.action) }
                        TextButton(
                            onClick = {
                                confirmEnd = false
                                controller.discardPending()
                                onEnd()
                            },
                            colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.InterruptRed),
                        ) { Text(stringResource(R.string.rep_pending_discard_end).uppercase(), style = FlowtimerTypography.action) }
                    }
                },
            )
        } else {
            AlertDialog(
                onDismissRequest = { confirmEnd = false },
                title = { Text(stringResource(R.string.dock_end_confirm_title)) },
                text = { Text(stringResource(R.string.dock_end_confirm_text, name)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            confirmEnd = false
                            onEnd()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextPrimary),
                    ) { Text(stringResource(R.string.dock_end).uppercase(), style = FlowtimerTypography.action) }
                },
                dismissButton = {
                    TextButton(
                        onClick = { confirmEnd = false },
                        colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextSecondary),
                    ) { Text(stringResource(R.string.exercise_create_cancel).uppercase(), style = FlowtimerTypography.action) }
                },
            )
        }
    }
}

/** The system-is-alive marker: one white dot, breathing (still when reduced motion is on). */
@Composable
private fun PulsingDot() {
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "dock-dot")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "dock-dot-scale",
    )
    val scale = if (reduced) 1f else pulse
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(16.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(FlowtimerColors.TextDisplay.copy(alpha = 0.25f), CircleShape),
        )
        Box(
            modifier = Modifier
                .size((8 * scale).dp)
                .background(FlowtimerColors.TextDisplay, CircleShape),
        )
    }
}
