package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.flowtimer.app.R
import com.flowtimer.app.domain.fmtClock
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.restmusic.RestMusicUiState
import com.flowtimer.app.ui.components.FlowtimerCard
import com.flowtimer.app.ui.components.SettingsActionButton
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

/**
 * The rest-music card on the session stage (v4.0, Phase 25).
 *
 * Exactly two text lines in every state, both single-line with ellipsis: the
 * card sits above the preset row, so a state change may not move the layout
 * underneath the user's thumb. The mode badge appears and disappears without
 * changing the height because it is a sibling of the weighted text column.
 *
 * Tap opens the library, long-press opens the mode dialog. Nothing here
 * animates: reduced motion is the resting state, not a fallback (ND-MOTION-03).
 */
@Composable
internal fun RestMusicCard(
    state: RestMusicUiState,
    mode: RestMusicMode,
    fixedTrackTitle: String?,
    onOpenLibrary: () -> Unit,
    onSelectMode: (RestMusicMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showModeDialog by remember { mutableStateOf(false) }

    FlowtimerCard(
        onClick = onOpenLibrary,
        onLongClick = { showModeDialog = true },
        contentPadding = PaddingValues(
            horizontal = FlowtimerSpacing.md,
            vertical = FlowtimerSpacing.sm,
        ),
        modifier = modifier.testTag("rest_music_card"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_music),
                contentDescription = null,
                modifier = Modifier.size(FlowtimerSize.iconSm),
                tint = FlowtimerColors.TextSecondary,
            )
            Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stateHeadline(state),
                    style = FlowtimerTypography.bodyStrong,
                    color = FlowtimerColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stateHint(state),
                    style = FlowtimerTypography.bodySm,
                    color = FlowtimerColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (mode != RestMusicMode.OFF) {
                Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
                Text(
                    text = stringResource(mode.labelRes()).uppercase(),
                    style = FlowtimerTypography.label,
                    color = FlowtimerColors.TextSecondary,
                )
            }
        }
    }

    if (showModeDialog) {
        ModeDialog(
            mode = mode,
            fixedTrackTitle = fixedTrackTitle,
            onSelectMode = {
                onSelectMode(it)
                showModeDialog = false
            },
            onDismiss = { showModeDialog = false },
        )
    }
}

@Composable
private fun ModeDialog(
    mode: RestMusicMode,
    fixedTrackTitle: String?,
    onSelectMode: (RestMusicMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rest_music_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm)) {
                RestMusicMode.entries.forEach { option ->
                    SettingsActionButton(
                        label = stringResource(option.labelRes()),
                        onClick = { onSelectMode(option) },
                        selected = mode == option,
                        enabled = option != RestMusicMode.FIXED || fixedTrackTitle != null,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (option == RestMusicMode.FIXED && fixedTrackTitle == null) {
                        Text(
                            text = stringResource(R.string.rest_music_mode_needs_song),
                            style = FlowtimerTypography.bodySm,
                            color = FlowtimerColors.TextSecondary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = FlowtimerSize.touchTarget),
            ) {
                Text(stringResource(R.string.rest_music_close))
            }
        },
    )
}

@Composable
private fun stateHeadline(state: RestMusicUiState): String = when (state) {
    RestMusicUiState.Off -> stringResource(R.string.rest_music_card_off)
    RestMusicUiState.NoTracks -> stringResource(R.string.rest_music_card_no_track)
    is RestMusicUiState.Playing -> state.title
    is RestMusicUiState.NoFit -> state.title
    is RestMusicUiState.PlaybackFailed -> state.title
}

@Composable
private fun stateHint(state: RestMusicUiState): String = when (state) {
    RestMusicUiState.Off -> stringResource(R.string.rest_music_card_off_hint)
    RestMusicUiState.NoTracks -> stringResource(R.string.rest_music_card_no_track_hint)
    is RestMusicUiState.Playing -> stringResource(
        R.string.rest_music_card_playing,
        fmtClock((state.dropMs / 1000).toInt()),
        fmtClock((state.startMs / 1000).toInt()),
    )
    is RestMusicUiState.NoFit -> stringResource(R.string.rest_music_card_no_fit, state.maxRestSec)
    is RestMusicUiState.PlaybackFailed -> stringResource(R.string.rest_music_card_playback_failed_hint)
}

/** One label per mode, shared by the badge, the dialog and the settings row. */
internal fun RestMusicMode.labelRes(): Int = when (this) {
    RestMusicMode.OFF -> R.string.rest_music_mode_off
    RestMusicMode.FIXED -> R.string.rest_music_mode_fixed
    RestMusicMode.RANDOM -> R.string.rest_music_mode_random
}
