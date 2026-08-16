package com.flowtimer.app.ui.timer

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.ui.components.CountdownRing
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.PresetSelector
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.SettingsScreen
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.ui.theme.FlowtimerTypography
import java.io.File

@Composable
fun TimerScreen(
    viewModel: TimerViewModel = viewModel(
        factory = TimerViewModelFactory(
            (LocalContext.current.applicationContext as FlowtimerApp).timerEngine,
        ),
    ),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sensitivity by viewModel.sensitivity.collectAsStateWithLifecycle()
    val minSetDurationSec by viewModel.minSetDurationSec.collectAsStateWithLifecycle()

    var showSettings by rememberSaveable { mutableStateOf(false) }

    val systemSoundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.let { uri ->
                viewModel.selectSound(uri.toString())
            }
        }
    }

    val customSoundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { uri ->
        uri?.let { src ->
            try {
                val dir = File(context.filesDir, "sounds").apply { mkdirs() }
                val dest = File(dir, "custom_chime_${System.currentTimeMillis()}")
                context.contentResolver.openInputStream(src)?.use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                viewModel.selectSound(Uri.fromFile(dest).toString())
            } catch (_: Exception) {
                // Import-Fehler still ignorieren (Best-Effort, D-28)
            }
        }
    }

    val isOvertime = uiState.phase == TimerPhase.Overtime
    val setInProgress = uiState.setInProgress
    // D-41: while a set is running the ring becomes a full lime ring instead of
    // showing the countdown progress.
    val progress = when {
        setInProgress -> 1f
        isOvertime -> 0f
        else -> uiState.remainingSeconds.toFloat() / maxOf(uiState.selectedPreset, 1).toFloat()
    }
    val displayText = if (isOvertime) {
        "+${formatTime(uiState.overtimeSeconds)}"
    } else {
        formatTime(uiState.remainingSeconds)
    }
    val timeColor by animateColorAsState(
        targetValue = if (isOvertime) FlowtimerColors.Ink else FlowtimerColors.LimeSoft,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "time-color",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        if (showSettings) {
            // D-39: the gear icon opens the settings screen (sound, sensitivity,
            // minimum set duration) instead of the old direct sound picker dialog.
            SettingsScreen(
                onBack = { showSettings = false },
                sensitivity = sensitivity,
                onSensitivitySelected = viewModel::selectSensitivity,
                minSetDurationSec = minSetDurationSec,
                onMinSetDurationSelected = viewModel::selectMinSetDuration,
                onPickSystemSound = {
                    systemSoundLauncher.launch(
                        Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Flowtimer Chime")
                        },
                    )
                },
                onPickCustomSound = { customSoundLauncher.launch("audio/*") },
            )
        } else {
            TimerContent(
                uiState = uiState,
                progress = progress,
                displayText = displayText,
                timeColor = timeColor,
                onStartSession = viewModel::startSession,
                onEndSession = viewModel::endSession,
                onStartPauseClick = {
                    if (uiState.phase == TimerPhase.Running) viewModel.pause() else viewModel.start()
                },
                onSkip = viewModel::skip,
                onNextSet = viewModel::nextSet,
                onReset = viewModel::reset,
                onPresetSelected = viewModel::selectPreset,
                onOpenSettings = { showSettings = true },
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimerContent(
    uiState: TimerState,
    progress: Float,
    displayText: String,
    timeColor: Color,
    onStartSession: () -> Unit,
    onEndSession: () -> Unit,
    onStartPauseClick: () -> Unit,
    onSkip: () -> Unit,
    onNextSet: () -> Unit,
    onReset: () -> Unit,
    onPresetSelected: (Int) -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(FlowtimerSpacing.lg),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            // D-38: session control sits above the set counter, clearly
            // separated from the timer controls below the ring.
            if (uiState.sessionActive) {
                GhostButton(
                    text = stringResource(R.string.session_end),
                    onClick = onEndSession,
                )
            } else {
                PrimaryButton(
                    text = stringResource(R.string.session_start),
                    onClick = onStartSession,
                )
            }

            Spacer(modifier = Modifier.height(FlowtimerSpacing.xl))

            Surface(
                shape = FlowtimerRadius.pill,
                color = FlowtimerColors.Ink,
            ) {
                Text(
                    text = stringResource(R.string.set_counter, uiState.currentSet, uiState.selectedPreset),
                    style = FlowtimerTypography.caption,
                    color = FlowtimerColors.PureWhite,
                    modifier = Modifier.padding(horizontal = FlowtimerSpacing.base, vertical = FlowtimerSpacing.xs),
                )
            }

            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

            PresetSelector(
                selectedPreset = uiState.selectedPreset,
                onPresetSelected = onPresetSelected,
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
                    modifier = Modifier.combinedClickable(
                        onClick = onStartPauseClick,
                        onLongClick = onReset,
                    ),
                )
            }

            // D-41: reserved slot below the ring — "Set läuft" in lime while the
            // phone is put down; keeps the layout stable when the state toggles.
            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))
            Text(
                text = if (uiState.setInProgress) stringResource(R.string.set_in_progress) else "",
                style = FlowtimerTypography.h2,
                color = FlowtimerColors.Ink,
            )

            Spacer(modifier = Modifier.height(FlowtimerSpacing.xxl))

            PrimaryButton(
                text = if (uiState.phase == TimerPhase.Running) stringResource(R.string.action_pause) else stringResource(R.string.action_start),
                onClick = onStartPauseClick,
            )

            Spacer(modifier = Modifier.height(FlowtimerSpacing.base))

            Row(horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.base)) {
                GhostButton(
                    text = stringResource(R.string.action_skip),
                    onClick = onSkip,
                    modifier = Modifier.weight(1f),
                )
                GhostButton(
                    text = stringResource(R.string.action_next_set),
                    onClick = onNextSet,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(FlowtimerSpacing.base))

            GhostButton(text = stringResource(R.string.action_reset), onClick = onReset)
        }

        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(FlowtimerSpacing.base),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = stringResource(R.string.settings_title),
                tint = FlowtimerColors.Ink,
            )
        }
    }
}

private fun formatTime(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(minutes, secs)
}
