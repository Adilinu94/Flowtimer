package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.audio.BandEnvelope
import com.flowtimer.audio.Waveform
import kotlin.math.abs
import kotlin.math.floor

/**
 * Ausschnitt der Wellenform um die Abspielposition: nur das sichtbare
 * Zeitfenster wird gezeichnet.
 *
 * Mit [envelope] (Analyse v3) zeigt jeder Balken den Gesamtpegel und darin den
 * Bassanteil in Blau, je 20-ms-Frame — der Drop ist der Punkt, an dem der Bass
 * einsetzt. Ohne Huellkurve faellt die Ansicht auf die Uebersichts-[peaks]
 * zurueck, die fuer ein Acht-Sekunden-Fenster aber nur grob sind.
 *
 * Die Balken liegen auf einem festen Zeitraster, damit sie beim Mitlaufen
 * nicht flimmern. Gespielte Balken sind gedaempft, der Haupt-Drop ist rot,
 * der Playhead eine helle Linie.
 *
 * Beim Aendern eines Drops zeigt [fadedDropMs] dessen alte Position
 * durchscheinend und [editMarkerMs] die neue als kraeftige rote Linie mit
 * Griff. Mit [dragEnabled] meldet ein horizontales Wischen die
 * Fingerbewegung in Millisekunden ueber [onDragBy] (positiv nach rechts).
 */
