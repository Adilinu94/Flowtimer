package com.flowtimer.app.ui.session

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.RestTrigger
import com.flowtimer.app.domain.Phase
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.SessionState
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.domain.fmtDur
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.domain.prPace
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.restmusic.RestMusicSettings
import com.flowtimer.app.restmusic.isPlayable
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.ui.components.AnimatedCountUp
import com.flowtimer.app.ui.components.CountdownRing
import com.flowtimer.app.ui.components.GlassIconButton
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.RollingText
import com.flowtimer.app.ui.components.muscleLabel
import com.flowtimer.app.ui.components.SetDots
import com.flowtimer.app.ui.components.pressScale
import com.flowtimer.app.ui.components.rememberStageHaptics
import com.flowtimer.app.ui.components.weightRepsText
import com.flowtimer.app.ui.restmusic.RestMusicCard
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerDuration
import com.flowtimer.app.ui.theme.FlowtimerMotion
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.theme.rememberReducedMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The rest lengths the stage offers. 90 s is in here because it is the
 * default (`TimerState.selectedPreset`) and the per-exercise memory default
 * — without it the row could never mark the rest that is actually running.
 */
internal val REST_PRESETS = listOf(60, 90, 120, 180, 280)

/**
 * How far the countdown ring may grow with the user's font scale. A 200 %
 * setting asks for a 592 dp ring, which no compact phone can show; the ring
 * grows up to this factor and is then clamped to the available width. The
 * digits are sized from the ring, so they never outgrow it.
 */
private const val RING_FONT_SCALE_CAP = 1.35f

/** Digit-to-ring ratio at 100 %: 84 sp digits inside a 296 dp ring. */
private const val DIGIT_RING_RATIO = 84f / 296f
private const val DIGIT_RING_RATIO_OVERTIME = 72f / 296f

// Stage text colors (V2.1 Teil C3) — derived from existing tokens, no new hues.
private val StageTextPrimary: Color
    @Composable
    @ReadOnlyComposable
    get() = FlowtimerColors.TextDisplay
private val StageTextSecondary: Color
    @Composable
    @ReadOnlyComposable
    get() = FlowtimerColors.TextDisplay.copy(alpha = 0.64f)
private val StageSurfaceTint: Color
    @Composable
    @ReadOnlyComposable
    get() = FlowtimerColors.TextDisplay.copy(alpha = 0.08f)

