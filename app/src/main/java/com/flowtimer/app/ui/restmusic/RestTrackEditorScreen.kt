package com.flowtimer.app.ui.restmusic

import android.os.SystemClock
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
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

/** Sichtbares Zeitfenster der mitscrollenden Wellenform in der Drop-Liste. */
private const val WAVEFORM_WINDOW_MS = 8_000L

/** Engeres Fenster beim Aendern: rund 4 ms pro Pixel fuer das Feinsetzen per Wischen. */
private const val EDIT_WINDOW_MS = 4_000L

/** "1:05.320" — der Drop braucht Millisekunden, nicht nur Sekunden. */
internal fun formatDropTime(ms: Long): String {
    val clamped = ms.coerceAtLeast(0L)
    return "${fmtClock((clamped / 1000).toInt())}.${(clamped % 1000).toString().padStart(3, '0')}"
}

/**
 * Editor fuer die Drops eines Songs (Phase 23, RM-EDIT-01/02).
 *
 * Oben die Wellenform, darunter die erkannten Drops als Liste. Ein Tipp auf
 * einen Drop springt mit der Wiedergabe direkt dorthin. "Drop aendern"
 * wechselt in den Aendern-Modus: die alte Linie wird blass, die neue Position
 * setzt der Nutzer grob mit der Seekbar und genau durch Wischen der
 * Wellenform, die dabei unter der neuen Linie mitlaeuft. "Uebernehmen"
 * schreibt sie in die Liste, gespeichert wird erst mit "Speichern".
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
    var previewStarted by remember(trackId) { mutableStateOf(false) }
    var lastSeekAt by remember(trackId) { mutableLongStateOf(0L) }

    // Aendern-Modus: editOriginal ist die alte Position (null bei einem neuen
    // Drop), candidate die neue. editRange haelt den Abstand zu den Nachbarn.
    var editing by remember(trackId) { mutableStateOf(false) }
    var editOriginal by remember(trackId) { mutableStateOf<Long?>(null) }
    var candidate by remember(trackId) { mutableLongStateOf(0L) }
    var editRange by remember(trackId) { mutableStateOf(0L..0L) }
    // Wischen liefert Bruchteile von Millisekunden; sie werden hier gesammelt.
    var swipePositionMs by remember(trackId) { mutableStateOf(0f) }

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
            if (markers.isNotEmpty()) {
                previewStarted = true
                onStartPreview(trackId, primaryMarker)
            }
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

    fun playFrom(ms: Long) {
        if (previewStarted) {
            onSeekPreview(ms)
        } else {
            previewStarted = true
            onStartPreview(trackId, ms)
        }
    }

    fun startEdit(original: Long?, start: Long) {
        if (durationMs <= 0L) return
        // Ein Marker bleibt zwischen seinen Nachbarn und haelt eine Sekunde
        // Abstand — er kann keinen anderen Drop ueberholen oder verschlucken.
        val others = if (original != null) drops - original else drops
        val lower = others.filter { it <= start }.maxOrNull()?.plus(MIN_DROP_SPACING_MS) ?: 0L
        val upper = others.filter { it > start }.minOrNull()?.minus(MIN_DROP_SPACING_MS) ?: durationMs
        if (upper < lower) return
        editRange = lower..upper.coerceAtMost(durationMs)
        editOriginal = original
        candidate = start.coerceIn(editRange)
        editing = true
        playFrom(candidate)
    }

    fun moveCandidate(newTimeMs: Long) {
        candidate = newTimeMs.coerceIn(editRange)
    }

    fun applyEdit() {
        val original = editOriginal
        val moved = candidate
        drops = ((if (original != null) drops - original else drops) + moved).sorted()
        // Wandert der Haupt-Drop, wandert er mit — sonst zeigte das Feld nach
        // dem Speichern auf einen Zeitpunkt, den es nicht mehr gibt.
        if (original != null && primary == original) primary = moved
        if (primary !in drops) primary = moved
        selected = moved
        editing = false
        editOriginal = null
        playFrom(moved)
    }

    fun cancelEdit() {
        editing = false
        editOriginal = null
        if (selected in drops) playFrom(selected)
    }

    fun removeDrop() {
        if (selected !in drops) return
        val remaining = drops - selected
        drops = remaining
        if (primary == selected) primary = remaining.firstOrNull() ?: 0L
        selected = remaining.minByOrNull { abs(it - selected) } ?: 0L
        if (selected in drops) playFrom(selected)
    }

    fun save() {
        if (!changed || editing) return
        val markers = drops
        val primaryMarker = primary
        scope.launch {
            saveDrops(trackId, markers, primaryMarker)
            savedDrops = markers
            savedPrimary = primaryMarker
            onBack()
        }
    }

    // Liste: das Acht-Sekunden-Fenster folgt dem Playhead. Aendern: ein engeres
    // Fenster steht um die neue Linie, die Wellenform laeuft beim Wischen darunter.
    val windowMs = if (editing) EDIT_WINDOW_MS else WAVEFORM_WINDOW_MS
    val maxWindowStart = (durationMs - windowMs).coerceAtLeast(0L)
    val centerMs = when {
        editing -> candidate
        isPlaying -> playbackPositionMs
        else -> selected
    }
    val windowStart = (centerMs - windowMs / 2).coerceIn(0L, maxWindowStart)
    val windowEnd = (windowStart + windowMs).coerceAtMost(durationMs)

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
                drops = if (editing) drops.filter { it != editOriginal } else drops,
                selected = if (editing) null else selected,
                primary = if (editing) null else primary,
                playheadMs = playbackPositionMs,
                onSelect = { tapped ->
                    if (!editing) {
                        selected = tapped
                        playFrom(tapped)
                    }
                },
                fadedDropMs = if (editing) editOriginal else null,
                editMarkerMs = if (editing) candidate else null,
                dragEnabled = editing,
                onDragStart = { swipePositionMs = candidate.toFloat() },
                // Wischen nach rechts schiebt die Wellenform nach rechts: die
                // Linie in der Mitte landet frueher im Song.
                onDragBy = { deltaMs ->
                    swipePositionMs = (swipePositionMs - deltaMs)
                        .coerceIn(editRange.first.toFloat(), editRange.last.toFloat())
                    moveCandidate(swipePositionMs.roundToLong())
                },
                onDragEnd = { playFrom(candidate) },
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

        if (drops.isNotEmpty() || editing) {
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
                Text(
                    text = formatDropTime(playbackPositionMs),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }

        if (editing) {
            Text(
                text = stringResource(R.string.rest_music_new_drop),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(top = FlowtimerSpacing.sm),
            )
            Text(
                text = formatDropTime(candidate),
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier.testTag("candidate_time"),
            )
            Slider(
                value = candidate.toFloat(),
                onValueChange = { value ->
                    moveCandidate(value.roundToLong())
                    val now = SystemClock.elapsedRealtime()
                    if (now - lastSeekAt >= 100L) {
                        lastSeekAt = now
                        playFrom(candidate)
                    }
                },
                onValueChangeFinished = {
                    lastSeekAt = 0L
                    playFrom(candidate)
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
                    text = fmtClock(0),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                )
                Text(
                    text = fmtClock((durationMs / 1000).toInt()),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                )
            }
            Text(
                text = stringResource(R.string.rest_music_edit_hint),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.TextSecondary,
                modifier = Modifier.padding(top = FlowtimerSpacing.sm),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = FlowtimerSpacing.md),
            ) {
                TextButton(
                    onClick = { cancelEdit() },
                    modifier = Modifier
                        .heightIn(min = FlowtimerSize.touchTarget)
                        .testTag("cancel_edit"),
                ) {
                    Text(stringResource(R.string.rest_music_cancel))
                }
                Spacer(modifier = Modifier.weight(1f))
                Button(
                    onClick = { applyEdit() },
                    shape = FlowtimerRadius.pill,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlowtimerColors.TextDisplay,
                        contentColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                    ),
                    modifier = Modifier
                        .heightIn(min = FlowtimerSize.touchTarget)
                        .testTag("apply_edit"),
                ) {
                    Text(stringResource(R.string.rest_music_apply))
                }
            }
        } else {
            Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
            if (drops.isEmpty()) {
                Text(
                    text = stringResource(R.string.rest_music_no_drops),
                    style = FlowtimerTypography.body,
                    color = FlowtimerColors.TextSecondary,
                )
            } else {
                Text(
                    text = stringResource(R.string.rest_music_list_hint),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    modifier = Modifier.padding(bottom = FlowtimerSpacing.xs),
                )
                drops.forEachIndexed { index, drop ->
                    DropRow(
                        number = index + 1,
                        timeMs = drop,
                        isSelected = drop == selected,
                        isPrimary = drop == primary,
                        onClick = {
                            selected = drop
                            playFrom(drop)
                        },
                        modifier = Modifier.testTag("drop_row_$index"),
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.xs),
                modifier = Modifier.padding(top = FlowtimerSpacing.sm),
            ) {
                TextButton(
                    onClick = { startEdit(selected, selected) },
                    enabled = selected in drops,
                    modifier = Modifier
                        .heightIn(min = FlowtimerSize.touchTarget)
                        .testTag("edit_drop"),
                ) {
                    Text(stringResource(R.string.rest_music_edit_drop))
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
                TextButton(
                    // Ein neuer Drop startet dort, wo gerade gespielt wird.
                    onClick = {
                        val start = if (previewStarted) playbackPositionMs else selected
                        startEdit(null, start)
                    },
                    modifier = Modifier
                        .heightIn(min = FlowtimerSize.touchTarget)
                        .testTag("add_drop"),
                ) {
                    Text(stringResource(R.string.rest_music_add_drop))
                }
            }
        }

        // Kein weight(): die Spalte scrollt, damit der Speichern-Knopf auch auf
        // kleinen Geraeten erreichbar bleibt.
        Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))
        Button(
            onClick = { save() },
            enabled = changed && !editing,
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

/** Eine Zeile der Drop-Liste: Nummer, Haupt-Drop-Kennung und Zeit. */
@Composable
private fun DropRow(
    number: Int,
    timeMs: Long,
    isSelected: Boolean,
    isPrimary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FlowtimerSize.touchTarget)
            .clip(FlowtimerRadius.compact)
            .background(if (isSelected) FlowtimerColors.Surface else Color.Transparent)
            .selectable(selected = isSelected, onClick = onClick)
            .padding(horizontal = FlowtimerSpacing.md),
    ) {
        Text(
            text = stringResource(R.string.rest_music_drop_label, number),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.TextPrimary,
            modifier = Modifier.weight(1f),
        )
        if (isPrimary) {
            Text(
                text = stringResource(R.string.rest_music_primary),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.InterruptRed,
                modifier = Modifier.padding(end = FlowtimerSpacing.sm),
            )
        }
        Text(
            text = formatDropTime(timeMs),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.TextPrimary,
        )
    }
}
