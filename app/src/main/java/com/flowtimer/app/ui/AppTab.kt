package com.flowtimer.app.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.SoundStore
import com.flowtimer.app.service.RestFeedback
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.history.HistoryScreen
import com.flowtimer.app.ui.components.LocalGlassBackdrop
import com.flowtimer.app.ui.components.SettingsScreen
import com.flowtimer.app.ui.theme.AmbientBackground
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.ui.timer.TimerScreen
import com.flowtimer.app.ui.timer.TimerViewModel
import com.flowtimer.app.ui.timer.TimerViewModelFactory
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

enum class AppTab { Timer, History, Settings }

/**
 * App root (v1.1 glass redesign): the ambient gradient plus all screens
 * live in one layer captured by the app-wide LayerBackdrop; every glass
 * surface samples it via [GlassSurface]. Since 06-02 the floating nav
 * pill hosts three tabs (Timer, Verlauf, Einstellungen — the gear icon is
 * gone) and collapses by default: a swipe up on the bottom edge reveals
 * it with a slide-in, a swipe down hides it again. Taps pass through the
 * swipe zone, so the timer button stays clickable.
 */
@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(AppTab.Timer) }
    var navVisible by rememberSaveable { mutableStateOf(false) }

    // F-5: Back on a non-timer tab returns to the timer tab instead of
    // exiting the app while a session is running.
    BackHandler(enabled = tab != AppTab.Timer) {
        tab = AppTab.Timer
    }

    val backdrop = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        rememberLayerBackdrop { drawContent() }
    } else {
        null
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // UAT: a vertical swipe anywhere on the screen toggles the nav
                // pill. Placed on the root (ancestor), it only sees drags the
                // child content has NOT consumed — taps, buttons and scrolls
                // keep working; an up/down swipe on the non-scrollable timer
                // surface reveals or hides the bar.
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        if (dragAmount < 0) navVisible = true
                        if (dragAmount > 0) navVisible = false
                    }
                },
        ) {
            if (backdrop != null) {
                // The recorded layer contains ONLY the ambient gradient — glass
                // surfaces sample it from anywhere in the layout without the
                // self-referencing render recursion that crashes libhwui when
                // they sit inside the recorded subtree.
                Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    AmbientBackground(modifier = Modifier.matchParentSize())
                }
            } else {
                AmbientBackground(modifier = Modifier.matchParentSize())
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    // Constant bottom clearance: the nav pill is a pure overlay,
                    // so revealing it must NOT push the content up. Only the system
                    // gesture bar plus a small gap is reserved — the pill floats
                    // over the content when shown instead of shrinking the viewport.
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
            ) {
                when (tab) {
                    AppTab.Timer -> TimerScreen()
                    AppTab.History -> HistoryScreen()
                    AppTab.Settings -> SettingsTab()
                }
            }

            AnimatedVisibility(
                visible = navVisible,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 20.dp),
            ) {
                GlassNavPill(
                    selected = tab,
                    onSelect = { tab = it },
                )
            }

        }
    }
}

/**
 * Settings tab content (06-02): the former gear overlay, now with its own
 * launchers and the shared engine-backed view model.
 */
@Composable
private fun SettingsTab() {
    val context = LocalContext.current
    val app = context.applicationContext as FlowtimerApp
    val viewModel: TimerViewModel = viewModel(
        factory = TimerViewModelFactory(app.timerEngine),
    )
    val sensitivity by viewModel.sensitivity.collectAsStateWithLifecycle()
    val restStartsOnPutDown by viewModel.restStartsOnPutDown.collectAsStateWithLifecycle()
    val soundVolume by viewModel.soundVolume.collectAsStateWithLifecycle()
    val vibrationDurationMs by viewModel.vibrationDurationMs.collectAsStateWithLifecycle()
    val soundEnabled by viewModel.soundEnabled.collectAsStateWithLifecycle()
    val duckAudio by viewModel.duckAudio.collectAsStateWithLifecycle()
    val soundUri by app.timerEngine.soundUri.collectAsStateWithLifecycle()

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
        // POL-02: SoundStore replaces the previously imported chime instead
        // of accumulating copies in filesDir/sounds.
        uri?.let { src ->
            SoundStore.import(context, src)?.let { imported ->
                viewModel.selectSound(imported.toString())
            }
        }
    }

    SettingsScreen(
        sensitivity = sensitivity,
        onSensitivitySelected = viewModel::selectSensitivity,
        onPickSystemSound = {
            systemSoundLauncher.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Flowtimer Chime")
                },
            )
        },
        onPickCustomSound = { customSoundLauncher.launch("audio/*") },
        restStartsOnPutDown = restStartsOnPutDown,
        onRestTriggerSelected = viewModel::selectRestStartsOnPutDown,
        soundVolume = soundVolume,
        onSoundVolumeChanged = viewModel::selectSoundVolume,
        onSoundVolumePreview = { volume ->
            RestFeedback.preview(context, soundUri.ifEmpty { null }, volume)
        },
        soundEnabled = soundEnabled,
        onSoundEnabledChanged = viewModel::selectSoundEnabled,
        duckAudio = duckAudio,
        onDuckAudioChanged = viewModel::selectDuckAudio,
        vibrationDurationMs = vibrationDurationMs,
        onVibrationDurationChanged = viewModel::selectVibrationDuration,
        onVibrationPreview = { durationMs ->
            RestFeedback.previewVibration(context, durationMs.toLong())
        },
    )
}

/**
 * Floating glass bottom navigation (v1.1): three items in one glass pill;
 * the selected item is an ink pill for contrast.
 */
@Composable
private fun GlassNavPill(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassSurface(
        modifier = modifier,
        surfaceAlpha = 0.38f,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            NavItem(
                iconRes = R.drawable.ic_tab_timer,
                label = stringResource(R.string.tab_timer),
                selected = selected == AppTab.Timer,
                onClick = { onSelect(AppTab.Timer) },
            )
            NavItem(
                iconRes = R.drawable.ic_tab_history,
                label = stringResource(R.string.tab_history),
                selected = selected == AppTab.History,
                onClick = { onSelect(AppTab.History) },
            )
            NavItem(
                iconRes = R.drawable.ic_settings,
                label = stringResource(R.string.settings_title),
                selected = selected == AppTab.Settings,
                onClick = { onSelect(AppTab.Settings) },
            )
        }
    }
}

@Composable
private fun NavItem(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    // UAT: icon-only items — the "Einstellungen" label never fit the pill.
    // The label lives on as the icon's content description.
    val content: @Composable () -> Unit = {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                tint = if (selected) FlowtimerColors.PureWhite else FlowtimerColors.InkMuted,
                modifier = Modifier.size(24.dp),
            )
        }
    }
    if (selected) {
        Surface(
            shape = FlowtimerRadius.pill,
            color = FlowtimerColors.Ink,
            modifier = Modifier.clickable(onClick = onClick),
        ) {
            content()
        }
    } else {
        Box(modifier = Modifier.clickable(onClick = onClick)) {
            content()
        }
    }
}
