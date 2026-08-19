package com.flowtimer.app.ui.timer

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.ui.components.CountdownRing
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.PresetSelector
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.summary.SummaryScreen
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

@Composable
fun TimerScreen(
    viewModel: TimerViewModel = viewModel(
        factory = TimerViewModelFactory(
            (LocalContext.current.applicationContext as FlowtimerApp).timerEngine,
        ),
    ),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val isOvertime = uiState.phase == TimerPhase.Overtime
    val setInProgress = uiState.setInProgress
    // D-41: while a set is running the ring becomes a full lime ring instead of
    // showing the countdown progress.
    val progress = when {
        setInProgress -> 1f
        isOvertime -> 0f
        else -> uiState.remainingSeconds.toFloat() / maxOf(uiState.selectedPreset, 1).toFloat()
    }
    val displayText = if (isOvertime) {
        "+${formatTime(uiState.overtimeSeconds)}"
    } else {
        formatTime(uiState.remainingSeconds)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        val app = context.applicationContext as FlowtimerApp
        // 06-01: the recorder publishes the finalized row id; the summary only
        // renders once the async FINALIZE has landed (no empty screen).
        val endedSessionId by app.sessionRecorder.lastEndedSessionId.collectAsStateWithLifecycle()
        var showSummary by rememberSaveable { mutableStateOf(false) }
        when {
            showSummary && endedSessionId != null -> endedSessionId?.let { id ->
                SummaryScreen(
                    sessionId = id,
                    onDone = { showSummary = false },
                )
            }

            else -> {
                TimerContent(
                    uiState = uiState,
                    progress = progress,
                    displayText = displayText,
                    onStartSession = viewModel::startSession,
                    onEndSession = {
                        viewModel.endSession()
                        showSummary = true
                    },
                    onStartPauseClick = {
                        if (uiState.phase == TimerPhase.Running) viewModel.pause() else viewModel.start()
                    },
                    onReset = viewModel::reset,
                    onPresetSelected = viewModel::selectPreset,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimerContent(
    uiState: TimerState,
    progress: Float,
    displayText: String,
    onStartSession: () -> Unit,
    onEndSession: () -> Unit,
    onStartPauseClick: () -> Unit,
    onReset: () -> Unit,
    onPresetSelected: (Int) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        // Bento tile 1 — rest presets (already a liquid-glass pill).
        PresetSelector(
            selectedPreset = uiState.selectedPreset,
            onPresetSelected = onPresetSelected,
        )

        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

        // Bento tile 2 — hero: the countdown ring lives in a full-width
        // liquid-glass card and stays the primary focal point.
        GlassSurface(
            shape = FlowtimerRadius.card,
            surfaceAlpha = 0.40f,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(vertical = FlowtimerSpacing.lg),
            ) {
                val timeInteraction = remember { MutableInteractionSource() }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(280.dp)
                        // UAT: the whole circle area starts/pauses on tap and
                        // resets on hold — not just the numerals.
                        .combinedClickable(
                            interactionSource = timeInteraction,
                            indication = null,
                            onClick = onStartPauseClick,
                            onLongClick = onReset,
                        ),
                ) {
                    CountdownRing(
                        progress = progress,
                        // UAT: white track; arc glides blue (lots of time) → lime
                        // (countdown ending). A running set keeps the full lime
                        // ring as its active signal (D-41).
                        foregroundColor = if (uiState.setInProgress) {
                            FlowtimerColors.AccentLime
                        } else {
                            lerp(FlowtimerColors.AccentLime, FlowtimerColors.LightBlue, progress)
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                    // v1.1 UAT: tap feedback without ripple — the numerals flash
                    // in the accent color while pressed, no focus frame.
                    val timePressed by timeInteraction.collectIsPressedAsState()
                    Text(
                        text = displayText,
                        // v1.1: Satoshi Medium numerals, 00:00 format. Overtime
                        // shows "+MM:SS" — one char wider, so it drops to 62sp
                        // to keep the same visual width inside the ring.
                        style = FlowtimerTypography.hero.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = if (uiState.phase == TimerPhase.Overtime) 62.sp else 76.sp,
                            letterSpacing = (-1.5).sp,
                        ),
                        color = if (timePressed) FlowtimerColors.AccentLime else FlowtimerColors.Ink,
                    )
                }

                Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

                // D-41: reserved slot below the ring — "Set läuft" while the
                // phone is put down. The text stays rendered (fixed height) so
                // the tile never shifts; only its alpha fades (motion: subtle
                // enter/exit instead of a hard swap).
                val setStatusAlpha by animateFloatAsState(
                    targetValue = if (uiState.setInProgress) 1f else 0f,
                    animationSpec = tween(durationMillis = 200),
                    label = "set-status-alpha",
                )
                Text(
                    text = stringResource(R.string.set_in_progress),
                    style = FlowtimerTypography.h2,
                    color = FlowtimerColors.Ink,
                    modifier = Modifier.alpha(setStatusAlpha),
                )
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

        // Bento tiles 3+4 — asymmetric stat pair: current set + configured rest.
        Row(
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
            modifier = Modifier.fillMaxWidth(),
        ) {
            StatTile(
                label = stringResource(R.string.timer_stat_set),
                value = uiState.currentSet.toString(),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.timer_stat_rest),
                value = "${uiState.selectedPreset} s",
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

        // Bento tile 5 — the primary action stays a solid lime pill: the one
        // non-glass element so the session CTA remains unmistakable.
        PrimaryButton(
            text = if (uiState.sessionActive) {
                stringResource(R.string.session_end)
            } else {
                stringResource(R.string.session_start)
            },
            onClick = if (uiState.sessionActive) onEndSession else onStartSession,
        )
    }
}

/**
 * One half-width liquid-glass bento tile: a muted micro-label over a large
 * ink value. Keeps the grid readable while the ring remains the hero.
 */
@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.50f,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = FlowtimerSpacing.base),
        ) {
            Text(
                text = label.uppercase(),
                style = FlowtimerTypography.smallLabel,
                color = FlowtimerColors.InkMuted,
            )
            Spacer(modifier = Modifier.height(FlowtimerSpacing.xs))
            // Motion: a soft "pop" (fade + scale 0.9 → 1) when the value
            // changes — e.g. the set counter ticking up after a logged set.
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    (fadeIn(animationSpec = tween(180)) +
                        scaleIn(initialScale = 0.9f, animationSpec = tween(180)))
                        .togetherWith(fadeOut(animationSpec = tween(120)))
                },
                label = "stat-value",
            ) { animatedValue ->
                Text(
                    text = animatedValue,
                    style = FlowtimerTypography.h1,
                    color = FlowtimerColors.Ink,
                )
            }
        }
    }
}

private fun formatTime(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return "%02d:%02d".format(minutes, secs)
}
