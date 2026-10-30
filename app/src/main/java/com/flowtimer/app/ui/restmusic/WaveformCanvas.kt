package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.flowtimer.audio.Waveform
import com.flowtimer.app.ui.theme.FlowtimerColors
import kotlin.math.abs

/**
 * Die Wellenform ist die Zeitleiste des Editors (Phase 23): Balken je Spalte
 * von der Mittellinie, Drop-Marker als senkrechte Linien, der Haupt-Drop in
 * Rot, der gewaehlte Marker hervorgehoben. Ein Tipp waehlt den naechsten Marker
 * innerhalb von 24 dp — ohne eigene Timeline.
 */
@Composable
fun WaveformCanvas(
    peaks: List<Short>,
    durationMs: Long,
    drops: List<Long>,
    selected: Long?,
    primary: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val barColor = FlowtimerColors.TextSecondary
    val plainMarkerColor = FlowtimerColors.TextSecondary
    val selectedColor = FlowtimerColors.TextPrimary
    val primaryColor = FlowtimerColors.InterruptRed
    Canvas(
        modifier = modifier.pointerInput(drops, durationMs) {
            detectTapGestures { position ->
                if (drops.isEmpty() || durationMs <= 0L) return@detectTapGestures
                val width = size.width.toFloat()
                if (width <= 0f) return@detectTapGestures
                val tappedMs = position.x / width * durationMs
                val nearest = drops.minByOrNull { abs(it - tappedMs) }
                // 24 dp sind die Trefferflaeche aus dem Plan, in Zeit umgerechnet.
                val radiusMs = 24.dp.toPx() / width * durationMs
                if (nearest != null && abs(nearest - tappedMs) <= radiusMs) onSelect(nearest)
            }
        },
    ) {
        if (peaks.isEmpty() || durationMs <= 0L) return@Canvas
        val middle = size.height / 2f
        val columnWidth = size.width / peaks.size
        peaks.forEachIndexed { index, peak ->
            val half = (peak.toFloat() / Waveform.PEAK_MAX).coerceIn(0f, 1f) * middle
            val x = index * columnWidth + columnWidth / 2f
            drawLine(
                color = barColor,
                start = Offset(x, middle - half),
                end = Offset(x, middle + half),
                strokeWidth = columnWidth.coerceAtLeast(1f),
            )
        }
        drops.forEach { drop ->
            val x = (drop.toFloat() / durationMs).coerceIn(0f, 1f) * size.width
            val color: Color = when (drop) {
                primary -> primaryColor
                selected -> selectedColor
                else -> plainMarkerColor
            }
            val highlighted = drop == primary || drop == selected
            drawLine(
                color = color,
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = if (highlighted) 3.dp.toPx() else 1.dp.toPx(),
            )
        }
    }
}
