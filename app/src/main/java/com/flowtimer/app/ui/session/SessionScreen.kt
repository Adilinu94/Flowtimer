package com.flowtimer.app.ui.session

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.Phase
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.SessionState
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtDur
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.domain.prPace
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.ui.components.AnimatedCountUp
import com.flowtimer.app.ui.components.CountdownRing
import com.flowtimer.app.ui.components.GlassIconButton
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.RollingText
import com.flowtimer.app.ui.components.SetDots
import com.flowtimer.app.ui.components.pressScale
import com.flowtimer.app.ui.components.rememberStageHaptics
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerDuration
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay

private val REST_PRESETS = listOf(60, 120, 180, 280)

// Stage text colors (V2.1 Teil C3) — derived from existing tokens, no new hues.
private val StageTextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = FlowtimerColors.PureWhite
private val StageTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = FlowtimerColors.PureWhite.copy(alpha = 0.64f)
private val StageSurfaceTint: Color
    @Composable
    @ReadOnlyComposable
    get() = FlowtimerColors.PureWhite.copy(alpha = 0.08f)

/**
 * V2.1 session stage (design/V2.1-STAGE-MOTION-REDESIGN.md, Teil E): WORK,
 * REST and DONE share one immersive dark room (`BentoInk`). Phases morph via
 * [AnimatedContent] with the theatrical spring; the set dots travel between
 * phases as a shared element. System bars flip to light icons for the stage
 * and restore the app theme on exit.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SessionScreen(
    exerciseIds: List<String>,
    sessionName: String,
    onExit: () -> Unit,
) {
    val app = LocalView.current.context.applicationContext as FlowtimerApp
    // Key on the ids' content (a stable string) so the controller survives
    // recomposition but is recreated for a different session.
    val key = exerciseIds.joinToString(",")
    val controller = remember(key, sessionName) {
        SessionController(exerciseIds, sessionName, app.database, app.timerEngine, app.timerPreferences, app)
    }
    // Keyed on the controller itself: with DisposableEffect(Unit) a controller
    // replaced by a key change was never disposed — its scope kept collecting
    // engine.state and stayed attached to the app-scoped TimerEngine as a leak.
    DisposableEffect(controller) {
        onDispose { controller.dispose() }
    }

    val sessionState by controller.sessionState.collectAsStateWithLifecycle()
    val engineState by controller.engineState.collectAsStateWithLifecycle()
    val autoMode by controller.autoMode.collectAsStateWithLifecycle()
    val startedAt by controller.startedAt.collectAsStateWithLifecycle()
    val darkMode by app.timerPreferences.darkMode.collectAsStateWithLifecycle(initialValue = true)

    // D-M3: dark system bars while on the stage; restore the app theme on exit.
    val view = LocalView.current
    DisposableEffect(darkMode) {
        val insets = view.context.findActivity()?.window
            ?.let { WindowCompat.getInsetsController(it, view) }
        insets?.isAppearanceLightStatusBars = false
        insets?.isAppearanceLightNavigationBars = false
        onDispose {
            insets?.isAppearanceLightStatusBars = !darkMode
            insets?.isAppearanceLightNavigationBars = !darkMode
        }
    }

    val st = sessionState ?: return // still loading prefill — blank frame

    val reduced = rememberReducedMotion()
    val sensorFlash = remember { Animatable(0f) }
    val sensorFlashColor = FlowtimerColors.AccentLime
    LaunchedEffect(controller) {
        controller.sensorSignals.collect {
            if (reduced) {
                sensorFlash.snapTo(0f)
            } else {
                sensorFlash.snapTo(1f)
                sensorFlash.animateTo(0f, tween(200, easing = LinearEasing))
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                if (sensorFlash.value > 0f) {
                    drawRect(
                        color = sensorFlashColor.copy(alpha = sensorFlash.value * 0.18f),
                    )
                }
        },
    ) {
        SharedTransitionLayout {
            AnimatedContent(
                targetState = st.phase,
                transitionSpec = {
                    if (reduced) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        val dir = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                        (slideInVertically(animationSpec = FlowtimerMotion.theatrical()) { dir * it / 4 } +
                            fadeIn(tween(FlowtimerDuration.FadeIn)))
                            .togetherWith(
                                slideOutVertically(animationSpec = FlowtimerMotion.theatrical()) { -dir * it / 4 } +
                                    fadeOut(tween(FlowtimerDuration.FadeOut)),
                            )
                    }
                },
                label = "session-phase",
            ) { phase ->
                when (phase) {
                    Phase.WORK -> WorkView(st, engineState, autoMode, controller, onExit, this@SharedTransitionLayout, this)
                    Phase.REST -> RestView(st, engineState, controller, onExit, this@SharedTransitionLayout, this)
                    Phase.DONE -> SummaryView(st, startedAt, controller, onExit)
                }
            }
        }
    }
}

/** Next WORK target while resting (D-M4): same exercise +1 set, or next exercise set 1. */
private fun restTarget(st: SessionState): Pair<SessionItem, Int> {
    val cur = st.current
    return if (st.setNum < cur.sets) {
        cur to st.setNum + 1
    } else {
        (st.items.getOrNull(st.idx + 1) ?: cur) to 1
    }
}

