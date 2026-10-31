package com.flowtimer.app.ui.restmusic

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.restmusic.AnalysisState
import com.flowtimer.app.restmusic.DropTimes
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.restmusic.RestMusicSettings
import com.flowtimer.app.restmusic.TrackImportException
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.audio.AnalysisLimits
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Rest-music library (v4.0, phases 22–23). Phase 23 owns analysis: an imported
 * song appears as a row immediately, the decoder runs in the background, and
 * the row reports whether it is running, failed, waiting or analysed. A row
 * with a finished analysis opens the drop editor.
 *
 * Import goes through `OpenMultipleDocuments`: every picked file is a separate
 * row, so importing an album is one picker visit, not eight (N4).
 */
@Composable
fun RestMusicLibraryScreen(onBack: () -> Unit, onOpenTrack: (Long) -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FlowtimerApp
    val repository = app.restTrackRepository
    val runner = app.restMusicAnalysisRunner
    val settings = app.restMusicSettings
    val tracks by remember(repository) { repository.observeAll() }
        .collectAsStateWithLifecycle(emptyList())
    val states by runner.states.collectAsStateWithLifecycle()
    val fixedTrackId by settings.trackId.collectAsStateWithLifecycle(
        initialValue = RestMusicSettings.NO_TRACK,
    )
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<RestTrackEntity?>(null) }
    var importFailure by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                var failure: String? = null
                uris.forEach { uri ->
                    try {
                        val track = repository.import(uri)
                        runner.enqueue(track.id)
                    } catch (e: TrackImportException) {
                        failure = failure ?: e.reason ?: IMPORT_FAILURE_GENERIC
                    } catch (_: Throwable) {
                        failure = failure ?: IMPORT_FAILURE_GENERIC
                    }
                }
                importFailure = failure
            }
        }
    }
    val openPicker = { picker.launch(arrayOf("audio/*")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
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
                text = stringResource(R.string.rest_music_title),
                style = FlowtimerTypography.heading,
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = FlowtimerSpacing.sm)
                    .semantics { heading() },
            )
            IconButton(onClick = openPicker) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.rest_music_import),
                    tint = FlowtimerColors.TextPrimary,
                )
            }
        }

        if (importFailure != null) {
            Text(
                text = importFailureText(importFailure),
                style = FlowtimerTypography.bodySm,
                color = FlowtimerColors.Danger,
                modifier = Modifier.padding(bottom = FlowtimerSpacing.sm),
            )
        }

        if (tracks.isEmpty()) {
            EmptyLibrary(onImport = openPicker)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md)) {
                items(tracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        state = states[track.id],
                        isFixed = track.id == fixedTrackId,
                        onOpen = { onOpenTrack(track.id) },
                        onAnalyse = { runner.enqueue(track.id) },
                        onSetFixed = {
                            scope.launch {
                                // Two writes, one coroutine: persisting the song
                                // without switching the mode would be an action
                                // without an audible consequence.
                                settings.saveTrackId(track.id)
                                settings.saveMode(RestMusicMode.FIXED)
                            }
                        },
                        onDelete = { pendingDelete = track },
                    )
                }
                item { Spacer(modifier = Modifier.height(FlowtimerSpacing.xl)) }
            }
        }
    }

    pendingDelete?.let { track ->
        DeleteDialog(
            track = track,
            onDismiss = { pendingDelete = null },
            onConfirm = {
                pendingDelete = null
                scope.launch {
                    repository.remove(track.id)
                    runner.forget(track.id)
                }
            },
        )
    }
}

