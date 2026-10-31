package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.flowtimer.audio.Waveform
import com.flowtimer.app.ui.theme.FlowtimerColors
import kotlin.math.abs

/**
 * Ausschnitt der Wellenform um die Abspielposition (Phase 23, Referenz
 * Audioplayer): nur das sichtbare Zeitfenster wird gezeichnet, damit die
 * einzelnen Balken nicht zu einer Flaeche verschmelzen. Die Balken links vom
 * Playhead sind gedaempft, der Drop-Marker bleibt rot und der Playhead ist eine
 * helle Linie.
 */
@Composable
fun WaveformCanvas(
    peaks: List<Short>,
    durationMs: Long,
    windowStartMs: Long,
    windowEndMs: Long,
    drops: List<Long>,
    selected: Long?,
    primary: Long?,
    playheadMs: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barColor = FlowtimerColors.TextSecondary
    val plainMarkerColor = FlowtimerColors.TextSecondary
    val selectedColor = FlowtimerColors.TextPrimary
    val primaryColor = FlowtimerColors.InterruptRed
    val playheadColor = FlowtimerColors.TextDisplay
    Canvas(
        modifier = modifier.pointerInput(drops, windowStartMs, windowEndMs) {
            detectTapGestures { position ->
                if (drops.isEmpty() || windowEndMs <= windowStartMs) return@detectTapGestures
                val width = size.width.toFloat()
                if (width <= 0f) return@detectTapGestures
                val span = (windowEndMs - windowStartMs).toFloat()
                val tappedMs = windowStartMs + position.x / width * span
                val nearest = drops.minByOrNull { abs(it - tappedMs) }
                val radiusMs = 24.dp.toPx() / width * span
                if (nearest != null && abs(nearest - tappedMs) <= radiusMs) onSelect(nearest)
            }
        },
    ) {
        if (peaks.isEmpty() || durationMs <= 0L || windowEndMs <= windowStartMs) return@Canvas
        val span = (windowEndMs - windowStartMs).toFloat()
        val middle = size.height / 2f
        // 14 % Luft nach oben: die Referenz zeichnet ebenfalls nicht bis zum Rand.
        val maxHalf = middle * 0.86f
        val playheadX = ((playheadMs - windowStartMs) / span * size.width)
            .coerceIn(0f, size.width)

        // Alle 3 px ein Balken, dazwischen eine 1-px-Luecke. So bleibt die
        // Wellenform auch bei lauten, komprimierten Titeln struktuierbar.
        val step = 3f
        var x = 0f
        while (x < size.width) {
            val t0 = windowStartMs + (x / size.width) * span
            val t1 = windowStartMs + ((x + step) / size.width) * span
            val c0 = ((t0 / durationMs) * peaks.size).toInt().coerceIn(0, peaks.lastIndex)
            val c1 = ((t1 / durationMs) * peaks.size).toInt().coerceIn(c0, peaks.lastIndex)
            var peak = 0
            for (index in c0..c1) {
                val value = peaks[index].toInt()
                if (value > peak) peak = value
            }
            val half = (peak.toFloat() / Waveform.PEAK_MAX).coerceIn(0f, 1f) * maxHalf
            val barHeight = (half * 2f).coerceAtLeast(1f)
            val color = if (x < playheadX) barColor.copy(alpha = 0.45f) else barColor
            drawRect(
                color = color,
                topLeft = Offset(x, middle - barHeight / 2f),
                size = Size((step - 1f).coerceAtLeast(1f), barHeight),
            )
            x += step
        }

        drawLine(
            color = barColor.copy(alpha = 0.25f),
            start = Offset(0f, middle),
            end = Offset(size.width, middle),
            strokeWidth = 1f,
        )

        drops.forEach { drop ->
            if (drop < windowStartMs || drop > windowEndMs) return@forEach
            val dropX = ((drop - windowStartMs) / span * size.width).coerceIn(0f, size.width)
            val color: Color = when (drop) {
                primary -> primaryColor
                selected -> selectedColor
                else -> plainMarkerColor
            }
            val highlighted = drop == primary || drop == selected
            drawLine(
                color = color,
                start = Offset(dropX, 0f),
                end = Offset(dropX, size.height),
                strokeWidth = if (highlighted) 3.dp.toPx() else 1.dp.toPx(),
            )
        }

        if (playheadMs in windowStartMs..windowEndMs) {
            drawLine(
                color = playheadColor,
                start = Offset(playheadX, 0f),
                end = Offset(playheadX, size.height),
                strokeWidth = 1.5.dp.toPx(),
            )
        }
    }
}
