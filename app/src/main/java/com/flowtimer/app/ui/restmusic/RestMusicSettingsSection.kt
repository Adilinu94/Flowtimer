package com.flowtimer.app.ui.restmusic

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.flowtimer.app.R
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.restmusic.RestMusicSettings
import com.flowtimer.app.ui.components.SettingsActionButton
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

private const val LATENCY_STEP_MS = 10

/**
 * The rest-music block in the settings (v4.0, Phase 25). Values in, callbacks
 * out: the caller owns the DataStore write, so this composable has no player
 * and no persistence of its own.
 *
 * Bauplan §9.4 asks for a −200…+200 ms slider. This is a ±10 ms stepper
 * instead: the design contract wants `<` value `>` steppers for numbers, and a
 * 400 ms slider cannot be hit with 10 ms precision. Range, clamping and the
 * explanatory hint stay as specified.
 */
@Composable
internal fun ColumnScope.RestMusicSettingsContent(
    mode: RestMusicMode,
    onModeSelected: (RestMusicMode) -> Unit,
    trackTitle: String?,
    trackCount: Int,
    latencyOffsetMs: Int,
    onLatencyChanged: (Int) -> Unit,
    onOpenLibrary: () -> Unit,
) {
    Text(
        text = stringResource(R.string.rest_music_hint),
        style = FlowtimerTypography.bodySm,
        color = FlowtimerColors.TextSecondary,
        modifier = Modifier.padding(bottom = FlowtimerSpacing.md),
    )

    Row(
        horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        modifier = Modifier.fillMaxWidth(),
    ) {
        RestMusicMode.entries.forEach { option ->
            SettingsActionButton(
                label = stringResource(option.labelRes()),
                onClick = { onModeSelected(option) },
                selected = mode == option,
                modifier = Modifier.weight(1f),
            )
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FlowtimerSize.touchTarget),
    ) {
        Text(
            // Deliberately not "Fester Song": that is the segment label right
            // above it, and a screen reader would announce it twice.
            text = stringResource(R.string.rest_music_fixed_track).uppercase(),
            style = FlowtimerTypography.label,
            color = FlowtimerColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = trackTitle ?: stringResource(R.string.rest_music_no_fixed_song),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = FlowtimerSize.touchTarget),
    ) {
        Text(
            text = stringResource(R.string.rest_music_latency).uppercase(),
            style = FlowtimerTypography.label,
            color = FlowtimerColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = {
                onLatencyChanged(
                    (latencyOffsetMs - LATENCY_STEP_MS)
                        .coerceAtLeast(RestMusicSettings.MIN_OFFSET_MS),
                )
            },
            enabled = latencyOffsetMs > RestMusicSettings.MIN_OFFSET_MS,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = FlowtimerColors.TextSecondary,
                disabledContentColor = FlowtimerColors.TextDisabled,
            ),
            modifier = Modifier.size(FlowtimerSize.touchTarget),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_minus),
                contentDescription = stringResource(R.string.rest_music_latency_less),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.widthIn(min = FlowtimerSpacing.xxxxl),
        ) {
            Text(
                // The sign only appears for a positive value: "+0 ms" reads
                // like a setting the user cannot undo.
                text = (if (latencyOffsetMs > 0) "+" else "") +
                    stringResource(R.string.rest_music_latency_value, latencyOffsetMs),
                style = FlowtimerTypography.bodyStrong,
                color = FlowtimerColors.TextPrimary,
            )
        }
        IconButton(
            onClick = {
                onLatencyChanged(
                    (latencyOffsetMs + LATENCY_STEP_MS)
                        .coerceAtMost(RestMusicSettings.MAX_OFFSET_MS),
                )
            },
            enabled = latencyOffsetMs < RestMusicSettings.MAX_OFFSET_MS,
            colors = IconButtonDefaults.iconButtonColors(
                contentColor = FlowtimerColors.TextSecondary,
                disabledContentColor = FlowtimerColors.TextDisabled,
            ),
            modifier = Modifier.size(FlowtimerSize.touchTarget),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_add),
                contentDescription = stringResource(R.string.rest_music_latency_more),
            )
        }
    }

    Text(
        text = stringResource(R.string.rest_music_latency_hint),
        style = FlowtimerTypography.bodySm,
        color = FlowtimerColors.TextSecondary,
    )

    Spacer(modifier = Modifier.height(FlowtimerSpacing.sm))

    OutlinedButton(
        onClick = onOpenLibrary,
        shape = FlowtimerRadius.pill,
        border = BorderStroke(
            width = FlowtimerSize.strokeThin,
            brush = SolidColor(FlowtimerColors.TextPrimary),
        ),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = FlowtimerColors.TextPrimary,
        ),
        contentPadding = PaddingValues(
            horizontal = FlowtimerSpacing.md,
            vertical = FlowtimerSpacing.sm,
        ),
        modifier = Modifier.heightIn(min = FlowtimerSize.touchTarget),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_music),
            contentDescription = null,
            modifier = Modifier.size(FlowtimerSize.iconSm),
        )
        Spacer(modifier = Modifier.width(FlowtimerSpacing.sm))
        Text(
            text = stringResource(R.string.rest_music_open).uppercase(),
            style = FlowtimerTypography.action,
        )
    }
    Text(
        text = pluralStringResource(
            R.plurals.rest_music_library_count,
            trackCount,
            trackCount,
        ),
        style = FlowtimerTypography.bodySm,
        color = FlowtimerColors.TextSecondary,
        modifier = Modifier.padding(top = FlowtimerSpacing.sm),
    )
}
