package com.flowtimer.app.ui.theme

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ShaderBrush

/**
 * Ambient app background (v1.1): a slow, mathematically seamless
 * soft-lime → white → pastel-blue gradient. On API 33+ it is rendered by
 * an AGSL RuntimeShader whose color fields drift visibly but calmly over
 * a 36 s loop (no direction change — the state at phase 0 and phase 1 is
 * identical because every motion is an integer multiple of one sin/cos
 * cycle). Below API 33 the same gradient is drawn statically.
 *
 * Colors mirror the Kit tokens: LimeSoft (softened top per UAT feedback),
 * LimeSofter, PureWhite, BlueWhiteDeep (FlowtimerColors).
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    // Dark mode: a calm near-neutral gradient (same grey family as the bento
    // boxes), no shader — the lime→white→blue light gradient is light-only.
    if (FlowtimerColors.isDark) {
        Box(
            modifier = modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    *arrayOf(
                        0.00f to FlowtimerColors.LightBlue,
                        0.55f to FlowtimerColors.InkSurface,
                        1.00f to FlowtimerColors.BentoInk,
                    ),
                ),
            ),
        )
        return
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AnimatedAmbientBackground(modifier)
    } else {
        Box(
            modifier = modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    *arrayOf(
                        0.00f to FlowtimerColors.LimeSoft,
                        0.38f to FlowtimerColors.LimeSofter,
                        0.60f to FlowtimerColors.PureWhite,
                        1.00f to FlowtimerColors.BlueWhiteDeep,
                    ),
                ),
            ),
        )
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
@Composable
private fun AnimatedAmbientBackground(modifier: Modifier = Modifier) {
    val shader = remember { RuntimeShader(AMBIENT_GRADIENT_SHADER) }
    val brush = remember(shader) { ShaderBrush(shader) }

    val infiniteTransition = rememberInfiniteTransition(label = "ambientGradient")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 36_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "gradientPhase",
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        shader.setFloatUniform("resolution", size.width, size.height)
        shader.setFloatUniform("time", phase)
        drawRect(brush = brush, size = size)
    }
}

/**
 * Uniform `time` runs 0..1. Every movement term is sin/cos of an integer
 * multiple of the phase angle, so the loop closes exactly — frame 0 and
 * the frame after 36 s are identical.
 */
private const val AMBIENT_GRADIENT_SHADER = """
uniform float2 resolution;
uniform float time;

half4 main(float2 fragCoord) {
    float2 uv = fragCoord / resolution;
    float aspect = resolution.x / resolution.y;

    // Screen-space thinking: y = 0 at the top, 1 at the bottom.
    float y = uv.y;
    float2 p = float2(uv.x * aspect, y);

    float TWO_PI = 6.28318530718;
    float phase = time * TWO_PI;

    // Breathing colors (v1.1 UAT): the blue deepens and pales, the lime
    // tones flow into each other. Every breath is an integer sin/cos
    // multiple of the phase, so the 36 s loop stays perfectly seamless.
    float blueBreath = 0.5 + 0.5 * sin(phase);
    float limeBreath = 0.5 + 0.5 * cos(phase);

    half3 lime = mix(
        half3(0.912, 0.980, 0.500),
        half3(0.874, 0.962, 0.322),
        limeBreath * 0.55
    );
    half3 softLime = mix(
        half3(0.928, 0.974, 0.663),
        half3(0.902, 0.958, 0.520),
        limeBreath * 0.45
    );
    half3 white = half3(0.992, 0.992, 0.992);
    half3 blue = mix(
        half3(0.875, 0.925, 1.0),
        half3(0.655, 0.765, 0.988),
        blueBreath * 0.65
    );

    // Vertical base gradient; the boundaries breathe visibly but smoothly.
    float b1 = 0.38 + sin(phase) * 0.028;
    float b2 = 0.60 + cos(phase) * 0.022;

    half3 col;
    if (y < b1) {
        col = mix(lime, softLime, smoothstep(0.0, b1, y));
    } else if (y < b2) {
        col = mix(softLime, white, smoothstep(b1, b2, y));
    } else {
        col = mix(white, blue, smoothstep(b2, 1.0, y));
    }

    // Soft moving color fields (Gaussian falloff): lime glow near the top,
    // white glow in the middle, blue glow near the bottom drifting against
    // the lime field. Amplitudes tuned so the drift is noticeable within a
    // few seconds of watching, without visible blobs or jumps.
    float2 limeCenter = float2(
        aspect * (0.50 + sin(phase) * 0.065 + sin(phase * 2.0) * 0.015),
        0.20 + cos(phase) * 0.085 + sin(phase * 3.0) * 0.012
    );
    float limeD = length(p - limeCenter);
    col = mix(col, softLime * 1.03, exp(-limeD * limeD * 7.0) * 0.5);

    float2 whiteCenter = float2(
        aspect * (0.48 + cos(phase) * 0.055),
        0.55 + sin(phase * 2.0) * 0.06
    );
    float whiteD = length(p - whiteCenter);
    col = mix(col, white * 1.005, exp(-whiteD * whiteD * 6.0) * 0.38);

    float2 blueCenter = float2(
        aspect * (0.52 + sin(phase + 3.14159265) * 0.05),
        0.86 + cos(phase * 2.0) * 0.05
    );
    float blueD = length(p - blueCenter);
    col = mix(col, blue, exp(-blueD * blueD * 5.0) * 0.42);

    return half4(col, 1.0);
}
"""
