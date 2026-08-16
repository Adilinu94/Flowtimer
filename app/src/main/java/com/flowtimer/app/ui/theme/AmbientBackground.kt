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
 * Ambient app background (v1.1): a very slow, mathematically seamless
 * lime → soft-lime → white → pastel-blue gradient. On API 33+ it is
 * rendered by an AGSL RuntimeShader whose color fields drift by only a
 * few percent over a 180 s loop (no visible blobs, no direction change —
 * the state at phase 0 and phase 1 is identical because every motion is
 * an integer multiple of one sin/cos cycle). Below API 33 the same
 * gradient is drawn statically.
 *
 * Colors mirror the Kit tokens: AccentLime, LimeSofter, PureWhite,
 * BlueWhiteDeep (FlowtimerColors).
 */
@Composable
fun AmbientBackground(modifier: Modifier = Modifier) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        AnimatedAmbientBackground(modifier)
    } else {
        Box(
            modifier = modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    *arrayOf(
                        0.00f to FlowtimerColors.AccentLime,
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
            animation = tween(durationMillis = 180_000, easing = LinearEasing),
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
 * the frame after 180 s are identical.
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

    // Kit tokens: AccentLime, LimeSofter, PureWhite, BlueWhiteDeep.
    half3 lime      = half3(0.875, 0.996, 0.141);
    half3 softLime  = half3(0.886, 0.965, 0.545);
    half3 white     = half3(0.992, 0.992, 0.992);
    half3 blue      = half3(0.859, 0.914, 1.0);

    // Vertical base gradient; the boundaries breathe by ~1% of the height.
    // White band sits in the middle where the timer ring lives.
    float b1 = 0.38 + sin(phase) * 0.012;
    float b2 = 0.60 + cos(phase) * 0.010;

    half3 col;
    if (y < b1) {
        col = mix(lime, softLime, smoothstep(0.0, b1, y));
    } else if (y < b2) {
        col = mix(softLime, white, smoothstep(b1, b2, y));
    } else {
        col = mix(white, blue, smoothstep(b2, 1.0, y));
    }

    // Very soft moving color fields (Gaussian falloff, subtle amplitude):
    // lime glow near the top, white glow in the middle, blue glow near the
    // bottom drifting slightly against the lime field.
    float2 limeCenter = float2(
        aspect * (0.50 + sin(phase) * 0.030 + sin(phase * 2.0) * 0.008),
        0.20 + cos(phase) * 0.040 + sin(phase * 3.0) * 0.006
    );
    float limeD = length(p - limeCenter);
    col = mix(col, softLime * 1.03, exp(-limeD * limeD * 7.0) * 0.45);

    float2 whiteCenter = float2(
        aspect * (0.48 + cos(phase) * 0.025),
        0.55 + sin(phase * 2.0) * 0.030
    );
    float whiteD = length(p - whiteCenter);
    col = mix(col, white * 1.005, exp(-whiteD * whiteD * 6.0) * 0.35);

    float2 blueCenter = float2(
        aspect * (0.52 + sin(phase + 3.14159265) * 0.025),
        0.86 + cos(phase * 2.0) * 0.025
    );
    float blueD = length(p - blueCenter);
    col = mix(col, blue, exp(-blueD * blueD * 5.0) * 0.40);

    return half4(col, 1.0);
}
"""
