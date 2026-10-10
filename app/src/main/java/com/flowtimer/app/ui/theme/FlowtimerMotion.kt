package com.flowtimer.app.ui.theme

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.Spring.DampingRatioNoBouncy
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext

/**
 * Named motion vocabulary (design/V2.1-STAGE-MOTION-REDESIGN.md, Teil C1).
 * Springs are the ONLY spec for position/scale/color — they are interruptible
 * and keep velocity continuity; tween durations exist solely for alpha fades
 * and choreography staggers.
 */
object FlowtimerMotion {

    // Raw parameters — the presets below are the only sanctioned combinations.
    const val PRESS_STIFFNESS = 700f
    const val SNAP_STIFFNESS = 1500f
    const val SMOOTH_DAMPING = 0.9f
    const val SMOOTH_STIFFNESS = 500f
    const val EXPRESSIVE_DAMPING = 0.6f
    const val EXPRESSIVE_STIFFNESS = 400f
    const val THEATRICAL_DAMPING = 0.95f
    const val THEATRICAL_STIFFNESS = 200f

    /** Unnoticeably fast return after a press (press-scale 0.97 -> 1.0). */
    fun <T> press(): SpringSpec<T> = spring(DampingRatioNoBouncy, PRESS_STIFFNESS)

    /** Direct, hard state toggles: preset picks, dot fills, pill selection. */
    fun <T> snap(): SpringSpec<T> = spring(DampingRatioNoBouncy, SNAP_STIFFNESS)

    /** Default movement — the ~Apple-default feel (damping 0.8-0.9 range). */
    fun <T> smooth(): SpringSpec<T> = spring(SMOOTH_DAMPING, SMOOTH_STIFFNESS)

    /** Visible overshoot (~8%) for earned moments: PRs, pops, celebrations. */
    fun <T> expressive(): SpringSpec<T> = spring(EXPRESSIVE_DAMPING, EXPRESSIVE_STIFFNESS)

    /** Heavy, morphing movement for phase container transitions. */
    fun <T> theatrical(): SpringSpec<T> = spring(THEATRICAL_DAMPING, THEATRICAL_STIFFNESS)
}

/** Alpha/choreography durations — never for position or scale. */
object FlowtimerDuration {
    const val FadeOut = 120
    const val FadeIn = 180
    const val ColorCrossfade = 400
}

/** Per-element entry delay for screen choreographies. */
object FlowtimerStagger {
    const val Entry = 50
    const val Celebration = 80
}

/**
 * True when the user disabled animator duration scale system-wide. Every
 * decorative loop, count-up and entry choreography must collapse to its end
 * state under this flag (V2.1 accessibility rule, Teil G).
 *
 * The value is observed, not sampled once: it used to live in a plain
 * `remember`, so switching the animation scale off (or back on) while the app
 * was in the background had no effect until the process restarted — the user
 * had to relaunch the app to stop the animations they had just disabled.
 */
@Composable
fun rememberReducedMotion(): Boolean {
    val context = LocalContext.current.applicationContext
    var reduced by remember { mutableStateOf(readReducedMotion(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reduced = readReducedMotion(context)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return reduced
}

private fun readReducedMotion(context: Context): Boolean =
    runCatching {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        ) == 0f
    }.getOrDefault(false)
