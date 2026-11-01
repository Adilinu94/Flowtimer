package com.flowtimer.app.ui.restmusic

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.restmusic.DropTimes
import com.flowtimer.app.restmusic.EnvelopeCodec
import com.flowtimer.app.restmusic.WaveformCodec
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.audio.BandEnvelope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToLong

/** Mindestabstand zweier Marker zueinander (Plan: 1 s). */
private const val MIN_DROP_SPACING_MS = 1_000L

/** Sichtbares Zeitfenster der mitscrollenden Wellenform. */
private const val WAVEFORM_WINDOW_MS = 8_000L

/** Feinschritte fuer den gewaehlten Drop: ein Frame der Analyse und ein grober Schritt. */
private val NUDGE_STEPS_MS = longArrayOf(-100L, -20L, 20L, 100L)

/** "1:05.320" — der Drop braucht Millisekunden, nicht nur Sekunden. */
internal fun formatDropTime(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    return "${fmtClock((clamped / 1000).toInt())}.${(clamped % 1000).toString().padStart(3, '0')}"
}

/**
 * Editor fuer die Drops eines Songs (Phase 23, RM-EDIT-01/02).
 *
 * Die Wiedergabe setzt vier Sekunden vor dem gewaehlten Drop ein, damit der
 * Aufbau zu hoeren ist, laeuft weiter und springt am Songende dorthin zurueck.
 * Die Wellenform zeigt ein Acht-Sekunden-Fenster um die Abspielposition mit
 * dem Bass in Blau. Verschoben wird der Drop grob ueber den Slider, genau durch
 * Ziehen in der Wellenform und in Feinschritten von 20 und 100 ms.
 */
@Composable
fun RestTrackEditorScreen(trackId: Long, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val orchestrator = app.restMusicOrchestrator
    val playbackPosition by orchestrator.editorPosition.collectAsStateWithLifecycle()
    val isPlaying by orchestrator.editorPlaying.collectAsStateWithLifecycle()
    RestTrackEditorContent(
        trackId = trackId,
        onBack = onBack,
        loadTrack = app.restTrackRepository::track,
        saveDrops = app.restTrackRepository::saveDrops,
        playbackPositionMs = playbackPosition,
        isPlaying = isPlaying,
        onStartPreview = orchestrator::startEditorPreview,
        onSeekPreview = orchestrator::seekEditorPreview,
        onTogglePreview = orchestrator::toggleEditorPreview,
        onStopPreview = orchestrator::stopEditorPreview,
    )
}

/**
 * [loadTrack] und [saveDrops] sind Seams fuer den Robolectric-Test: der Editor
 * braucht eine Zeile und einen Schreibpfad, aber keinen echten Dekoder.
 */
