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
import androidx.compose.ui.text.font.FontWeight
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
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.util.Locale

/**
 * Home (Heute) — the start screen, ported from GetFitPro's HomeScreen layout
 * (header + hero + streak strip + stat row + "browse by muscle") into the
 * Flowtimer design: BentoInk hero box with lime accents, glass streak/stats,
 * Satoshi type. German labels; no profile name and no intensity/RPE.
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

    val greeting = stringResource(
        when {
            state.hour < 12 -> R.string.home_greeting_morning
            state.hour < 18 -> R.string.home_greeting_day
            else -> R.string.home_greeting_evening
        },
    )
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
                    // Reuses the settings title: a second "Einstellungen"
                    // literal in the code was the one string on this screen
                    // that never reached strings.xml.
                    contentDescription = stringResource(R.string.settings_title),
                    tint = FlowtimerColors.TextPrimary,
                    modifier = Modifier.size(22.dp),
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
                label = stringResource(R.string.home_stat_workouts),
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
                    text = stringResource(R.string.home_create_exercise),
                    style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                    color = FlowtimerColors.OnPrimary,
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
            style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
            color = FlowtimerColors.TextPrimary,
        )
        Text(
            text = actionLabel,
            style = FlowtimerTypography.caption.copy(fontWeight = FontWeight.Bold),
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
            .background(FlowtimerColors.BentoInk)
            .padding(22.dp),
    ) {
        Text(
            text = stringResource(R.string.home_hero_label),
            style = FlowtimerTypography.smallLabel,
            color = FlowtimerColors.AccentLime,
        )
        Text(
            text = stringResource(R.string.home_hero_free_training),
            style = FlowtimerTypography.h2,
            color = FlowtimerColors.PureWhite,
            modifier = Modifier.padding(top = 8.dp),
        )
        Text(
            text = stringResource(R.string.home_hero_subtitle),
            style = FlowtimerTypography.body,
            color = FlowtimerColors.PureWhite.copy(alpha = 0.72f),
            modifier = Modifier.padding(top = 3.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 18.dp)
                .height(52.dp)
                .clip(FlowtimerRadius.sm)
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
                text = stringResource(R.string.training_start),
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = FlowtimerColors.OnPrimary,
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
                .background(FlowtimerColors.AccentLime),
        )
        Column {
            Text(
                text = name,
                style = FlowtimerTypography.bodyLarge.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                color = FlowtimerColors.TextPrimary,
            )
            Text(
                // Plural-form resource instead of a hardcoded "$count Übungen":
                // the literal read "1 Übungen" for a single exercise.
                text = pluralStringResource(R.plurals.home_exercise_count, count, count),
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
                text = muscleLabel(muscle),
                style = FlowtimerTypography.caption,
                color = FlowtimerColors.InkMuted,
            )
        }
        Text(
            text = if (last != null) weightRepsText(last.weightKg, last.reps) else "—",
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