/**
 * Spoken form of a countdown value. The visual "2:14" would be read digit by
 * digit; TalkBack needs "2 Minuten 14 Sekunden" (V2.1 Teil G).
 */
@Composable
private fun spokenClock(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return if (minutes > 0) {
        stringResource(R.string.session_time_a11y_min_sec, minutes, secs)
    } else {
        stringResource(R.string.session_time_a11y_sec, secs)
    }
}

// ---------------------------------------------------------------------------
// WORK
// ---------------------------------------------------------------------------

@Composable
private fun WorkView(
    st: SessionState,
    engineState: TimerState,
    autoMode: Boolean,
    controller: SessionController,
    onExit: () -> Unit,
    sharedScope: SharedTransitionScope,
    animScope: AnimatedVisibilityScope,
) {
    val item = st.current
    var editWeight by remember { mutableStateOf(false) }
    var editReps by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowtimerColors.BentoInk)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.base),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = onExit) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.back),
                    tint = StageTextPrimary,
                )
            }
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = FlowtimerTypography.h2,
                    color = StageTextPrimary,
                    maxLines = 1,
                )
                Text(
                    text = item.muscle,
                    style = FlowtimerTypography.caption,
                    color = StageTextSecondary,
                )
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.session_set_counter, st.setNum, item.sets).uppercase(),
                style = FlowtimerTypography.smallLabel,
                color = StageTextSecondary,
                modifier = Modifier.weight(1f),
            )
            with(sharedScope) {
                SetDots(
                    totalSets = item.sets,
                    currentSet = st.setNum,
                    completedSets = st.setNum - 1,
                    modifier = Modifier.sharedElement(
                        rememberSharedContentState(key = "session-setdots"),
                        animatedVisibilityScope = animScope,
                    ),
                )
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))

        AnimatedContent(
            targetState = engineState.setInProgress && autoMode,
            transitionSpec = { fadeIn(tween(FlowtimerDuration.FadeIn)) togetherWith fadeOut(tween(FlowtimerDuration.FadeOut)) },
            label = "work-phase",
        ) { setInProgress ->
            // "Set läuft" only governs Auto-Modus; in manual mode the
            // steppers and the log button stay visible regardless of motion.
            if (setInProgress && autoMode) {
                SetRunningCard()
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md)) {
                    StepperCard(
                        label = stringResource(R.string.session_weight),
                        value = fmtW(st.curW),
                        unit = stringResource(R.string.session_kg),
                        onDecrement = { controller.adjustWeight(-1) },
                        onIncrement = { controller.adjustWeight(1) },
                        onTap = { editWeight = true },
                    )
                    StepperCard(
                        label = stringResource(R.string.session_reps),
                        value = st.curR.toString(),
                        unit = stringResource(R.string.session_reps_unit),
                        onDecrement = { controller.adjustReps(-1) },
                        onIncrement = { controller.adjustReps(1) },
                        onTap = { editReps = true },
                    )

                    AnimatedVisibility(
                        visible = prPace(st),
                        enter = slideInVertically(animationSpec = FlowtimerMotion.expressive()) { it } +
                            fadeIn(tween(FlowtimerDuration.FadeIn)),
                        exit = fadeOut(tween(FlowtimerDuration.FadeOut)),
                    ) {
                        PrBadge(weightKg = st.curW)
                    }

                    PrimaryButton(
                        text = stringResource(R.string.session_log_set),
                        onClick = controller::logSet,
                    )
                }
            }
        }

        if (autoMode && !engineState.setInProgress) {
            ArmedIndicator()
        }
    }

    // Tap-to-edit dialogs (weight = decimal, reps = integer).
    if (editWeight) {
        NumberInputDialog(
            title = stringResource(R.string.session_weight),
            initial = fmtW(st.curW),
            keyboardType = KeyboardType.Decimal,
            onConfirm = { text -> text.toDoubleOrNull()?.let { controller.setWeight(it) } },
            onDismiss = { editWeight = false },
            onDone = { editWeight = false },
        )
    }
    if (editReps) {
        NumberInputDialog(
            title = stringResource(R.string.session_reps),
            initial = st.curR.toString(),
            keyboardType = KeyboardType.Number,
            onConfirm = { text -> text.toIntOrNull()?.let { controller.setReps(it) } },
            onDismiss = { editReps = false },
            onDone = { editReps = false },
        )
    }
}