/**
 * V2.1 session stage (design/V2.1-STAGE-MOTION-REDESIGN.md, Teil E): WORK,
 * REST and DONE share one immersive dark room (Black). Phases morph via
 * [AnimatedContent] with the theatrical spring; the set dots travel between
 * phases as a shared element. System bars flip to light icons for the stage
 * and restore the app theme on exit.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SessionScreen(
    controller: SessionController,
    onMinimize: () -> Unit,
    onFinish: () -> Unit,
    onOpenRestMusic: () -> Unit,
    onOpenCounterSettings: () -> Unit = {},
    onOpenCalibration: (String) -> Unit = {},
) {
    val app = LocalView.current.context.applicationContext as FlowtimerApp
    // The controller is owned by SessionViewModel (activity-scoped): it is
    // built once per session and survives configuration changes. Previously it
    // was `remember`ed here, so every rotation disposed the running session
    // (dispose() -> finish() -> COMPLETED) and immediately started a new one
    // while the app-scoped engine kept detecting motion for the old one.
    val sessionState by controller.sessionState.collectAsStateWithLifecycle()
    val engineState by controller.engineState.collectAsStateWithLifecycle()
    val autoMode by controller.autoMode.collectAsStateWithLifecycle()
    val restTrigger by controller.restTrigger.collectAsStateWithLifecycle()
    val sessionStartedElapsed by controller.sessionStartedElapsed.collectAsStateWithLifecycle()
    // V4 §3.1: the failure state existed in the engine but had no UI. It is the
    // difference between "silently unreliable" and "visibly limited".
    val anchorFailed by controller.backgroundAnchorFailed.collectAsStateWithLifecycle()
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

    // V4 §2.7: this used to be `?: return` — a black frame in exactly the moment
    // a workout starts. The stage now paints its own dark room immediately and
    // says what it is doing, so the transition into the session never shows an
    // empty screen.
    val st = sessionState
    if (st == null) {
        StageLoading()
        return
    }

    val reduced = rememberReducedMotion()
    val sensorFlash = remember { Animatable(0f) }
    val sensorFlashColor = FlowtimerColors.TextDisplay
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
                    Phase.WORK -> WorkView(
                        st = st,
                        engineState = engineState,
                        autoMode = autoMode,
                        restTrigger = restTrigger,
                        anchorFailed = anchorFailed,
                        controller = controller,
                        onMinimize = onMinimize,
                        onOpenCounterSettings = onOpenCounterSettings,
                        onOpenCalibration = onOpenCalibration,
                        sharedScope = this@SharedTransitionLayout,
                        animScope = this,
                    )

                    Phase.REST -> RestView(
                        st = st,
                        engineState = engineState,
                        controller = controller,
                        onMinimize = onMinimize,
                        onOpenRestMusic = onOpenRestMusic,
                        sharedScope = this@SharedTransitionLayout,
                        animScope = this,
                    )
                    Phase.DONE -> SummaryView(st, sessionStartedElapsed, controller, onFinish)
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
    // Each numeral is pluralised on its own, so a one-minute remainder is
    // announced as "1 Minute", not "1 Minuten".
    val secondsPart = pluralStringResource(R.plurals.session_time_a11y_sec, secs, secs)
    return if (minutes > 0) {
        stringResource(
            R.string.session_time_a11y_min_sec,
            pluralStringResource(R.plurals.session_time_minutes, minutes, minutes),
            secondsPart,
        )
    } else {
        secondsPart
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
    restTrigger: RestTrigger,
    anchorFailed: Boolean,
    controller: SessionController,
    onMinimize: () -> Unit,
    onOpenCounterSettings: () -> Unit = {},
    onOpenCalibration: (String) -> Unit = {},
    sharedScope: SharedTransitionScope,
    animScope: AnimatedVisibilityScope,
) {
    val item = st.current
    var editWeight by remember { mutableStateOf(false) }
    var editReps by remember { mutableStateOf(false) }

    // V4 §3.1: scrollable content and the pinned trust zone are separate boxes
    // now. The armed indicator used to be the LAST element of the scrolling
    // column, so on any short screen the one element that is supposed to create
    // trust was the one you had to scroll for.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowtimerColors.Black),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.md)
                // Room for the pinned zone so the last control can still be
                // reached on a small screen.
                .padding(bottom = 104.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onMinimize) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back),
                        contentDescription = stringResource(R.string.back),
                        tint = StageTextPrimary,
                    )
                }
                Spacer(Modifier.width(FlowtimerSpacing.sm))
                Text(
                    text = muscleLabel(item.muscle),
                    style = FlowtimerTypography.caption,
                    color = StageTextSecondary,
                    maxLines = 1,
                )
            }

            Spacer(Modifier.height(FlowtimerSpacing.md))

            // The distance tier of the stage (V4 §3.1, V3 §5 "WORK"): the
            // exercise and the set counter at stat scale, so the screen answers
            // "which set am I in?" from a metre away. The steppers stay — the
            // plan's "no buttons" reading would have removed the only way to
            // correct a weight mid-set — but they are no longer what the screen
            // is *about*.
            Text(
                text = item.name,
                // TODO-NOTHING-19: non-hero h1 (exercise name) — Phase 19 assigns Grotesk.
                style = FlowtimerTypography.displayLg,
                color = StageTextPrimary,
                maxLines = 2,
            )

            Spacer(Modifier.height(FlowtimerSpacing.sm))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.session_set_counter, st.setNum, item.sets).uppercase(),
                    // TODO-NOTHING-19: non-hero h1 (set counter) — Phase 19 assigns Grotesk.
                    style = FlowtimerTypography.displayMd,
                    color = StageTextPrimary,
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

            // Rep counter (plan §4.3): slim line without chip, full card
            // otherwise; renders nothing while the feature is off.
            RepCounterPanel(
                controller = controller,
                exerciseId = item.id,
                onOpenSettings = onOpenCounterSettings,
                onOpenCalibration = onOpenCalibration,
            )

            Spacer(Modifier.height(FlowtimerSpacing.lg))

            // The "Set läuft" card hides the value entry — exactly wrong for
            // the first set of an exercise: no rest preceded it, and the
            // history prefill is a guess until the user confirms it. Set 1
            // therefore always shows the steppers + log button. MANUAL mode
            // never arms the sensors, so the card can never appear there.
            val sensorDriven = autoMode && restTrigger != RestTrigger.MANUAL
            val counterPhase by controller.repCounterView.phase.collectAsStateWithLifecycle()
            val counterCounting = counterPhase == com.flowtimer.app.sensor.RepCounterPhase.COUNTING
            AnimatedContent(
                // 0 = steppers/log, 1 = generic "set running", 2 = counter
                // live (plan §4.3: the counter card replaces SetRunningCard).
                targetState = when {
                    counterCounting -> 2
                    engineState.setInProgress && sensorDriven && st.setNum > 1 -> 1
                    else -> 0
                },
                transitionSpec = { fadeIn(tween(FlowtimerDuration.FadeIn)) togetherWith fadeOut(tween(FlowtimerDuration.FadeOut)) },
                label = "work-phase",
            ) { workZone ->
                if (workZone == 2) {
                    // The counter panel above carries the live state; the
                    // zone stays empty instead of showing two run cards.
                    Spacer(Modifier.height(1.dp))
                } else if (workZone == 1) {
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
        }

        // Pinned trust zone: always visible, never scrolled away.
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(FlowtimerColors.Black)
                .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.sm),
        ) {
            if (anchorFailed) AnchorWarning()
            // No armed indicator in MANUAL mode: nothing is watching, the log
            // button alone drives the cycle — claiming otherwise would lie.
            if (autoMode && restTrigger != RestTrigger.MANUAL && !engineState.setInProgress) ArmedIndicator()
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
                    .border(2.dp, FlowtimerColors.TextDisplay.copy(alpha = 0.30f), CircleShape),
            )
            Spacer(Modifier.width(FlowtimerSpacing.sm))
            Text(
                text = stringResource(R.string.set_in_progress),
                style = FlowtimerTypography.heading,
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
        modifier = Modifier.fillMaxWidth().padding(vertical = FlowtimerSpacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(FlowtimerColors.TextDisplay.copy(alpha = dotAlpha), CircleShape),
        )
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        Column {
            Text(
                text = stringResource(R.string.session_sensor_ready),
                style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
                color = StageTextPrimary,
            )
            Text(
                text = stringResource(R.string.session_sensor_watch).uppercase(),
                style = FlowtimerTypography.label,
                color = StageTextSecondary,
            )
        }
    }
}

/**
 * V4 §3.1: the engine already knew when the foreground service could not be
 * anchored, but nothing told the user. In that state the pick-up detection is
 * only reliable while the app is open, which is exactly the kind of limitation
 * that must be visible instead of guessed at.
 */
