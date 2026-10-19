package com.flowtimer.app.ui.onboarding

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flowtimer.app.R
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.LocalGlassBackdrop
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.theme.AmbientBackground
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

/**
 * First-run intro (Phase 8). Three pages explain the zero-tap loop —
 * welcome, "Ablegen = Set", "Aufheben = Rest" — then hand off to the timer.
 * The notification permission is requested by MainActivity right after
 * [onFinish] fires, so the dialog lands on a motivated user.
 */
@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    // Own glass context, mirroring AppRoot: the recorded layer holds ONLY
    // the ambient gradient so glass surfaces can sample it safely.
    val backdrop = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberLayerBackdrop { drawContent() }
    } else {
        null
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (backdrop != null) {
                Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    AmbientBackground(modifier = Modifier.matchParentSize())
                }
            } else {
                AmbientBackground(modifier = Modifier.matchParentSize())
            }

            var page by rememberSaveable { mutableIntStateOf(0) }
            BackHandler(enabled = page > 0) { page-- }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(FlowtimerSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(R.string.onboarding_skip).uppercase(),
                    style = FlowtimerTypography.action,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable(onClick = onFinish)
                        .padding(FlowtimerSpacing.md),
                )

                Spacer(modifier = Modifier.weight(1f))

                GlassSurface(
                    modifier = Modifier.size(180.dp),
                    shape = CircleShape,
                    surfaceAlpha = 0.42f,
                ) {
                    PhoneGlyph(page)
                }

                Spacer(modifier = Modifier.height(FlowtimerSpacing.xxl))

                Crossfade(targetState = page, label = "onboardingPage") { current ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(titleFor(current)),
                            style = FlowtimerTypography.heading,
                            color = FlowtimerColors.TextPrimary,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
                        Text(
                            text = stringResource(bodyFor(current)),
                            style = FlowtimerTypography.body,
                            color = FlowtimerColors.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(0.85f),
                        )
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                    repeat(PageCount) { index ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    color = if (index == page) FlowtimerColors.TextPrimary else FlowtimerColors.Track,
                                    shape = CircleShape,
                                ),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))

                PrimaryButton(
                    text = stringResource(
                        if (page == PageCount - 1) R.string.onboarding_start else R.string.onboarding_next,
                    ),
                    onClick = {
                        if (page == PageCount - 1) onFinish() else page++
                    },
                )
            }
        }
    }
}

private const val PageCount = 3

private fun titleFor(page: Int) = when (page) {
    0 -> R.string.onboarding_welcome_title
    1 -> R.string.onboarding_set_title
    else -> R.string.onboarding_rest_title
}

private fun bodyFor(page: Int) = when (page) {
    0 -> R.string.onboarding_welcome_body
    1 -> R.string.onboarding_set_body
    else -> R.string.onboarding_rest_body
}

/**
 * Phone silhouette that mirrors the zero-tap loop: upright (welcome),
 * laid flat with a white screen ("Ablegen = Set"), held upright with a white
 * countdown arc ("Aufheben = Rest").
 */
@Composable
private fun PhoneGlyph(page: Int) {
    val rotation by animateFloatAsState(
        targetValue = when (page) {
            0 -> -14f
            1 -> -78f
            else -> -12f
        },
        animationSpec = tween(durationMillis = 400),
        label = "phoneRotation",
    )
    val phoneOutline = FlowtimerColors.TextPrimary
    val phoneAccent = FlowtimerColors.TextDisplay
    Canvas(modifier = Modifier.size(112.dp).rotate(rotation)) {
        val w = 46.dp.toPx()
        val h = 92.dp.toPx()
        val topLeft = Offset((size.width - w) / 2f, (size.height - h) / 2f)
        drawRoundRect(
            color = phoneOutline,
            topLeft = topLeft,
            size = Size(w, h),
            cornerRadius = CornerRadius(10.dp.toPx()),
            style = Stroke(width = 5.dp.toPx()),
        )
        when (page) {
            1 -> drawRoundRect(
                color = phoneAccent,
                topLeft = topLeft + Offset(5.dp.toPx(), 5.dp.toPx()),
                size = Size(w - 10.dp.toPx(), h - 10.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx()),
            )
            2 -> {
                val radius = 12.dp.toPx()
                val center = Offset(size.width / 2f, size.height / 2f)
                drawArc(
                    color = phoneAccent,
                    startAngle = -90f,
                    sweepAngle = 300f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = 6.dp.toPx()),
                )
            }
        }
    }
}