/**
 * Auto-Modus idle state: instead of the former static card, a breathing ring
 * signals that the system is alive and watching for the pick-up.
 */
@Composable
private fun SetRunningCard() {
    val reduced = rememberReducedMotion()
    // Derived, not a state written during composition: the previous version did
    // `var ringScale by remember { mutableStateOf(1f) }` and then assigned to it
    // inside the composable body, which is a write-during-composition (and boxed
    // the Float on every frame).
    val breath = rememberInfiniteTransition(label = "set-breath")
    val breathScale by breath.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "set-breath-scale",
    )
    val ringScale = if (reduced) 1f else breathScale
    GlassSurface(
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.10f,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = FlowtimerSpacing.xxl),
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        scaleX = ringScale
                        scaleY = ringScale
                    }
                    .border(2.dp, FlowtimerColors.PureWhite.copy(alpha = 0.30f), CircleShape),
            )
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Text(
                text = stringResource(R.string.set_in_progress),
                style = FlowtimerTypography.h2,
                color = StageTextPrimary,
            )
        }
    }
}

/** Persistent low-noise proof that the session is armed and watching. */
@Composable
private fun ArmedIndicator() {
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "armed-indicator")
    val alpha by transition.animateFloat(
        initialValue = 0.40f,
        targetValue = 0.60f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "armed-indicator-alpha",
    )
    val dotAlpha = if (reduced) 0.50f else alpha

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = FlowtimerSpacing.xxl, bottom = FlowtimerSpacing.sm),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(FlowtimerColors.AccentLime.copy(alpha = dotAlpha), CircleShape),
        )
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        Column {
            Text(
                text = stringResource(R.string.session_sensor_ready),
                style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
                color = StageTextPrimary,
            )
            Text(
                text = stringResource(R.string.session_sensor_watch),
                style = FlowtimerTypography.smallLabel,
                color = StageTextSecondary,
            )
        }
    }
}

@Composable
private fun StepperCard(
    label: String,
    value: String,
    unit: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onTap: () -> Unit,
) {
    GlassSurface(
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.10f,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label.uppercase(),
                    style = FlowtimerTypography.smallLabel,
                    color = StageTextSecondary,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.clickable(onClick = onTap),
                ) {
                    RollingText(
                        text = value,
                        style = FlowtimerTypography.h1,
                        color = StageTextPrimary,
                    )
                    Spacer(Modifier.width(FlowtimerSpacing.xs))
                    Text(
                        text = unit,
                        style = FlowtimerTypography.caption,
                        color = StageTextSecondary,
                        modifier = Modifier.padding(bottom = FlowtimerSpacing.xs),
                    )
                }
            }
            RoundStepButton("−", onDecrement)
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            RoundStepButton("+", onIncrement)
        }
    }
}

@Composable
private fun RoundStepButton(label: String, onClick: () -> Unit) {
    val haptics = rememberStageHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .pressScale(interaction)
            .background(FlowtimerColors.PureWhite.copy(alpha = 0.12f), FlowtimerRadius.pill)
            .clickable(interactionSource = interaction, indication = null) {
                haptics.select()
                onClick()
            },
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.h2,
            color = StageTextPrimary,
        )
    }
}

@Composable
private fun PrBadge(weightKg: Double) {
    Text(
        text = stringResource(R.string.session_pr_live, fmtW(weightKg)),
        style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
        color = FlowtimerColors.Ink,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(FlowtimerColors.AccentLime, FlowtimerRadius.pill)
            .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.sm),
    )
}

// ---------------------------------------------------------------------------
// REST
// ---------------------------------------------------------------------------

