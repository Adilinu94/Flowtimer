package com.flowtimer.app.ui.restmusic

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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.restmusic.DropTimes
import com.flowtimer.app.restmusic.WaveformCodec
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Mindestabstand zweier Marker zueinander (Plan: 1 s). */
private const val MIN_DROP_SPACING_MS = 1_000L

/** Schrittweite der Nudge-Buttons (T-23-05). */
private const val NUDGE_STEP_MS = 10L

/**
 * Editor fuer die Drops eines Songs (Phase 23, RM-EDIT-01/02).
 *
 * Vorhoeren spielt drei Sekunden vor dem gewaehlten Drop los (Phase 24); einen
 * Zoom gibt es weiterhin nicht (N2). Hier wird markiert, verschoben, gehoert und
 * gespeichert — die Waveform ist dabei die einzige Zeitleiste.
 */
@Composable
fun RestTrackEditorScreen(trackId: Long, onBack: () -> Unit) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    RestTrackEditorContent(
        trackId = trackId,
        onBack = onBack,
        loadTrack = app.restTrackRepository::track,
        saveDrops = app.restTrackRepository::saveDrops,
        onPreview = app.restMusicOrchestrator::preview,
        onStopPreview = app.restMusicOrchestrator::stopPreview,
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
    onPreview: (Long, Long) -> Unit = { _, _ -> },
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
        }
        loading = false
    }

    val entity = track
    val durationMs = entity?.durationMs ?: 0L
    val changed = entity != null && (drops != savedDrops || primary != savedPrimary)
    val peaks = remember(entity) {
        entity?.waveform?.takeIf { it.isNotEmpty() }?.let(WaveformCodec::decode) ?: emptyList()
    }

    fun move(deltaMs: Long) {
        if (selected !in drops || durationMs <= 0L) return
        val moved = (selected + deltaMs).coerceIn(0L, durationMs)
        if (moved == selected) return
        val wasPrimary = primary == selected
        drops = drops.map { if (it == selected) moved else it }.distinct().sorted()
        // Wandert der Haupt-Drop, wandert er mit — sonst zeigte das Feld nach
        // dem Speichern auf einen Zeitpunkt, den es nicht mehr gibt.
        if (wasPrimary) primary = moved
        selected = moved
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
        WaveformCanvas(
            peaks = peaks,
            durationMs = durationMs,
            drops = drops,
            selected = selected,
            primary = primary,
            onSelect = { selected = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp)
                .testTag("waveform"),
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

        if (drops.isEmpty()) {
            Text(
                text = stringResource(R.string.rest_music_no_drops),
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextSecondary,
            )
        } else {
            Text(
                text = "$selected ms · ${fmtClock((selected / 1000).toInt())}",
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
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
            verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.xs),
        ) {
            TextButton(
                onClick = { move(-NUDGE_STEP_MS) },
                enabled = selected in drops,
                modifier = Modifier
                    .heightIn(min = FlowtimerSize.touchTarget)
                    .testTag("nudge_earlier"),
            ) {
                Text(stringResource(R.string.rest_music_nudge_earlier))
            }
            TextButton(
                onClick = { move(NUDGE_STEP_MS) },
                enabled = selected in drops,
                modifier = Modifier
                    .heightIn(min = FlowtimerSize.touchTarget)
                    .testTag("nudge_later"),
            ) {
                Text(stringResource(R.string.rest_music_nudge_later))
            }
            // Kein Toggle: das Vorhoeren endet nach 4,5 s von selbst.
            TextButton(
                onClick = { onPreview(trackId, selected) },
                enabled = selected in drops,
                modifier = Modifier
                    .heightIn(min = FlowtimerSize.touchTarget)
                    .testTag("preview"),
            ) {
                Text(stringResource(R.string.rest_music_preview))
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
