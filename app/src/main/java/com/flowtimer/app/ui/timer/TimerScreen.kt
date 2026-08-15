package com.flowtimer.app.ui.timer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.ui.components.CountdownRing
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.PresetSelector
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography

@Composable
fun TimerScreen(
    viewModel: TimerViewModel = viewModel(
        factory = TimerViewModelFactory(
            (LocalContext.current.applicationContext as FlowtimerApp).timerEngine,
        ),
    ),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val isOvertime = uiState.phase == TimerPhase.Overtime
    val progress = if (isOvertime) {
        0f
    } else {
        uiState.remainingSeconds.toFloat() / maxOf(uiState.selectedPreset, 1).toFloat()
    }
    val displayText = if (isOvertime) {
        "+${formatTime(uiState.overtimeSeconds)}"
    } else {
        formatTime(uiState.remainingSeconds)
    }
    val timeColor by animateColorAsState(
        targetValue = if (isOvertime) FlowtimerColors.SignatureLime else FlowtimerColors.PureWhite,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "time-color",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(FlowtimerSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Set ${uiState.currentSet} · ${uiState.selectedPreset} s",
            style = FlowtimerTypography.h4,
            color = FlowtimerColors.PureWhite,
        )

        Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

        PresetSelector(
            selectedPreset = uiState.selectedPreset,
            onPresetSelected = viewModel::selectPreset,
        )

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xxl))

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(260.dp),
        ) {
            CountdownRing(progress = progress, modifier = Modifier.fillMaxSize())
            Text(
                text = displayText,
                style = FlowtimerTypography.hero,
                color = timeColor,
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.xxl))

        PrimaryButton(
            text = if (uiState.phase == TimerPhase.Running) "Pause" else "Start",
            onClick = {
                if (uiState.phase == TimerPhase.Running) viewModel.pause() else viewModel.start()
            },
        )

        Spacer(modifier = Modifier.height(FlowtimerSpacing.base))

        Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.base)) {
            GhostButton(
                text = "Skip",
                onClick = viewModel::skip,
                modifier = Modifier.weight(1f),
            )
            GhostButton(
                text = "Next Set",
                onClick = viewModel::nextSet,
                modifier = Modifier.weight(1f),
            )
        }

        Spacer(modifier = Modifier.height(FlowtimerSpacing.base))

        GhostButton(text = "Reset", onClick = viewModel::reset)
    }
}

private fun formatTime(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(minutes, secs)
}