@Composable
private fun RestView(
    st: SessionState,
    engineState: TimerState,
    controller: SessionController,
    onExit: () -> Unit,
    sharedScope: SharedTransitionScope,
    animScope: AnimatedVisibilityScope,
) {
    val haptics = rememberStageHaptics()
    val reduced = rememberReducedMotion()
    val isOvertime = engineState.phase == TimerPhase.Overtime
    val remaining = engineState.remainingSeconds
    val progress = if (isOvertime) 0f else remaining.toFloat() / maxOf(st.restTotal, 1).toFloat()

    // Countdown punctuation: one light tick per second over the final three.
    LaunchedEffect(remaining, isOvertime) {
        if (!isOvertime && remaining in 1..3) haptics.select()
    }

    // Final-ten urgency: the numerals breathe once per second (soft scale pop).
    val pulse = remember { Animatable(1f) }
    LaunchedEffect(remaining, isOvertime) {
        if (!isOvertime && remaining in 1..10 && !reduced) {
            pulse.snapTo(1.03f)
            pulse.animateTo(1f, FlowtimerMotion.press())
        }
    }

    // Overtime track pulse (edge state — usually a single frame before the
    // controller advances, but the stage stays correct if it lingers).
    var trackColor = FlowtimerColors.PureWhite.copy(alpha = 0.12f)
    if (isOvertime && !reduced) {
        val transition = rememberInfiniteTransition(label = "overtime-track")
        val alpha by transition.animateFloat(
            initialValue = 0.10f,
            targetValue = 0.20f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 600, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "overtime-track-alpha",
        )
        trackColor = FlowtimerColors.PureWhite.copy(alpha = alpha)
    }

    val (targetItem, targetSet) = restTarget(st)
    val targetLabel = targetItem.name.uppercase() +
        " · " +
        stringResource(R.string.session_set_counter, targetSet, targetItem.sets).uppercase()
    // The dots describe the exercise we are resting TOWARDS. Same exercise:
    // the sets already logged. Next exercise: none yet — the previous code
    // showed st.current.sets here, so switching exercises briefly rendered a
    // fully completed strip for an untouched exercise.
    val targetCompleted = if (targetItem.id == st.current.id) st.setNum else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowtimerColors.BentoInk)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.base),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onExit) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.back),
                    tint = StageTextPrimary,
                )
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.xl))

        Text(
            text = targetLabel,
            style = FlowtimerTypography.smallLabel.copy(letterSpacing = 2.sp),
            color = StageTextSecondary,
            maxLines = 1,
        )

        Spacer(Modifier.height(FlowtimerSpacing.xl))

        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(296.dp)) {
            CountdownRing(
                progress = progress,
                strokeWidth = 12.dp,
                foregroundColor = lerp(FlowtimerColors.AccentLime, FlowtimerColors.LightBlue, progress),
                backgroundColor = trackColor,
                modifier = Modifier.fillMaxSize(),
            )
            RollingText(
                text = if (isOvertime) {
                    "+" + fmtClock(engineState.overtimeSeconds)
                } else {
                    fmtClock(remaining)
                },
                a11yText = if (isOvertime) {
                    stringResource(
                        R.string.session_time_a11y_over,
                        spokenClock(engineState.overtimeSeconds),
                    )
                } else {
                    spokenClock(remaining)
                },
                // Overtime runs one char wider — it drops a step to keep the
                // same visual width inside the ring.
                style = FlowtimerTypography.hero.copy(
                    fontWeight = FontWeight.Medium,
                    fontSize = if (isOvertime) 72.sp else 84.sp,
                    letterSpacing = (-1.5).sp,
                ),
                color = if (isOvertime) FlowtimerColors.AccentLime else StageTextPrimary,
                modifier = Modifier.graphicsLayer {
                    scaleX = pulse.value
                    scaleY = pulse.value
                },
            )
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))

        Text(
            text = stringResource(if (isOvertime) R.string.session_phase_over else R.string.session_phase_rest)
                .uppercase(),
            style = FlowtimerTypography.smallLabel.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            color = if (isOvertime) FlowtimerColors.AccentLime else StageTextSecondary,
            modifier = Modifier
                .background(
                    FlowtimerColors.PureWhite.copy(alpha = 0.10f),
                    FlowtimerRadius.pill,
                )
                .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.xs),
        )

        Spacer(Modifier.height(FlowtimerSpacing.lg))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            GlassIconButton(
                iconRes = R.drawable.ic_minus,
                contentDescription = stringResource(R.string.session_nudge_minus),
                size = 52.dp,
                onClick = { controller.nudgeRest(-15) },
            )
            GlassIconButton(
                iconRes = R.drawable.ic_skip,
                contentDescription = stringResource(R.string.session_skip_rest),
                size = 68.dp,
                primary = true,
                onClick = controller::skipRest,
            )
            GlassIconButton(
                iconRes = R.drawable.ic_add,
                contentDescription = stringResource(R.string.session_nudge_plus),
                size = 52.dp,
                onClick = { controller.nudgeRest(30) },
            )
        }

        Spacer(Modifier.height(FlowtimerSpacing.lg))

        with(sharedScope) {
            SetDots(
                // The dots belong to the exercise being rested towards, not to
                // the one just finished — those differ on an exercise switch.
                totalSets = targetItem.sets,
                currentSet = targetSet,
                completedSets = targetCompleted,
                modifier = Modifier.sharedElement(
                    rememberSharedContentState(key = "session-setdots"),
                    animatedVisibilityScope = animScope,
                ),
            )
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))

        RestPresetRow(
            selected = st.restTotal,
            onSelect = controller::selectRest,
            onExtend = {
                val next = REST_PRESETS.firstOrNull { it > remaining } ?: (remaining + 60)
                controller.selectRest(next)
            },
        )
    }
}

