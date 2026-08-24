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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.SoundStore
import com.flowtimer.app.service.RestFeedback
import com.flowtimer.app.ui.builder.BuilderScreen
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.history.HistoryScreen
import com.flowtimer.app.ui.components.LocalGlassBackdrop
import com.flowtimer.app.ui.components.SettingsScreen
import com.flowtimer.app.ui.theme.AmbientBackground
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerTypography
import com.flowtimer.app.data.recording.FREE_TRAINING
import com.flowtimer.app.ui.exercises.ExerciseDetailScreen
import com.flowtimer.app.ui.exercises.ExercisesScreen
import com.flowtimer.app.ui.home.HomeScreen
import com.flowtimer.app.ui.session.SessionScreen
import com.flowtimer.app.ui.timer.TimerViewModel
import com.flowtimer.app.ui.timer.TimerViewModelFactory
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop

enum class AppTab { Home, Exercises, Build, Progress }

/**
 * App root — GetFitPro-style tab shell in the Flowtimer design. Four tabs
 * (Home / Exercises / Build / Progress) hosted in an always-visible glass
 * bottom bar; Home is the start tab. Exercise detail, the guided session and
 * settings are full-screen routes/overlays above the bar. The legacy timer
 * tab is gone; its engine lives on behind the session + settings screens.
 */
@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var detailExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var sessionExerciseIds by remember { mutableStateOf<List<String>?>(null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }

    // Back priority: session > detail > settings > non-Home tab.
    BackHandler(
        enabled = sessionExerciseIds != null || detailExerciseId != null || settingsOpen || tab != AppTab.Home,
    ) {
        when {
            sessionExerciseIds != null -> sessionExerciseIds = null
            detailExerciseId != null -> detailExerciseId = null
            settingsOpen -> settingsOpen = false
            else -> tab = AppTab.Home
        }
    }

    val backdrop = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        rememberLayerBackdrop { drawContent() }
    } else {
        null
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (backdrop != null) {
                Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    AmbientBackground(modifier = Modifier.matchParentSize())
                }
            } else {
                AmbientBackground(modifier = Modifier.matchParentSize())
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val detailId = detailExerciseId
                    val sessionIds = sessionExerciseIds
                    when {
                        sessionIds != null -> SessionScreen(
                            exerciseIds = sessionIds,
                            sessionName = FREE_TRAINING,
                            onExit = { sessionExerciseIds = null },
                        )

                        detailId != null -> ExerciseDetailScreen(
                            exerciseId = detailId,
                            onBack = { detailExerciseId = null },
                            onStartSession = { id ->
                                detailExerciseId = null
                                sessionExerciseIds = listOf(id)
                            },
                        )

                        else -> when (tab) {
                            AppTab.Home -> HomeScreen(
                                onOpenExercise = { detailExerciseId = it },
                                onGoExercises = { tab = AppTab.Exercises },
                                onOpenSettings = { settingsOpen = true },
                            )

                            AppTab.Exercises -> ExercisesScreen(onOpenExercise = { detailExerciseId = it })
                            AppTab.Build -> BuilderScreen(onStartSession = { ids, _ ->
                                sessionExerciseIds = ids
                            })
                            AppTab.Progress -> HistoryScreen()
                        }
                    }
                }

                // The bar hides on detail/session so those routes render
                // full-bleed above it, matching GetFitPro's overlay behavior.
                if (detailExerciseId == null && sessionExerciseIds == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        GlassNavPill(
                            selected = tab,
                            onSelect = { tab = it },
                        )
                    }
                }
            }

            // Settings overlay (full screen, above the bar) — a dark scrim
            // dims the Home screen so it never shows through behind the panel.
            AnimatedVisibility(
                visible = settingsOpen,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f))) {
                    SettingsOverlay(onClose = { settingsOpen = false })
                }
            }
        }
    }
}

/** Settings as a full-screen overlay (GetFitPro-style) with a back header. */
@Composable
private fun SettingsOverlay(onClose: () -> Unit) {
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
    val darkMode by app.timerPreferences.darkMode.collectAsStateWithLifecycle(initialValue = false)
    val autoMode by app.timerPreferences.autoMode.collectAsStateWithLifecycle(initialValue = true)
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
        darkMode = darkMode,
        onDarkModeChanged = app::setDarkMode,
        autoMode = autoMode,
        onAutoModeChanged = app::setAutoMode,
        onDeleteAllData = app::deleteAllTrainingData,
        modifier = Modifier.background(FlowtimerColors.ScaffoldBackground),
        onBack = onClose,
    )
}

/**
 * Always-visible glass bottom navigation pill. Four labeled items; the
 * selected item sits on an ink pill with lime icon + label (Flowtimer
 * accent), the rest stay muted.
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
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            NavItem(R.drawable.ic_tab_home, stringResource(R.string.tab_home), selected == AppTab.Home) { onSelect(AppTab.Home) }
            NavItem(R.drawable.ic_tab_exercises, stringResource(R.string.tab_exercises), selected == AppTab.Exercises) { onSelect(AppTab.Exercises) }
            NavItem(R.drawable.ic_tab_build, stringResource(R.string.tab_build), selected == AppTab.Build) { onSelect(AppTab.Build) }
            NavItem(R.drawable.ic_tab_progress, stringResource(R.string.tab_progress), selected == AppTab.Progress) { onSelect(AppTab.Progress) }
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
    // Equal-sized, identically-shaped pill behind every icon; the selected
    // one is filled with Ink, the rest stay transparent.
    Box(
        modifier = Modifier
            .size(width = 60.dp, height = 48.dp)
            .clip(FlowtimerRadius.pill)
            .background(if (selected) FlowtimerColors.OnPrimary else Color.Transparent)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = if (selected) FlowtimerColors.AccentLime else FlowtimerColors.InkMuted,
            modifier = Modifier.size(24.dp),
        )
    }
}