@Composable
private fun AnchorWarning() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = FlowtimerSpacing.xs),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .background(StageTextPrimary, CircleShape),
        )
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.session_anchor_warning).uppercase(),
            style = FlowtimerTypography.label.copy(fontWeight = FontWeight.Bold),
            color = StageTextPrimary,
        )
    }
}

/**
 * V4 §2.7: the stage's own loading state. It is not a spinner on a white page —
 * it is the same dark room the session will appear in, so starting a workout
 * never flashes an empty screen at the user.
 */
@Composable
private fun StageLoading() {
    val reduced = rememberReducedMotion()
    val transition = rememberInfiniteTransition(label = "stage-loading")
    val pulse by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "stage-loading-alpha",
    )
    val alpha = if (reduced) 0.55f else pulse
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowtimerColors.Black),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(FlowtimerSize.stageRing),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = FlowtimerSize.strokeRing,
                        color = FlowtimerColors.TextDisplay.copy(alpha = 0.06f),
                        shape = CircleShape,
                    ),
            )
            Text(
                text = "0:00",
                style = FlowtimerTypography.displayXl.copy(fontWeight = FontWeight.Medium),
                color = FlowtimerColors.TextDisplay.copy(alpha = alpha),
            )
        }
        Spacer(Modifier.height(FlowtimerSpacing.lg))
        Text(
            text = stringResource(R.string.session_loading).uppercase(),
            style = FlowtimerTypography.label.copy(fontWeight = FontWeight.Bold, letterSpacing = 1.sp),
            color = StageTextSecondary,
        )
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
                .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.md),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label.uppercase(),
                    style = FlowtimerTypography.label,
                    color = StageTextSecondary,
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.clickable(onClick = onTap),
                ) {
                    RollingText(
                        text = value,
                        // TODO-NOTHING-19: non-hero h1 (stepper value) — Phase 19 assigns Grotesk.
                        style = FlowtimerTypography.displayMd,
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
internal fun RoundStepButton(label: String, onClick: () -> Unit) {
    val haptics = rememberStageHaptics()
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(48.dp)
            .pressScale(interaction)
            .background(FlowtimerColors.TextDisplay.copy(alpha = 0.12f), FlowtimerRadius.pill)
            .clickable(interactionSource = interaction, indication = null) {
                haptics.select()
                onClick()
            },
    ) {
        Text(
            text = label,
            style = FlowtimerTypography.heading,
            color = StageTextPrimary,
        )
    }
}

@Composable
private fun PrBadge(weightKg: Double) {
    Text(
        text = stringResource(R.string.session_pr_live, fmtW(weightKg)).uppercase(),
        style = FlowtimerTypography.action,
        // Inverted Nothing pill: white surface, black text (was lime fill).
        color = FlowtimerColors.Black,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .background(FlowtimerColors.TextDisplay, FlowtimerRadius.pill)
            .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.sm),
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
    onMinimize: () -> Unit,
    onOpenRestMusic: () -> Unit,
    sharedScope: SharedTransitionScope,
    animScope: AnimatedVisibilityScope,
) {
    val app = LocalView.current.context.applicationContext as FlowtimerApp
    val restMusicState by app.restMusicOrchestrator.uiState.collectAsStateWithLifecycle()
    val restMusicMode by app.restMusicSettings.mode.collectAsStateWithLifecycle(
        initialValue = RestMusicMode.OFF,
    )
    val restMusicTrackId by app.restMusicSettings.trackId.collectAsStateWithLifecycle(
        initialValue = RestMusicSettings.NO_TRACK,
    )
    // remember is mandatory: without the key every recomposition would
    // subscribe a fresh Room flow.
    val restTracks by remember(app.restTrackRepository) {
        app.restTrackRepository.observeAll()
    }.collectAsStateWithLifecycle(emptyList())
    val fixedTrackTitle = restTracks
        .firstOrNull { it.id == restMusicTrackId && it.isPlayable() }
        ?.title
    val restMusicScope = rememberCoroutineScope()
    val pendingProposal by controller.pendingProposal.collectAsStateWithLifecycle()

    val haptics = rememberStageHaptics()
    val reduced = rememberReducedMotion()
    val isOvertime = engineState.phase == TimerPhase.Overtime
    val isPaused = engineState.phase == TimerPhase.Paused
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
    val progressColor = if (isOvertime) FlowtimerColors.InterruptRed else FlowtimerColors.TextDisplay
    var trackColor = if (isOvertime) progressColor.copy(alpha = 0.12f) else FlowtimerColors.Border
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
        trackColor = progressColor.copy(alpha = alpha)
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
            .background(FlowtimerColors.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onMinimize) {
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
            style = FlowtimerTypography.label.copy(letterSpacing = 2.sp),
            color = StageTextSecondary,
            maxLines = 1,
        )

        Spacer(Modifier.height(FlowtimerSpacing.xl))

        // The ring was a fixed 296 dp box around fixed 84 sp digits: at the
        // 200 % font scale the number needs roughly 400 dp of width and was
        // clipped by the ring. The ring now follows the font scale (capped) and
        // never exceeds the available width, and the digits are derived from
        // the ring instead of the other way round.
        BoxWithConstraints(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth(),
        ) {
            val fontScale = LocalDensity.current.fontScale
            val ringSize = min(
                FlowtimerSize.stageRing * fontScale.coerceIn(1f, RING_FONT_SCALE_CAP),
                maxWidth,
            )
            // Plan §4.4: with a pending proposal the ring shrinks so the
            // confirmation card and transport stay reachable without scroll.
            val cappedRingSize = if (pendingProposal != null) min(ringSize, 200.dp) else ringSize
            val density = LocalDensity.current
            val digitSize = with(density) {
                (ringSize * if (isOvertime) DIGIT_RING_RATIO_OVERTIME else DIGIT_RING_RATIO).toSp()
            }
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(cappedRingSize)) {
                CountdownRing(
                    progress = progress,
                    strokeWidth = FlowtimerSize.strokeRing,
                    // White on Border normally; overtime also colors the
                    // remaining track red when the shrinking arc reaches zero.
                    foregroundColor = progressColor,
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
                    // Overtime runs one char wider — it drops a step to keep
                    // the same visual width inside the ring. The size is
                    // ring-relative (see DIGIT_RING_RATIO), so the number can
                    // never overflow the ring the way the fixed 84 sp did at
                    // large font scales.
                    style = FlowtimerTypography.displayXl.copy(
                        fontWeight = FontWeight.Medium,
                        fontSize = digitSize,
                        letterSpacing = (-1.5).sp,
                    ),
                    // Phase 17 overtime rule: numerals go InterruptRed (72 sp
                    // hero clears the large-scale floor), normal stays white.
                    color = if (isOvertime) FlowtimerColors.InterruptRed else StageTextPrimary,
                    modifier = Modifier.graphicsLayer {
                        scaleX = pulse.value
                        scaleY = pulse.value
                    },
                )
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))

        val phaseLabel = when {
            isOvertime -> R.string.session_phase_over
            isPaused -> R.string.session_phase_paused
            else -> R.string.session_phase_rest
        }
        Text(
            text = stringResource(phaseLabel).uppercase(),
            style = if (isOvertime) FlowtimerTypography.action else FlowtimerTypography.label,
            // Overtime red, paused secondary, rest secondary (Nothing interrupt rule).
            color = if (isOvertime) {
                FlowtimerColors.InterruptRed
            } else {
                StageTextSecondary
            },
            modifier = Modifier
                .background(
                    FlowtimerColors.TextDisplay.copy(alpha = 0.10f),
                    FlowtimerRadius.pill,
                )
                .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.xs),
        )

        Spacer(Modifier.height(FlowtimerSpacing.lg))

        // Pending rep confirmation (plan §4.4): below the phase pill, above
        // transport — visible right after pick-up without hiding countdown.
        pendingProposal?.let { proposal ->
            PendingRepProposalCard(proposal = proposal, controller = controller)
            Spacer(Modifier.height(FlowtimerSpacing.md))
        }

        // V4 §2.2: pause/resume next to the rest controls. Until now the only
        // way to freeze a countdown was a notification action — the wrong place
        // for "the phone just rang".
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            GlassIconButton(
                iconRes = if (isPaused) R.drawable.ic_play else R.drawable.ic_pause,
                contentDescription = stringResource(
                    if (isPaused) R.string.session_resume else R.string.session_pause,
                ),
                size = FlowtimerSize.transportSecondary,
                onClick = { if (isPaused) controller.resumeRest() else controller.pauseRest() },
            )
            GlassIconButton(
                iconRes = R.drawable.ic_minus,
                contentDescription = stringResource(R.string.session_nudge_minus),
                size = FlowtimerSize.transportSecondary,
                // Plan §4.4: nudge/presets are locked during pending (pause,
                // resume and skip stay available).
                modifier = Modifier.alpha(if (pendingProposal != null) 0.38f else 1f),
                onClick = { if (pendingProposal == null) controller.nudgeRest(-15) },
            )
            GlassIconButton(
                iconRes = R.drawable.ic_skip,
                contentDescription = stringResource(R.string.session_skip_rest),
                size = FlowtimerSize.transportPrimary,
                primary = true,
                onClick = controller::skipRest,
            )
            GlassIconButton(
                iconRes = R.drawable.ic_add,
                contentDescription = stringResource(R.string.session_nudge_plus),
                size = FlowtimerSize.transportSecondary,
                modifier = Modifier.alpha(if (pendingProposal != null) 0.38f else 1f),
                onClick = { if (pendingProposal == null) controller.nudgeRest(30) },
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

        RestMusicCard(
            state = restMusicState,
            mode = restMusicMode,
            fixedTrackTitle = fixedTrackTitle,
            onOpenLibrary = onOpenRestMusic,
            onSelectMode = { mode ->
                restMusicScope.launch { app.restMusicSettings.saveMode(mode) }
            },
        )

        Spacer(Modifier.height(FlowtimerSpacing.md))

        RestPresetRow(
            selected = st.restTotal,
            onSelect = controller::selectRest,
            onExtend = {
                val next = REST_PRESETS.firstOrNull { it > remaining } ?: (remaining + 60)
                controller.selectRest(next)
            },
            enabled = pendingProposal == null,
        )
    }
}

