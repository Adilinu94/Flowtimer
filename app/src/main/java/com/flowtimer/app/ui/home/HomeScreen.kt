package com.flowtimer.app.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.Best
import com.flowtimer.app.domain.LoggedSet
import com.flowtimer.app.domain.SessionRecord
import com.flowtimer.app.domain.bestFor
import com.flowtimer.app.domain.fmtDur
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.domain.fmtW
import com.flowtimer.app.domain.streakCount
import com.flowtimer.app.domain.weekAgg
import com.flowtimer.app.domain.weekStartLocal
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Calendar
import java.util.Locale

private val HOME_DATE = DateTimeFormatter.ofPattern("EEEE, d. MMMM", Locale.GERMAN)

/** German muscle groups (same order as the exercise filter chips). */
private val MUSCLES = listOf("Brust", "Rücken", "Beine", "Schultern", "Arme", "Core", "Gesäß")
private val DAY_LABELS = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")

/**
 * Home (Heute) — the start screen, ported from GetFitPro's HomeScreen layout
 * (header + hero + streak strip + stat row + "browse by muscle") into the
 * Flowtimer design: BentoInk hero box with lime accents, glass streak/stats,
 * Satoshi type. German labels; no profile name and no intensity/RPE.
 */
@Composable
fun HomeScreen(
    onOpenExercise: (String) -> Unit,
    onGoExercises: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: HomeViewModel = viewModel { HomeViewModel(app.database) }
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val setLogs by viewModel.setLogs.collectAsStateWithLifecycle()

    val now = remember { System.currentTimeMillis() }
    val cal = remember { Calendar.getInstance() }
    val hour = cal.get(Calendar.HOUR_OF_DAY)
    val greeting = when {
        hour < 12 -> "Guten Morgen"
        hour < 18 -> "Guten Tag"
        else -> "Guten Abend"
    }
    val dateText = remember(now) {
        Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).format(HOME_DATE)
    }
    val todayIdx = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7

    val week = weekAgg(
        sessions.map {
            SessionRecord(it.id, it.dateMs, it.name, it.durationSec, it.totalSets, it.volumeKg, it.prs)
        },
        weekStartLocal(now),
    )
    val streak = streakCount(sessions.map { it.dateMs }, now, ZoneId.systemDefault())
    val counts = remember(exercises) { exercises.groupingBy { it.muscle }.eachCount() }
    val lastByExercise = remember(setLogs) {
        setLogs.groupBy { it.exerciseId }.mapValues { (_, v) -> v.maxByOrNull { it.dateMs } }
    }
    val bestByExercise = remember(setLogs) {
        setLogs.groupBy { it.exerciseId }.mapValues { (_, v) ->
            bestFor(v.map { LoggedSet(it.exerciseId, it.weightKg, it.reps, it.dateMs) })
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 6.dp, bottom = 24.dp),
    ) {
        // header
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = greeting,
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.InkMuted,
                )
                Text(
                    text = dateText,
                    style = FlowtimerTypography.h2,
                    color = FlowtimerColors.TextPrimary,
                )
            }
            GlassSurface(
                shape = FlowtimerRadius.pill,
                surfaceAlpha = 0.5f,
                modifier = Modifier
                    .size(48.dp)
                    .clickable(onClick = onOpenSettings),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = "Einstellungen",
                    tint = FlowtimerColors.TextPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        HeroCard(onStart = onGoExercises)

        Spacer(Modifier.height(16.dp))
        StreakStrip(streak = streak, dayHit = week.dayHit, todayIdx = todayIdx)

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(week.workouts.toString(), "Workouts", Modifier.weight(1f))
            StatCard(fmtDur(week.durationSec), "Zeit", Modifier.weight(1f))
            StatCard(fmtVol(week.totalVolumeKg), "Volumen kg", Modifier.weight(1f))
        }

        // Deine Übungen — last weight × reps per exercise, PR highlighted
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Deine Übungen",
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = "Alle",
                style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onGoExercises),
            )
        }
        if (exercises.isEmpty()) {
            Text(
                text = "Noch keine Übungen — leg deine erste an.",
                style = FlowtimerTypography.body,
                color = FlowtimerColors.InkMuted,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(FlowtimerRadius.pill)
                    .background(FlowtimerColors.AccentLime)
                    .clickable(onClick = onGoExercises)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = "Übung anlegen",
                    style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = FlowtimerColors.OnPrimary,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                exercises.forEach { ex ->
                    ExerciseCard(
                        name = ex.name,
                        muscle = ex.muscle,
                        last = lastByExercise[ex.id],
                        best = bestByExercise[ex.id],
                        onClick = { onOpenExercise(ex.id) },
                    )
                }
            }
        }

        // categories
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Nach Muskelgruppe",
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = "Alle",
                style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.TextPrimary,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onGoExercises),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MUSCLES.forEach { muscle ->
                CategoryCard(muscle, counts[muscle] ?: 0, onClick = onGoExercises)
            }
        }
    }
}