@Composable
private fun RestPresetRow(
    selected: Int,
    onSelect: (Int) -> Unit,
    onExtend: () -> Unit,
) {
    val haptics = rememberStageHaptics()
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        REST_PRESETS.forEach { preset ->
            val isSelected = preset == selected
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .height(40.dp)
                    .background(
                        if (isSelected) FlowtimerColors.AccentLime else StageSurfaceTint,
                        FlowtimerRadius.pill,
                    )
                    .clickable {
                        haptics.select()
                        onSelect(preset)
                    }
                    .padding(horizontal = 14.dp),
            ) {
                Text(
                    text = fmtClock(preset),
                    style = FlowtimerTypography.caption,
                    color = if (isSelected) FlowtimerColors.Ink else StageTextPrimary,
                )
            }
        }
        // "+" — snap the current countdown up to the next preset.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .background(StageSurfaceTint, FlowtimerRadius.pill)
                .clickable {
                    haptics.select()
                    onExtend()
                },
        ) {
            Text(
                text = "+",
                style = FlowtimerTypography.caption.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                color = StageTextPrimary,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// DONE / Finish
// ---------------------------------------------------------------------------

@Composable
private fun SummaryView(
    st: SessionState,
    startedAtMs: Long?,
    controller: SessionController,
    onExit: () -> Unit,
) {
    val haptics = rememberStageHaptics()
    val reduced = rememberReducedMotion()
    val headlines = stringArrayResource(R.array.session_done_headlines)
    val headline = remember { headlines.random() }
    val durationSec = remember(startedAtMs) {
        ((System.currentTimeMillis() - (startedAtMs ?: System.currentTimeMillis())) / 1000L).toInt()
    }

    LaunchedEffect(st.newPRs) {
        if (st.newPRs.isNotEmpty() && !reduced) haptics.milestone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowtimerColors.BentoInk)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            FlowtimerColors.AccentLime.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                    ),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = headline,
                    style = FlowtimerTypography.h1,
                    color = StageTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
                Text(
                    text = stringResource(R.string.session_done_subtitle, controller.sessionName, st.completedSets),
                    style = FlowtimerTypography.body,
                    color = StageTextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))

        Row(
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
            modifier = Modifier.fillMaxWidth(),
        ) {
            StaggeredAppear(index = 0, modifier = Modifier.weight(1f)) {
                StatMiniCard(label = stringResource(R.string.summary_sets)) {
                    AnimatedCountUp(
                        value = st.completedSets,
                        style = FlowtimerTypography.h2.copy(fontSize = 28.sp),
                        color = StageTextPrimary,
                    )
                }
            }
            StaggeredAppear(index = 1, modifier = Modifier.weight(1f)) {
                StatMiniCard(label = stringResource(R.string.session_volume)) {
                    AnimatedCountUp(
                        value = st.volumeKg.toFloat(),
                        style = FlowtimerTypography.h2.copy(fontSize = 28.sp),
                        color = StageTextPrimary,
                        format = { fmtVol(it.toDouble()) },
                    )
                }
            }
            StaggeredAppear(index = 2, modifier = Modifier.weight(1f)) {
                StatMiniCard(label = stringResource(R.string.summary_duration)) {
                    AnimatedCountUp(
                        value = durationSec,
                        style = FlowtimerTypography.h2.copy(fontSize = 28.sp),
                        color = StageTextPrimary,
                        format = { fmtDur(it) },
                    )
                }
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.lg))

        st.newPRs.forEachIndexed { index, pr ->
            PRCard(pr = pr, index = index)
            Spacer(Modifier.height(FlowtimerSpacing.sm))
        }

        Spacer(Modifier.height(FlowtimerSpacing.xl))

        // Secondary action: quiet ghost pill, one hierarchy below the CTA.
        val ghostInteraction = remember { MutableInteractionSource() }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .pressScale(ghostInteraction)
                .border(1.dp, FlowtimerColors.PureWhite.copy(alpha = 0.30f), FlowtimerRadius.pill)
                .clickable(interactionSource = ghostInteraction, indication = null) {
                    haptics.confirm()
                    controller.addSet()
                }
                .padding(vertical = FlowtimerSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.session_add_set),
                style = FlowtimerTypography.caption,
                color = StageTextPrimary,
            )
        }

        Spacer(Modifier.height(FlowtimerSpacing.sm))

        PrimaryButton(
            text = stringResource(R.string.summary_done),
            onClick = {
                controller.finish()
                onExit()
            },
        )
    }
}