@Composable
private fun RestPresetRow(
    selected: Int,
    onSelect: (Int) -> Unit,
    onExtend: () -> Unit,
    enabled: Boolean = true,
) {
    val haptics = rememberStageHaptics()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.alpha(if (enabled) 1f else 0.38f),
    ) {
        // The presets scroll: the default rest is 90 s, and it has to be in
        // the list, otherwise the row can never mark the rest that is
        // actually running while the notification announces "Set 1 · 90 s".
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .horizontalScroll(rememberScrollState()),
            // 8 dp minimum gap between targets (Material touch guidance) — the
            // row used 6 dp and mis-taps between neighbouring presets followed.
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            REST_PRESETS.forEach { preset ->
                val isSelected = preset == selected
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .height(FlowtimerSize.pillHeight)
                        // Visual stays at the pill height (the row is dense on
                        // purpose), the hit area is raised to the 48 dp
                        // accessibility floor.
                        .minimumInteractiveComponentSize()
                        .background(
                            // Selected preset: inverted Nothing look — white
                            // surface, black text (replaces the old lime fill).
                            if (isSelected) FlowtimerColors.TextDisplay else StageSurfaceTint,
                            FlowtimerRadius.pill,
                        )
                        .clickable(enabled = enabled) {
                            haptics.select()
                            onSelect(preset)
                        }
                        .padding(horizontal = 14.dp),
                ) {
                    Text(
                        text = fmtClock(preset),
                        style = FlowtimerTypography.action,
                        color = if (isSelected) FlowtimerColors.Black else StageTextPrimary,
                    )
                }
            }
        }
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        // "+" — snap the current countdown up to the next preset.
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(FlowtimerSize.touchTarget)
                .background(StageSurfaceTint, FlowtimerRadius.pill)
                .clickable(enabled = enabled) {
                    haptics.select()
                    onExtend()
                },
        ) {
            Text(
                text = "+",
                style = FlowtimerTypography.bodyStrong.copy(fontSize = 18.sp),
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
    startedElapsedMs: Long?,
    controller: SessionController,
    onFinish: () -> Unit,
) {
    val haptics = rememberStageHaptics()
    val reduced = rememberReducedMotion()
    val pendingProposal by controller.pendingProposal.collectAsStateWithLifecycle()
    val headlines = stringArrayResource(R.array.session_done_headlines)
    val headline = remember { headlines.random() }
    // Monotonic, like every other in-session duration: a DST switch or a clock
    // sync used to be able to turn a 40-minute workout into a negative or
    // 8-hour one on the finish screen.
    val durationSec = remember(startedElapsedMs) {
        val now = SystemClock.elapsedRealtime()
        ((now - (startedElapsedMs ?: now)) / 1000L).toInt()
    }

    LaunchedEffect(st.newPRs) {
        if (st.newPRs.isNotEmpty() && !reduced) haptics.milestone()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(FlowtimerColors.Black)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            // Phase 17: no gradient wash (Nothing gradient ban) — the DONE
            // headline carries the moment on flat black. Phase 18 restyles
            // this block as the Doto hero.
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = headline,
                    // TODO-NOTHING-19: non-hero h1 — Phase 19 assigns Grotesk.
                    style = FlowtimerTypography.displayMd,
                    color = StageTextPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(FlowtimerSpacing.sm))
                Text(
                    text = stringResource(
                        R.string.session_done_subtitle,
                        controller.sessionName,
                        pluralStringResource(
                            R.plurals.summary_set_count,
                            st.completedSets,
                            st.completedSets,
                        ),
                    ),
                    style = FlowtimerTypography.body,
                    color = StageTextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        }

        Spacer(Modifier.height(FlowtimerSpacing.md))

        // Last set still pending (plan §4.5): confirm before the statistics
        // include it; "Fertig" stays blocked until then.
        pendingProposal?.let { proposal ->
            PendingRepProposalCard(proposal = proposal, controller = controller)
            Spacer(Modifier.height(FlowtimerSpacing.md))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
            modifier = Modifier.fillMaxWidth(),
        ) {
            StaggeredAppear(index = 0, modifier = Modifier.weight(1f)) {
                StatMiniCard(label = stringResource(R.string.summary_sets)) {
                    AnimatedCountUp(
                        value = st.completedSets,
                        style = FlowtimerTypography.heading.copy(fontSize = 28.sp),
                        color = StageTextPrimary,
                    )
                }
            }
            StaggeredAppear(index = 1, modifier = Modifier.weight(1f)) {
                StatMiniCard(label = stringResource(R.string.session_volume)) {
                    AnimatedCountUp(
                        value = st.volumeKg.toFloat(),
                        style = FlowtimerTypography.heading.copy(fontSize = 28.sp),
                        color = StageTextPrimary,
                        format = { fmtVol(it.toDouble()) },
                    )
                }
            }
            StaggeredAppear(index = 2, modifier = Modifier.weight(1f)) {
                StatMiniCard(label = stringResource(R.string.summary_duration)) {
                    AnimatedCountUp(
                        value = durationSec,
                        style = FlowtimerTypography.heading.copy(fontSize = 28.sp),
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
                .alpha(if (pendingProposal != null) 0.38f else 1f)
                .pressScale(ghostInteraction)
                .border(1.dp, FlowtimerColors.TextDisplay.copy(alpha = 0.30f), FlowtimerRadius.pill)
                .clickable(interactionSource = ghostInteraction, indication = null) {
                    if (pendingProposal == null) {
                        haptics.confirm()
                        controller.addSet()
                    }
                }
                .padding(vertical = FlowtimerSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.session_add_set).uppercase(),
                style = FlowtimerTypography.action,
                color = StageTextPrimary,
            )
        }

        Spacer(Modifier.height(FlowtimerSpacing.sm))

        PrimaryButton(
            text = stringResource(R.string.summary_done),
            onClick = {
                controller.finish()
                onFinish()
            },
            enabled = pendingProposal == null,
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
                .padding(vertical = FlowtimerSpacing.md),
        ) {
            value()
            Spacer(Modifier.height(FlowtimerSpacing.xs))
            Text(
                text = label.uppercase(),
                style = FlowtimerTypography.label,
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
            // Neutral in Phase 17: the DONE accent treatment belongs to Phase
            // 18, not to the normal-state interrupt palette of this remap.
            .background(FlowtimerColors.SurfaceRaised, FlowtimerRadius.card)
            .padding(horizontal = FlowtimerSpacing.md, vertical = FlowtimerSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .width(2.dp)
                .height(40.dp)
                .background(FlowtimerColors.BorderVisible),
        )
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        Icon(
            painter = painterResource(R.drawable.ic_award),
            contentDescription = null,
            tint = FlowtimerColors.TextPrimary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(FlowtimerSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.session_pr_card_label).uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextSecondary,
            )
            Text(
                text = pr.name,
                style = FlowtimerTypography.bodyStrong,
                color = FlowtimerColors.TextPrimary,
                maxLines = 1,
            )
        }
        Text(
            text = weightRepsText(pr.weightKg, pr.reps),
            style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
            color = FlowtimerColors.TextPrimary,
        )
    }
}

// ---------------------------------------------------------------------------
// Dialogs (unchanged behavior, kept from the Phase 13 screen)
// ---------------------------------------------------------------------------

@Composable
internal fun NumberInputDialog(
    title: String,
    initial: String,
    keyboardType: KeyboardType,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    onDone: () -> Unit,
) {
    var text by remember { mutableStateOf(initial) }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = FlowtimerColors.TextSecondary,
        unfocusedBorderColor = FlowtimerColors.TextSecondary,
        focusedLabelColor = FlowtimerColors.TextSecondary,
        unfocusedLabelColor = FlowtimerColors.TextSecondary,
        cursorColor = FlowtimerColors.TextSecondary,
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
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextPrimary),
            ) { Text(stringResource(R.string.dialog_confirm).uppercase(), style = FlowtimerTypography.action) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.TextSecondary),
            ) { Text(stringResource(R.string.exercise_create_cancel).uppercase(), style = FlowtimerTypography.action) }
        },
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