@Composable
private fun TrackRow(
    track: RestTrackEntity,
    state: AnalysisState?,
    isFixed: Boolean,
    onOpen: () -> Unit,
    onAnalyse: () -> Unit,
    onSetFixed: () -> Unit,
    onDelete: () -> Unit,
) {
    val analysed = track.analysisVersion == RestTrackEntity.ANALYSIS_CURRENT
    val failed = state is AnalysisState.Failed || track.analysisVersion == RestTrackEntity.ANALYSIS_FAILED
    val running = state is AnalysisState.Queued || state is AnalysisState.Running
    val duration = fmtClock((track.durationMs / 1000).toInt())

    val status = when {
        state is AnalysisState.Running ->
            stringResource(R.string.rest_music_analysing, (state.progress * 100).roundToInt().coerceIn(0, 100))
        state is AnalysisState.Queued -> stringResource(R.string.rest_music_analysing, 0)
        state is AnalysisState.Failed -> failureText(state.reason)
        track.analysisVersion == RestTrackEntity.ANALYSIS_FAILED -> failureText(null)
        analysed -> analysedText(track, duration)
        else -> stringResource(R.string.rest_music_not_analysed, duration)
    }

    Surface(shape = FlowtimerRadius.card, color = FlowtimerColors.Surface) {
        Row(
            modifier = Modifier
                // Nur eine fertig analysierte Zeile hat einen Editor.
                .clickable(enabled = analysed && !running, onClick = onOpen)
                .padding(
                    start = FlowtimerSpacing.md,
                    end = FlowtimerSpacing.sm,
                    top = FlowtimerSpacing.md,
                    bottom = FlowtimerSpacing.md,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = FlowtimerTypography.body,
                    color = FlowtimerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status,
                    style = FlowtimerTypography.bodySm,
                    color = if (failed) FlowtimerColors.Danger else FlowtimerColors.TextSecondary,
                )
            }
            if (isFixed) {
                Text(
                    text = stringResource(R.string.rest_music_active).uppercase(),
                    style = FlowtimerTypography.label,
                    color = FlowtimerColors.TextPrimary,
                    modifier = Modifier.padding(horizontal = FlowtimerSpacing.sm),
                )
            } else if (analysed && !running) {
                IconButton(onClick = onSetFixed) {
                    Icon(
                        painter = painterResource(R.drawable.ic_check),
                        contentDescription = stringResource(R.string.rest_music_set_fixed),
                        tint = FlowtimerColors.TextSecondary,
                    )
                }
            }
            when {
                !running && !analysed && track.analysisVersion != RestTrackEntity.ANALYSIS_FAILED -> {
                    TextButton(onClick = onAnalyse) {
                        Text(
                            stringResource(
                                if (track.analysisVersion == RestTrackEntity.ANALYSIS_UNANALYSED) {
                                    R.string.rest_music_analyse
                                } else {
                                    // Version 1 hatte die Vollspalten-Wellenform;
                                    // der neue Builder braucht einen neuen Lauf.
                                    R.string.rest_music_reanalyse
                                },
                            ),
                        )
                    }
                }
                !running && track.analysisVersion == RestTrackEntity.ANALYSIS_FAILED -> {
                    TextButton(onClick = onAnalyse) {
                        Text(stringResource(R.string.rest_music_reanalyse))
                    }
                }
                analysed && !running -> {
                    IconButton(onClick = onOpen) {
                        Icon(
                            painter = painterResource(R.drawable.ic_next),
                            contentDescription = stringResource(R.string.rest_music_edit),
                            tint = FlowtimerColors.TextSecondary,
                        )
                    }
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = stringResource(R.string.rest_music_delete_confirm),
                    tint = FlowtimerColors.TextSecondary,
                )
            }
        }
    }
}

private const val IMPORT_FAILURE_GENERIC = "generic"

/**
 * Import failures carry an [AnalysisLimits] code when the duration was the
 * problem. The UI names that limit; everything else (unreadable source,
 * decoder refusal) stays on the general message.
 */
@Composable
internal fun importFailureText(reason: String?): String = when (reason) {
    AnalysisLimits.TOO_SHORT -> stringResource(
        R.string.rest_music_too_short,
        (AnalysisLimits.MIN_DURATION_MS / 1000).toInt(),
    )
    AnalysisLimits.TOO_LONG -> stringResource(
        R.string.rest_music_too_long,
        (AnalysisLimits.MAX_DURATION_MS / 60_000).toInt(),
    )
    else -> stringResource(R.string.rest_music_import_failed)
}

@Composable
private fun failureText(reason: String?): String = when (reason) {
    AnalysisLimits.TOO_SHORT -> stringResource(
        R.string.rest_music_too_short,
        (AnalysisLimits.MIN_DURATION_MS / 1000).toInt(),
    )
    AnalysisLimits.TOO_LONG -> stringResource(
        R.string.rest_music_too_long,
        (AnalysisLimits.MAX_DURATION_MS / 60_000).toInt(),
    )
    else -> stringResource(R.string.rest_music_analysis_failed)
}

@Composable
private fun analysedText(track: RestTrackEntity, duration: String): String {
    val dropCount = DropTimes.parse(track.dropsMsCsv).size
    if (dropCount == 0) return "$duration · ${stringResource(R.string.rest_music_no_drops)}"
    val drops = pluralStringResource(R.plurals.rest_music_drop_count, dropCount, dropCount)
    return "$duration · $drops · ${fmtClock((track.primaryDropMs / 1000).toInt())}"
}

@Composable
private fun EmptyLibrary(onImport: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FlowtimerSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.rest_music_empty_title),
            style = FlowtimerTypography.heading,
            color = FlowtimerColors.TextPrimary,
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.rest_music_empty_body),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.TextSecondary,
        )
        Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))
        Box(
            modifier = Modifier
                .background(FlowtimerColors.TextDisplay, FlowtimerRadius.pill)
                .clickable(onClick = onImport)
                .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.rest_music_import).uppercase(),
                style = FlowtimerTypography.action,
                color = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
            )
        }
    }
}

@Composable
private fun DeleteDialog(
    track: RestTrackEntity,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rest_music_delete_title)) },
        text = { Text(stringResource(R.string.rest_music_delete_body, track.title)) },
        // Same weighting as the settings wipe: the safe path keeps the strong
        // slot, the destructive one sits behind a red outline.
        confirmButton = {
            Button(
                onClick = onDismiss,
                shape = FlowtimerRadius.pill,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FlowtimerColors.TextDisplay,
                    contentColor = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                ),
            ) {
                Text(
                    text = stringResource(R.string.settings_delete_cancel).uppercase(),
                    style = FlowtimerTypography.action,
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(contentColor = FlowtimerColors.Danger),
                modifier = Modifier
                    .heightIn(min = FlowtimerSize.touchTarget)
                    .border(FlowtimerSize.strokeThin, FlowtimerColors.InterruptRed, FlowtimerRadius.pill),
            ) {
                Text(
                    text = stringResource(R.string.rest_music_delete_confirm).uppercase(),
                    style = FlowtimerTypography.action,
                )
            }
        },
    )
}
