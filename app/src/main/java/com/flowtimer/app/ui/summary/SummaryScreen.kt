package com.flowtimer.app.ui.summary

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Post-session summary (06-01, SUM-01/SUM-02): duration, set count,
 * average rest and the overtime balance as headline stats, plus the
 * per-set log with target-vs-actual rest. Read-only — it renders the
 * finalized row the SessionRecorder wrote before the engine reset.
 */
@Composable
fun SummaryScreen(
    sessionId: String,
    onDone: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    var data by remember { mutableStateOf<SessionWithSets?>(null) }
    LaunchedEffect(sessionId) {
        data = app.database.sessionDao().sessionWithSets(sessionId)
    }
    val session = data ?: return // finalize is async — show nothing until the row exists

    val durationSec = ((session.session.endedAt ?: session.session.dateMs) - session.session.dateMs) / 1000L
    val sets = session.sets
    val avgRestSec = sets
        .filter { it.restTargetSeconds > 0 }
        .map { it.restActualSeconds }
        .takeIf { it.isNotEmpty() }
        ?.average()
        ?.roundToInt()
        ?: 0
    val totalOvertimeSec = sets.sumOf { it.overtimeSeconds }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlowtimerSpacing.lg, vertical = FlowtimerSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.summary_title),
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.Ink,
        )
        Text(
            text = session.session.name,
            style = FlowtimerTypography.caption,
            color = FlowtimerColors.InkMuted,
        )

        Spacer(modifier = Modifier.height(FlowtimerSpacing.lg))

        // Headline stats on a white glass card (UAT: same light glass
        // language as the Verlauf tab, replacing the black ink surface;
        // rectangular card radius like the history list — not a pill).
        GlassSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = FlowtimerRadius.card,
            surfaceAlpha = 0.72f,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(FlowtimerSpacing.md),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlowtimerSpacing.xl, vertical = FlowtimerSpacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatCell(
                        label = stringResource(R.string.summary_duration),
                        value = formatDuration(durationSec),
                    )
                    StatCell(
                        label = stringResource(R.string.summary_sets),
                        value = sets.size.toString(),
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlowtimerSpacing.xl)
                        .padding(bottom = FlowtimerSpacing.lg),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StatCell(
                        label = stringResource(R.string.summary_avg_rest),
                        value = stringResource(R.string.summary_seconds_short, avgRestSec),
                    )
                    StatCell(
                        label = stringResource(R.string.summary_overtime),
                        value = stringResource(R.string.summary_seconds_short, totalOvertimeSec),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

        Text(
            text = stringResource(R.string.summary_set_log),
            style = FlowtimerTypography.smallLabel,
            color = FlowtimerColors.InkMuted,
            modifier = Modifier
                .align(Alignment.Start)
                .padding(horizontal = FlowtimerSpacing.base),
        )

        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

        sets.forEach { set ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlowtimerSpacing.base)
                    .padding(vertical = FlowtimerSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.summary_set_row,
                            set.setIndex,
                            set.restTargetSeconds,
                            set.restActualSeconds,
                        ),
                        style = FlowtimerTypography.body,
                        color = FlowtimerColors.Ink,
                    )
                    Text(
                        text = if (set.trigger == "SENSOR") {
                            stringResource(R.string.summary_trigger_sensor)
                        } else {
                            stringResource(R.string.summary_trigger_manual)
                        },
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.InkMuted,
                    )
                }
                if (set.overtimeSeconds > 0) {
                    Box(
                        modifier = Modifier
                            .background(FlowtimerColors.AccentLime, CircleShape)
                            .padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.xs),
                    ) {
                        Text(
                            text = stringResource(R.string.summary_overtime_badge, set.overtimeSeconds),
                            style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
                            color = FlowtimerColors.Ink,
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xxl))

        PrimaryButton(
            text = stringResource(R.string.summary_done),
            onClick = onDone,
        )
    }
}

@Composable
private fun StatCell(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = FlowtimerTypography.smallLabel,
            color = FlowtimerColors.InkMuted,
        )
        Text(
            text = value,
            style = FlowtimerTypography.h1,
            color = FlowtimerColors.Ink,
        )
    }
}

private fun formatDuration(seconds: Long): String {
    val minutes = TimeUnit.SECONDS.toMinutes(seconds)
    val secs = seconds - TimeUnit.MINUTES.toSeconds(minutes)
    return "%d:%02d".format(minutes, secs)
}