@Composable
internal fun RestTrackEditorContent(
    trackId: Long,
    onBack: () -> Unit,
    loadTrack: suspend (Long) -> RestTrackEntity?,
    saveDrops: suspend (Long, List<Long>, Long) -> Unit,
    playbackPositionMs: Long = 0L,
    isPlaying: Boolean = false,
    onStartPreview: (Long, Long) -> Unit = { _, _ -> },
    onSeekPreview: (Long) -> Unit = {},
    onTogglePreview: () -> Unit = {},
    onStopPreview: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    var track by remember(trackId) { mutableStateOf<RestTrackEntity?>(null) }
    var loading by remember(trackId) { mutableStateOf(true) }
    var drops by remember(trackId) { mutableStateOf<List<Long>>(emptyList()) }
    var primary by remember(trackId) { mutableStateOf(0L) }
    var selected by remember(trackId) { mutableStateOf(0L) }
    var savedDrops by remember(trackId) { mutableStateOf<List<Long>>(emptyList()) }
    var savedPrimary by remember(trackId) { mutableStateOf(0L) }
    var dragging by remember(trackId) { mutableStateOf(false) }
    var lastSeekAt by remember(trackId) { mutableLongStateOf(0L) }
    // Waehrend des Ziehens in der Wellenform steht das Fenster still, damit der
    // Marker unter dem Finger bleibt; die Position sammelt Bruchteile von ms.
    var frozenWindowStart by remember(trackId) { mutableStateOf<Long?>(null) }
    var dragPositionMs by remember(trackId) { mutableStateOf(0f) }

    // Verlaesst der Nutzer den Editor, darf das Vorhoeren nicht weiterlaufen.
    DisposableEffect(trackId) {
        onDispose { onStopPreview() }
    }

    LaunchedEffect(trackId) {
        val entity = loadTrack(trackId)
        if (entity != null) {
            val markers = DropTimes.parse(entity.dropsMsCsv).distinct().sorted()
            val primaryMarker = entity.primaryDropMs
                .takeIf { candidate -> candidate in markers }
                ?: markers.firstOrNull()
                ?: 0L
            track = entity
            drops = markers
            savedDrops = markers
            primary = primaryMarker
            savedPrimary = primaryMarker
            selected = primaryMarker
            if (markers.isNotEmpty()) onStartPreview(trackId, primaryMarker)
        }
        loading = false
    }

    val entity = track
    val durationMs = entity?.durationMs ?: 0L
    val changed = entity != null && (drops != savedDrops || primary != savedPrimary)
    val peaks = remember(entity) {
        entity?.waveform?.takeIf { it.isNotEmpty() }?.let(WaveformCodec::decode) ?: emptyList()
    }
    val envelope = remember(entity) {
        entity?.envelope?.let(EnvelopeCodec::decode) ?: BandEnvelope.EMPTY
    }

    fun moveTo(newTimeMs: Long) {
        val index = drops.indexOf(selected)
        if (index < 0 || durationMs <= 0L) return
        // Ein Marker bleibt zwischen seinen Nachbarn. Frueher verschmolz ein
        // Marker, der genau auf einem anderen landete, per distinct() mit ihm.
        val lower = drops.getOrNull(index - 1)?.plus(MIN_DROP_SPACING_MS) ?: 0L
        val upper = drops.getOrNull(index + 1)?.minus(MIN_DROP_SPACING_MS) ?: durationMs
        if (upper < lower) return
        val moved = newTimeMs.coerceIn(lower, upper).coerceIn(0L, durationMs)
        if (moved == selected) return
        val wasPrimary = primary == selected
        drops = drops.toMutableList().also { it[index] = moved }
        // Wandert der Haupt-Drop, wandert er mit — sonst zeigte das Feld nach
        // dem Speichern auf einen Zeitpunkt, den es nicht mehr gibt.
        if (wasPrimary) primary = moved
        selected = moved
    }

    fun nudge(deltaMs: Long) {
        if (selected !in drops) return
        moveTo(selected + deltaMs)
        onSeekPreview(selected)
    }

    fun addDrop() {
        if (durationMs <= 0L) return
        val base = if (selected in drops) selected else drops.firstOrNull() ?: 0L
        val candidate = listOf(base + MIN_DROP_SPACING_MS, base - MIN_DROP_SPACING_MS)
            .firstOrNull { time ->
                time in 0L..durationMs && drops.none { abs(it - time) < MIN_DROP_SPACING_MS }
            } ?: return
        drops = (drops + candidate).sorted()
        if (primary !in drops) primary = candidate
        selected = candidate
    }

    fun removeDrop() {
        if (selected !in drops) return
        val remaining = drops - selected
        drops = remaining
        if (primary == selected) primary = remaining.firstOrNull() ?: 0L
        selected = remaining.minByOrNull { abs(it - selected) } ?: 0L
    }

    fun save() {
        if (!changed) return
        val markers = drops
        val primaryMarker = primary
        scope.launch {
            saveDrops(trackId, markers, primaryMarker)
            savedDrops = markers
            savedPrimary = primaryMarker
            onBack()
        }
    }

    // Das Acht-Sekunden-Fenster folgt dem Playhead. Waehrend der Slider
    // gezogen wird, folgt es dem Slider, damit der Daumen nicht davonlaeuft.
    val maxWindowStart = (durationMs - WAVEFORM_WINDOW_MS).coerceAtLeast(0L)
    val followMs = if (isPlaying && !dragging) playbackPositionMs else selected
    val windowStart = frozenWindowStart
        ?: (followMs - WAVEFORM_WINDOW_MS / 2).coerceIn(0L, maxWindowStart)
    val windowEnd = (windowStart + WAVEFORM_WINDOW_MS).coerceAtMost(durationMs)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onBack) {
                Icon(
                    painter = painterResource(R.drawable.ic_back),
                    contentDescription = stringResource(R.string.back),
                    tint = FlowtimerColors.TextPrimary,
                )
            }
            Text(
                text = stringResource(R.string.rest_music_editor_title),
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = FlowtimerSpacing.sm)
                    .semantics { heading() },
            )
        }

        if (entity == null) {
            if (!loading) {
                Text(
                    text = stringResource(R.string.rest_music_analysis_failed),
                    style = FlowtimerTypography.body,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(FlowtimerSpacing.md),
                )
            }
            return@Column
        }

        Text(
            text = entity.title,
            style = FlowtimerTypography.heading,
            color = FlowtimerColors.TextPrimary,
            modifier = Modifier.padding(top = FlowtimerSpacing.sm),
        )
        Text(
            text = "${fmtClock((durationMs / 1000).toInt())} · " +
                pluralStringResource(R.plurals.rest_music_drop_count, drops.size, drops.size),
            style = FlowtimerTypography.bodySm,
            color = FlowtimerColors.TextSecondary,
        )

        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
        Surface(
            shape = FlowtimerRadius.card,
            color = FlowtimerColors.Surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            WaveformCanvas(
                peaks = peaks,
                envelope = envelope,
                durationMs = durationMs,
                windowStartMs = windowStart,
                windowEndMs = windowEnd,
                drops = drops,
                selected = selected,
                primary = primary,
                playheadMs = playbackPositionMs,
                onSelect = {
                    selected = it
                    onSeekPreview(it)
                },
                onDragStart = {
                    dragging = true
                    frozenWindowStart = windowStart
                    dragPositionMs = selected.toFloat()
                },
                onDragBy = { deltaMs ->
                    val frozen = frozenWindowStart ?: windowStart
                    dragPositionMs = (dragPositionMs + deltaMs)
                        .coerceIn(frozen.toFloat(), (frozen + WAVEFORM_WINDOW_MS).toFloat())
                    moveTo(dragPositionMs.roundToLong())
                },
                onDragEnd = {
                    dragging = false
                    frozenWindowStart = null
                    onSeekPreview(selected)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .padding(
                        horizontal = FlowtimerSpacing.md,
                        vertical = FlowtimerSpacing.md,
                    )
                    .testTag("waveform"),
            )
        }
        if (drops.isNotEmpty()) {
            Text(
                text = stringResource(R.string.rest_music_drag_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(top = FlowtimerSpacing.xs),
            )
        }
        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

        if (drops.isEmpty()) {
            Text(
                text = stringResource(R.string.rest_music_no_drops),
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextSecondary,
            )
        } else {
            Text(
                text = formatDropTime(selected),
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextPrimary,
            )
            if (selected == primary) {
                Text(
                    text = stringResource(R.string.rest_music_primary),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.InterruptRed,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = onTogglePreview,
                    modifier = Modifier.testTag("preview_toggle"),
                ) {
                    Icon(
                        painter = painterResource(
                            if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                        ),
                        contentDescription = stringResource(
                            if (isPlaying) R.string.rest_music_pause else R.string.rest_music_play,
                        ),
                        tint = FlowtimerColors.TextPrimary,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Slider(
                        value = selected.toFloat(),
                        onValueChange = { value ->
                            dragging = true
                            moveTo(value.roundToLong())
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastSeekAt >= 100L) {
                                lastSeekAt = now
                                onSeekPreview(selected)
                            }
                        },
                        onValueChangeFinished = {
                            dragging = false
                            lastSeekAt = 0L
                            onSeekPreview(selected)
                        },
                        valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = FlowtimerColors.TextPrimary,
                            activeTrackColor = FlowtimerColors.TextPrimary,
                            inactiveTrackColor = FlowtimerColors.TextSecondary.copy(alpha = 0.3f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drop_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = stringResource(R.string.rest_music_drop_position) + " " +
                                fmtClock((selected / 1000).toInt()),
                            style = FlowtimerTypography.bodySm,
                            color = FlowtimerColors.TextSecondary,
                        )
                        Text(
                            text = fmtClock((durationMs / 1000).toInt()),
                            style = FlowtimerTypography.bodySm,
                            color = FlowtimerColors.TextSecondary,
                        )
                    }
                }
            }
        }

        if (drops.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                NUDGE_STEPS_MS.forEach { step ->
                    val label = stringResource(
                        if (step < 0) R.string.rest_music_nudge_earlier else R.string.rest_music_nudge_later,
                        abs(step),
                    )
                    TextButton(
                        onClick = { nudge(step) },
                        enabled = selected in drops,
                        modifier = Modifier
                            .heightIn(min = FlowtimerSize.touchTarget)
                            .semantics { contentDescription = label }
                            .testTag("nudge_$step"),
                    ) {
                        Text(if (step < 0) "−${abs(step)} ms" else "+$step ms")
                    }
                }
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.xs),
        ) {
            TextButton(
                onClick = { addDrop() },
                modifier = Modifier
                    .heightIn(min = FlowtimerSize.touchTarget)
                    .testTag("add_drop"),
            ) {
                Text(stringResource(R.string.rest_music_add_drop))
            }
            TextButton(
                onClick = { removeDrop() },
                enabled = selected in drops,
                modifier = Modifier
                    .heightIn(min = FlowtimerSize.touchTarget)
                    .testTag("remove_drop"),
            ) {
                Text(stringResource(R.string.rest_music_remove_drop))
            }
            TextButton(
                onClick = { primary = selected },
                enabled = selected in drops && selected != primary,
                modifier = Modifier
                    .heightIn(min = FlowtimerSize.touchTarget)
                    .testTag("make_primary"),
            ) {
                Text(stringResource(R.string.rest_music_make_primary))
            }
        }

        // Kein weight(): die Spalte scrollt, damit der Speichern-Knopf auch auf
        // kleinen Geraeten erreichbar bleibt.
        Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))
        Button(
            onClick = { save() },
            enabled = changed,
            shape = FlowtimerRadius.pill,
            colors = ButtonDefaults.buttonColors(
                containerColor = FlowtimerColors.TextDisplay,
                contentColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = FlowtimerSize.touchTarget)
                .testTag("save"),
        ) {
            Text(
                text = stringResource(R.string.rest_music_save).uppercase(),
                style = FlowtimerTypography.action,
            )
        }
        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
    }
}
