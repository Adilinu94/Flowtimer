package com.flowtimer.app.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius

/**
 * Liquid-glass surface (v1.1) built on Kyant0's Backdrop library
 * (io.github.kyant0:backdrop, see github.com/Kyant0/AndroidLiquidGlass).
 *
 * The app's single [LayerBackdrop] is created in AppRoot, attached behind
 * the whole content tree and provided here. On API 33+ the surface draws a
 * blurred, refracting copy of the backdrop (vibrancy + blur + lens) plus a
 * translucent theme surface for readability. Below API 33 (no AGSL) it
 * degrades to a plain Surface tint at alpha 0.72.
 *
 * ND-GLASS-02 target tokens (Phase 20 rebuilds the visuals; this KDoc only
 * declares the destination, no behavior change): Tint Surface #111111 at
 * alpha 0.72 (identical to the below-API-33 fallback), hairline
 * BorderVisible, blur 10 dp stays, vibrancy and lens are dropped — flat and
 * monochrome.
 */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = FlowtimerRadius.pill,
    surfaceAlpha: Float = 0.42f,
    blurRadius: Dp = 10.dp,
    content: @Composable () -> Unit,
) {
    val backdrop = LocalGlassBackdrop.current
    // Resolve theme tints in composable context — the draw lambdas below are
    // non-composable and can't read the composable FlowtimerColors getter.
    val surfaceTint = FlowtimerColors.Surface.copy(alpha = surfaceAlpha)
    val fallbackTint = FlowtimerColors.Surface.copy(alpha = 0.72f)
    if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.drawBackdrop(
                backdrop = backdrop,
                shape = { shape },
                effects = {
                    vibrancy()
                    blur(blurRadius.toPx())
                    lens(16.dp.toPx(), 32.dp.toPx())
                },
                onDrawSurface = { drawRect(surfaceTint) },
            ),
        ) {
            content()
        }
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier.background(fallbackTint, shape),
        ) {
            content()
        }
    }
}
