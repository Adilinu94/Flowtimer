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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import kotlinx.coroutines.launch

/**
 * Rest-music library (v4.0, Phase 22). Phase 22 owns only the shelf: import,
 * list, delete. There is deliberately no track picker for the pause and no
 * waveform/drop editor — those are Phase 25 and Phase 24.
 *
 * Import goes through `OpenDocument`, so the system picker grants a one-shot
 * read URI and the app needs no runtime storage permission (E8).
 */
@Composable
fun RestMusicLibraryScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repository = (context.applicationContext as FlowtimerApp).restTrackRepository
    val tracks by remember(repository) { repository.observeAll() }
        .collectAsStateWithLifecycle(emptyList())
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<RestTrackEntity?>(null) }
    var importFailed by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                importFailed = try {
                    repository.import(uri)
                    false
                } catch (_: Throwable) {
                    true
                }
            }
        }
    }
    val openPicker = { picker.launch(arrayOf("audio/*")) }

    Column(
        modifier = Modifier
            .fillMaxSize()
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

        if (importFailed) {
            Text(
                text = stringResource(R.string.rest_music_import_failed),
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
                    TrackRow(track = track, onDelete = { pendingDelete = track })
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
                scope.launch { repository.remove(track.id) }
            },
        )
    }
}

@Composable
private fun TrackRow(track: RestTrackEntity, onDelete: () -> Unit) {
    val duration = fmtClock((track.durationMs / 1000).toInt())
    Surface(shape = FlowtimerRadius.card, color = FlowtimerColors.Surface) {
        Row(
            modifier = Modifier.padding(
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
                    text = if (track.analysisVersion < RestTrackEntity.ANALYSIS_CURRENT) {
                        stringResource(R.string.rest_music_not_analysed, duration)
                    } else {
                        duration
                    },
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                )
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
