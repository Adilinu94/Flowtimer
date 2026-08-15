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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.ui.components.CountdownRing
import com.flowtimer.app.ui.components.GhostButton
import com.flowtimer.app.ui.components.PresetSelector
import com.flowtimer.app.ui.components.PrimaryButton
import com.flowtimer.app.ui.components.SoundPicker
import com.flowtimer.app.ui.theme.FlowtimerColors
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

    var showSoundPicker by remember { mutableStateOf(false) }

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

    Box(modifier = Modifier.fillMaxSize()) {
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

        IconButton(
            onClick = { showSoundPicker = true },
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(FlowtimerSpacing.base),
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_settings),
                contentDescription = "Sound auswählen",
                tint = FlowtimerColors.PureWhite,
            )
        }
    }

    if (showSoundPicker) {
        SoundPicker(
            onPickSystem = {
                showSoundPicker = false
                systemSoundLauncher.launch(
                    Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                        putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Flowtimer Chime")
                    },
                )
            },
            onPickCustom = {
                showSoundPicker = false
                customSoundLauncher.launch("audio/*")
            },
            onDismiss = { showSoundPicker = false },
        )
    }
}

private fun formatTime(seconds: Int): String {
    val minutes = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(minutes, secs)
}
