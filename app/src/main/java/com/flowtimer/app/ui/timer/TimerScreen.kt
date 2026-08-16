package com.flowtimer.app.ui.timer

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import com.flowtimer.app.ui.components.CountdownRing
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.components.PresetSelector
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.SettingsScreen
import com.flowtimer.app.ui.summary.SummaryScreen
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

    Box(modifier = Modifier.fillMaxSize()) {
        val app = context.applicationContext as FlowtimerApp
        // 06-01: the recorder publishes the finalized row id; the summary only
        // renders once the async FINALIZE has landed (no empty screen).
        val endedSessionId by app.sessionRecorder.lastEndedSessionId.collectAsStateWithLifecycle()
        var showSummary by rememberSaveable { mutableStateOf(false) }
        when {
            showSettings -> {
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
            }

            showSummary && endedSessionId != null -> endedSessionId?.let { id ->
                SummaryScreen(
                    sessionId = id,
                    onDone = { showSummary = false },
                )
            }

            else -> {
                TimerContent(
                    uiState = uiState,
                    progress = progress,
                    displayText = displayText,
                    onStartSession = viewModel::startSession,
                    onEndSession = {
                        viewModel.endSession()
                        showSummary = true
                    },
                    onStartPauseClick = {
                        if (uiState.phase == TimerPhase.Running) viewModel.pause() else viewModel.start()
                    },
                    onReset = viewModel::reset,
                    onPresetSelected = viewModel::selectPreset,
                    onOpenSettings = { showSettings = true },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TimerContent(
    uiState: TimerState,
    progress: Float,
    displayText: String,
    onStartSession: () -> Unit,
    onEndSession: () -> Unit,
    onStartPauseClick: () -> Unit,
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
            PresetSelector(
                selectedPreset = uiState.selectedPreset,
                onPresetSelected = onPresetSelected,
            )

            Spacer(modifier = Modifier.height(FlowtimerSpacing.md))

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

            Spacer(modifier = Modifier.height(FlowtimerSpacing.xxl))

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(280.dp),
            ) {
                CountdownRing(progress = progress, modifier = Modifier.fillMaxSize())
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    // v1.1 UAT: tap feedback without ripple — the numerals flash
                    // in the accent color while pressed, no focus frame.
                    val timeInteraction = remember { MutableInteractionSource() }
                    val timePressed by timeInteraction.collectIsPressedAsState()
                    Text(
                        text = displayText,
                        // v1.1: Satoshi Medium numerals, 00:00 format. Overtime
                        // shows "+MM:SS" — one char wider, so it drops to 62sp
                        // to keep the same visual width inside the ring.
                        style = FlowtimerTypography.hero.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = if (uiState.phase == TimerPhase.Overtime) 62.sp else 76.sp,
                            letterSpacing = (-1.5).sp,
                        ),
                        color = if (timePressed) FlowtimerColors.AccentLime else FlowtimerColors.Ink,
                        modifier = Modifier.combinedClickable(
                            interactionSource = timeInteraction,
                            indication = null,
                            onClick = onStartPauseClick,
                            onLongClick = onReset,
                        ),
                    )
                    Text(
                        // Total configured rest duration below the countdown.
                        text = "${uiState.selectedPreset} s",
                        style = FlowtimerTypography.caption,
                        color = FlowtimerColors.InkMuted,
                    )
                }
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

            // v1.1 minimal: the single primary button owns the session
            // lifecycle; the rest countdown is started/paused by tapping the
            // numerals (zero-tap flow starts it automatically after a set).
            PrimaryButton(
                text = if (uiState.sessionActive) {
                    stringResource(R.string.session_end)
                } else {
                    stringResource(R.string.session_start)
                },
                onClick = if (uiState.sessionActive) onEndSession else onStartSession,
            )
        }

        GlassSurface(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(FlowtimerSpacing.base)
                .size(48.dp)
                .clickable(onClick = onOpenSettings),
            shape = CircleShape,
            surfaceAlpha = 0.6f,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = stringResource(R.string.settings_title),
                    tint = FlowtimerColors.Ink,
                )
            }
        }
    }
}

private fun formatTime(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return "%02d:%02d".format(minutes, secs)
}