@Composable
private fun HeroCard(onStart: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FlowtimerRadius.card)
            .background(FlowtimerColors.BentoInk)
            .padding(22.dp),
    ) {
        Text(
            text = "HEUTE · BEREIT",
            style = FlowtimerTypography.smallLabel,
            color = FlowtimerColors.AccentLime,
        )
        Text(
            text = "Freies Training",
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.PureWhite,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = "Wähle eine Übung und leg los",
            style = FlowtimerTypography.body,
            color = FlowtimerColors.PureWhite.copy(alpha = 0.72f),
            modifier = Modifier.padding(top = 3.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
                .height(52.dp)
                .clip(FlowtimerRadius.md)
                .background(FlowtimerColors.AccentLime)
                .clickable(onClick = onStart),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = null,
                // OnPrimary: lime is identical in both schemes, so content on
                // it must stay dark — TextPrimary flips to near-white.
                tint = FlowtimerColors.OnPrimary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Training starten",
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.OnPrimary,
            )
        }
    }
}

@Composable
private fun StreakStrip(streak: Int, dayHit: BooleanArray, todayIdx: Int) {
    GlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = FlowtimerRadius.card,
    ) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$streak-Tage-Streak",
                    style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = FlowtimerColors.TextPrimary,
                )
                Text(
                    text = "Diese Woche",
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.InkMuted,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                DAY_LABELS.forEachIndexed { i, label ->
                    val done = dayHit.getOrElse(i) { false }
                    val today = i == todayIdx
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(7.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(FlowtimerRadius.pill)
                                .background(
                                    when {
                                        done -> FlowtimerColors.AccentLime
                                        today -> FlowtimerColors.LimeSoft.copy(alpha = 0.35f)
                                        else -> FlowtimerColors.CardSurface
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = FlowtimerColors.OnPrimary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = FlowtimerTypography.smallLabel.copy(fontSize = 10.5.sp),
                            color = if (today) FlowtimerColors.TextPrimary else FlowtimerColors.InkMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatCard(value: String, label: String, modifier: Modifier = Modifier) {
    GlassSurface(
        modifier = modifier,
        shape = FlowtimerRadius.card,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = FlowtimerTypography.h2,
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = label,
                style = FlowtimerTypography.smallLabel,
                color = FlowtimerColors.InkMuted,
            )
        }
    }
}

@Composable
private fun CategoryCard(name: String, count: Int, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(120.dp)
            .height(96.dp)
            .clip(FlowtimerRadius.lg)
            .background(FlowtimerColors.Surface.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(FlowtimerRadius.pill)
                .background(FlowtimerColors.AccentLime),
        )
        Column {
            Text(
                text = name,
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = "$count Übungen",
                style = FlowtimerTypography.smallLabel,
                color = FlowtimerColors.InkMuted,
            )
        }
    }
}

@Composable
private fun ExerciseCard(name: String, muscle: String, last: SetLogEntity?, best: Best?, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clip(FlowtimerRadius.card)
            .background(FlowtimerColors.CardSurface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = muscle,
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.InkMuted,
            )
        }
        Text(
            text = if (last != null) "${fmtW(last.weightKg)} kg × ${last.reps}" else "—",
            style = FlowtimerTypography.bodyLarge,
            color = if (last != null) FlowtimerColors.TextPrimary else FlowtimerColors.InkMuted,
        )
        if (best != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(FlowtimerRadius.pill)
                    .background(FlowtimerColors.AccentLime)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "PR",
                    style = FlowtimerTypography.smallLabel.copy(fontWeight = FontWeight.Bold),
                    color = FlowtimerColors.OnPrimary,
                )
            }
        }
    }
}