@Composable
fun WaveformCanvas(
    peaks: List<Short>,
    envelope: BandEnvelope,
    durationMs: Long,
    windowStartMs: Long,
    windowEndMs: Long,
    drops: List<Long>,
    selected: Long?,
    primary: Long?,
    playheadMs: Long,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    fadedDropMs: Long? = null,
    editMarkerMs: Long? = null,
    dragEnabled: Boolean = false,
    onDragStart: () -> Unit = {},
    onDragBy: (Float) -> Unit = {},
    onDragEnd: () -> Unit = {},
) {
    val barColor = FlowtimerColors.TextSecondary
    val bassColor = FlowtimerColors.Interactive
    val plainMarkerColor = FlowtimerColors.TextSecondary
    val selectedColor = FlowtimerColors.TextPrimary
    val primaryColor = FlowtimerColors.InterruptRed
    val playheadColor = FlowtimerColors.TextDisplay
    val currentOnDragStart by rememberUpdatedState(onDragStart)
    val currentOnDragBy by rememberUpdatedState(onDragBy)
    val currentOnDragEnd by rememberUpdatedState(onDragEnd)
    val currentOnSelect by rememberUpdatedState(onSelect)
    // The window moves with every playback tick. Keyed on it, the gesture
    // detectors would restart 20 times a second and lose taps and drags, so
    // they read the latest window through updated state instead.
    val currentDrops by rememberUpdatedState(drops)
    val currentWindowStart by rememberUpdatedState(windowStartMs)
    val currentWindowEnd by rememberUpdatedState(windowEndMs)
    Canvas(
        modifier = modifier
            .clipToBounds()
            .pointerInput(Unit) {
                detectTapGestures { position ->
                    val start = currentWindowStart
                    val end = currentWindowEnd
                    if (currentDrops.isEmpty() || end <= start) return@detectTapGestures
                    val width = size.width.toFloat()
                    if (width <= 0f) return@detectTapGestures
                    val span = (end - start).toFloat()
                    val tappedMs = start + position.x / width * span
                    val nearest = currentDrops.minByOrNull { abs(it - tappedMs) }
                    val radiusMs = 24.dp.toPx() / width * span
                    if (nearest != null && abs(nearest - tappedMs) <= radiusMs) currentOnSelect(nearest)
                }
            }
            .pointerInput(dragEnabled) {
                if (!dragEnabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { currentOnDragStart() },
                    onDragEnd = { currentOnDragEnd() },
                    onDragCancel = { currentOnDragEnd() },
                ) { change, dragAmount ->
                    change.consume()
                    val width = size.width.toFloat()
                    val span = (currentWindowEnd - currentWindowStart).toFloat()
                    if (width > 0f && span > 0f) currentOnDragBy(dragAmount / width * span)
                }
            },
    ) {
        if (durationMs <= 0L || windowEndMs <= windowStartMs) return@Canvas
        if (envelope.isEmpty() && peaks.isEmpty()) return@Canvas
        val span = (windowEndMs - windowStartMs).toFloat()
        val middle = size.height / 2f
        // 14 % Luft nach oben: die Referenz zeichnet ebenfalls nicht bis zum Rand.
        val maxHalf = middle * 0.86f
        val playheadX = ((playheadMs - windowStartMs) / span * size.width)
            .coerceIn(0f, size.width)

        // Alle 3 px ein Balken, dazwischen eine 1-px-Luecke.
        val step = 3f
        val barMs = span * step / size.width
        var barStart = floor(windowStartMs / barMs) * barMs
        while (barStart < windowEndMs) {
            val barEnd = barStart + barMs
            val x = (barStart - windowStartMs) / span * size.width
            val (total, bass) = if (envelope.isEmpty()) {
                overviewLevel(peaks, durationMs, barStart, barEnd) to 0f
            } else {
                envelopeLevels(envelope, barStart, barEnd)
            }
            val dim = if (x < playheadX) 0.45f else 1f
            drawBar(x, step, middle, total * maxHalf, barColor.copy(alpha = dim))
            if (bass > 0f) drawBar(x, step, middle, bass * maxHalf, bassColor.copy(alpha = dim))
            barStart = barEnd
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

        fadedDropMs?.takeIf { it in windowStartMs..windowEndMs }?.let { faded ->
            val fadedX = (faded - windowStartMs) / span * size.width
            drawLine(
                color = primaryColor.copy(alpha = 0.35f),
                start = Offset(fadedX, 0f),
                end = Offset(fadedX, size.height),
                strokeWidth = 3.dp.toPx(),
            )
        }
        editMarkerMs?.takeIf { it in windowStartMs..windowEndMs }?.let { marker ->
            val markerX = (marker - windowStartMs) / span * size.width
            drawLine(
                color = primaryColor,
                start = Offset(markerX, 0f),
                end = Offset(markerX, size.height),
                strokeWidth = 3.dp.toPx(),
            )
            // Griff oben: die neue Position, die beim Wischen unter der Mitte bleibt.
            val grip = 6.dp.toPx()
            drawRect(
                color = primaryColor,
                topLeft = Offset(markerX - grip, 0f),
                size = Size(grip * 2f, grip * 1.5f),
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

private fun DrawScope.drawBar(x: Float, step: Float, middle: Float, half: Float, color: Color) {
    val barHeight = (half * 2f).coerceAtLeast(1f)
    drawRect(
        color = color,
        topLeft = Offset(x, middle - barHeight / 2f),
        size = Size((step - 1f).coerceAtLeast(1f), barHeight),
    )
}

/** Gesamt- und Basspegel 0..1, jeweils das Maximum der Frames im Balken. */
private fun envelopeLevels(envelope: BandEnvelope, fromMs: Float, toMs: Float): Pair<Float, Float> {
    val first = (fromMs / envelope.frameMs).toInt()
    val last = (toMs / envelope.frameMs).toInt().coerceAtMost(envelope.frameCount - 1)
    if (first > last || first < 0) return 0f to 0f
    var total = 0
    var bass = 0
    for (frame in first..last) {
        total = maxOf(total, envelope.totalAt(frame))
        bass = maxOf(bass, envelope.bassAt(frame))
    }
    val max = BandEnvelope.LEVEL_MAX.toFloat()
    return total / max to (bass / max).coerceAtMost(total / max)
}

/** Fallback fuer Zeilen ohne Huellkurve: die Uebersichtsspalten, 0..1. */
private fun overviewLevel(peaks: List<Short>, durationMs: Long, fromMs: Float, toMs: Float): Float {
    if (peaks.isEmpty() || fromMs < 0f) return 0f
    val c0 = ((fromMs / durationMs) * peaks.size).toInt().coerceIn(0, peaks.lastIndex)
    val c1 = ((toMs / durationMs) * peaks.size).toInt().coerceIn(c0, peaks.lastIndex)
    var peak = 0
    for (index in c0..c1) peak = maxOf(peak, peaks[index].toInt())
    return (peak.toFloat() / Waveform.PEAK_MAX).coerceIn(0f, 1f)
}