/** Fade + 12 dp rise, one stagger step (60 ms) behind the previous element. */
@Composable
private fun StaggeredAppear(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val reduced = rememberReducedMotion()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!reduced) delay(index * 60L)
        shown = true
    }
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(FlowtimerDuration.FadeIn),
        label = "stagger-alpha",
    )
    val rise by animateFloatAsState(
        targetValue = if (shown) 0f else 24f,
        animationSpec = FlowtimerMotion.smooth(),
        label = "stagger-rise",
    )
    Box(
        modifier = modifier.graphicsLayer {
            this.alpha = alpha
            translationY = rise
        },
    ) {
        content()
    }
}

@Composable
private fun StatMiniCard(label: String, value: @Composable () -> Unit) {
    GlassSurface(
        shape = FlowtimerRadius.card,
        surfaceAlpha = 0.10f,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = FlowtimerSpacing.base),
        ) {
            value()
            Spacer(Modifier.height(FlowtimerSpacing.xs))
            Text(
                text = label.uppercase(),
                style = FlowtimerTypography.smallLabel,
                color = StageTextSecondary,
            )
        }
    }
}

@Composable
private fun PRCard(pr: com.flowtimer.app.domain.PrItem, index: Int) {
    val reduced = rememberReducedMotion()
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!reduced) delay(index * 80L)
        shown = true
    }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.85f,
        animationSpec = if (reduced) tween(0) else FlowtimerMotion.expressive(),
        label = "pr-scale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(FlowtimerDuration.FadeIn),
        label = "pr-alpha",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .background(FlowtimerColors.AccentLime, FlowtimerRadius.card)
            .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.md),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_award),
            contentDescription = null,
            tint = FlowtimerColors.Ink,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.session_pr_card_label).uppercase(),
                style = FlowtimerTypography.smallLabel,
                color = FlowtimerColors.Ink.copy(alpha = 0.70f),
            )
            Text(
                text = pr.name,
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.Ink,
                maxLines = 1,
            )
        }
        Text(
            text = pr.value,
            style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
            color = FlowtimerColors.Ink,
        )
    }
}

// ---------------------------------------------------------------------------
// Dialogs (unchanged behavior, kept from the Phase 13 screen)
// ---------------------------------------------------------------------------

@Composable
private fun NumberInputDialog(
    title: String,
    initial: String,
    keyboardType: KeyboardType,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = FlowtimerColors.InkMuted,
        unfocusedBorderColor = FlowtimerColors.InkMuted,
        focusedLabelColor = FlowtimerColors.InkMuted,
        unfocusedLabelColor = FlowtimerColors.InkMuted,
        cursorColor = FlowtimerColors.InkMuted,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(text)
                    onDone()
                },
                enabled = text.isNotBlank(),
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.Ink),
            ) { Text(stringResource(R.string.dialog_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.InkMuted),
            ) { Text(stringResource(R.string.exercise_create_cancel)) }
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
