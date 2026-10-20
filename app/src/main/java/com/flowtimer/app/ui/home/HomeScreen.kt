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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.domain.AppDateFormats
import com.flowtimer.app.domain.Best
import com.flowtimer.app.domain.MUSCLE_KEYS
import com.flowtimer.app.domain.fmtDur
import com.flowtimer.app.domain.fmtVol
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.StreakWeekCard
import com.flowtimer.app.ui.components.muscleLabel
import com.flowtimer.app.ui.components.weightRepsText
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.util.Locale

/**
 * Home (Heute) — the start screen: header + hero + streak strip + stat row +
 * "browse by muscle" in the Nothing dark system (white signal, Grotesk/Mono/
 * Doto type). German labels; no profile name and no intensity/RPE.
 *
 * Every label comes from `strings.xml` (this screen used to be the one place
 * that hardcoded German literals, including a `contentDescription`), and every
 * number comes precomputed from [HomeViewModel] instead of being reduced inside
 * the composition.
 */
@Composable
fun HomeScreen(
    onOpenExercise: (String) -> Unit,
    onGoExercises: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val viewModel: HomeViewModel = viewModel { HomeViewModel(app.database) }
    val state by viewModel.state.collectAsStateWithLifecycle()

    val dateText = remember(state.today) { state.today.format(AppDateFormats.current().longDate) }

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
            // The date is the only header line left: the greeting was removed
            // on 2026-10-19 (user decision), and a date is context, not a
            // headline. The mono label carries it the Nothing way — quiet,
            // small, one line — instead of a 24 sp title that competed with
            // the hero card right below it.
            Text(
                text = dateText.uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextSecondary,
            )
            // The gear is a plain glyph. It used to sit on a glass disc, which
            // was a second surface next to the cards below and read as a
            // floating button instead of an icon.
            Box(
                modifier = Modifier
                    .size(FlowtimerSize.touchTarget)
                    .clickable(onClick = onOpenSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    // Reuses the settings title: a second "Einstellungen"
                    // literal in the code was the one string on this screen
                    // that never reached strings.xml.
                    contentDescription = stringResource(R.string.settings_title),
                    tint = FlowtimerColors.TextPrimary,
                    modifier = Modifier.size(FlowtimerSize.iconMd),
                )
            }
        }

        HeroCard(onStart = onGoExercises)

        Spacer(Modifier.height(16.dp))
        StreakWeekCard(streak = state.streak, today = state.today, sessionDays = state.sessionDays)

        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard(
                value = state.week.workouts.toString(),
                // "1 WORKOUTS" was wrong: the label is now a plural that
                // agrees with the number above it.
                label = pluralStringResource(
                    R.plurals.home_stat_workouts,
                    state.week.workouts,
                ).uppercase(),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                value = fmtDur(state.week.durationSec),
                label = stringResource(R.string.home_stat_time),
                modifier = Modifier.weight(1f),
            )
            StatCard(
                value = fmtVol(state.week.totalVolumeKg),
                label = stringResource(R.string.home_stat_volume),
                modifier = Modifier.weight(1f),
            )
        }

        // Deine Übungen — last weight × reps per exercise, PR highlighted
        SectionHeader(
            title = stringResource(R.string.home_your_exercises),
            actionLabel = stringResource(R.string.home_all),
            onAction = onGoExercises,
        )
        if (state.exercises.isEmpty()) {
            Text(
                text = stringResource(R.string.home_no_exercises),
                style = FlowtimerTypography.body,
                color = FlowtimerColors.TextSecondary,
            )
            Spacer(Modifier.height(12.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(FlowtimerRadius.pill)
                    .background(FlowtimerColors.TextDisplay)
                    .clickable(onClick = onGoExercises)
                    .padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(
                    text = stringResource(R.string.home_create_exercise).uppercase(),
                    style = FlowtimerTypography.action,
                    color = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.exercises.forEach { ex ->
                    ExerciseCard(
                        name = ex.name,
                        muscle = ex.muscle,
                        last = state.lastByExercise[ex.id],
                        best = state.bestByExercise[ex.id],
                        onClick = { onOpenExercise(ex.id) },
                    )
                }
            }
        }

        // categories
        SectionHeader(
            title = stringResource(R.string.home_by_muscle),
            actionLabel = stringResource(R.string.home_all),
            onAction = onGoExercises,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MUSCLE_KEYS.forEach { muscle ->
                CategoryCard(muscleLabel(muscle), state.muscleCounts[muscle] ?: 0, onClick = onGoExercises)
            }
        }
    }
}

/**
 * Section headline with a right-aligned "Alle" action. The action keeps the
 * 48 dp minimum touch target ([minimumInteractiveComponentSize]) — a bare
 * 12 sp caption sits far below the accessibility floor.
 */
@Composable
private fun SectionHeader(
    title: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = FlowtimerTypography.bodyStrong,
            color = FlowtimerColors.TextPrimary,
        )
        Text(
            text = actionLabel.uppercase(),
            style = FlowtimerTypography.action,
            color = FlowtimerColors.TextPrimary,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clickable(onClick = onAction),
        )
    }
}

@Composable
private fun HeroCard(onStart: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(FlowtimerRadius.card)
            .background(FlowtimerColors.Surface)
            .padding(22.dp),
    ) {
        Text(
            text = stringResource(R.string.home_hero_label).uppercase(),
            style = FlowtimerTypography.label,
            color = FlowtimerColors.TextDisplay,
        )
            Text(
                text = stringResource(R.string.home_hero_free_training),
                style = FlowtimerTypography.heading,
            color = FlowtimerColors.TextDisplay,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = stringResource(R.string.home_hero_subtitle),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.TextSecondary,
            modifier = Modifier.padding(top = 3.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
                .height(52.dp)
                .clip(FlowtimerRadius.compact)
                .background(FlowtimerColors.TextDisplay)
                .clickable(onClick = onStart),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_play),
                contentDescription = null,
                tint = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.training_start).uppercase(),
                style = FlowtimerTypography.action,
                color = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
            )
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
                // TODO-NOTHING-19: non-hero h1 (stat value) — Phase 19 assigns Grotesk.
                style = FlowtimerTypography.displayMd,
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = label.uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextSecondary,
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
            .clip(FlowtimerRadius.card)
            .background(FlowtimerColors.Surface.copy(alpha = 0.72f))
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(FlowtimerRadius.pill)
                .background(FlowtimerColors.TextDisplay),
        )
        Column {
            Text(
                text = name,
                style = FlowtimerTypography.bodyStrong.copy(fontSize = 14.sp),
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                // Plural-form resource instead of a hardcoded "$count Übungen":
                // the literal read "1 Übungen" for a single exercise.
                text = pluralStringResource(R.plurals.home_exercise_count, count, count).uppercase(),
                style = FlowtimerTypography.label,
                color = FlowtimerColors.TextSecondary,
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
            .background(FlowtimerColors.Surface)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = name,
                style = FlowtimerTypography.bodyStrong,
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                text = muscleLabel(muscle),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.TextSecondary,
            )
        }
        Text(
            text = if (last != null) weightRepsText(last.weightKg, last.reps) else "—",
            style = FlowtimerTypography.bodyStrong,
            color = if (last != null) FlowtimerColors.TextPrimary else FlowtimerColors.TextSecondary,
        )
        if (best != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(FlowtimerRadius.pill)
                    .background(FlowtimerColors.TextDisplay)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "PR",
                    style = FlowtimerTypography.action,
                    color = if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary,
                )
            }
        }
    }
}
