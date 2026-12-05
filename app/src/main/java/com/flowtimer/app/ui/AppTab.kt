package com.flowtimer.app.ui

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import androidx.activity.compose.PredictiveBackHandler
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.core.net.toUri
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.R
import com.flowtimer.app.data.SoundMode
import com.flowtimer.app.domain.SessionItem
import com.flowtimer.app.domain.previewItem
import com.flowtimer.app.service.RestFeedback
import com.flowtimer.app.ui.builder.BuilderScreen
import com.flowtimer.app.ui.components.GlassSurface
import com.flowtimer.app.ui.history.HistoryScreen
import com.flowtimer.app.ui.components.LocalGlassBackdrop
import com.flowtimer.app.ui.components.SettingsScreen
import com.flowtimer.app.ui.restmusic.RestMusicLibraryScreen
import com.flowtimer.app.ui.restmusic.RestTrackEditorScreen
import com.flowtimer.app.ui.theme.AmbientBackground
import com.flowtimer.app.ui.theme.FlowtimerAlpha
import com.flowtimer.app.ui.theme.FlowtimerColors
import com.flowtimer.app.ui.theme.FlowtimerRadius
import com.flowtimer.app.ui.theme.FlowtimerSize
import com.flowtimer.app.ui.theme.FlowtimerSpacing
import com.flowtimer.app.data.recording.FREE_TRAINING
import com.flowtimer.app.restmusic.RestMusicMode
import com.flowtimer.app.restmusic.RestMusicSettings
import com.flowtimer.app.ui.exercises.ExerciseDetailScreen
import com.flowtimer.app.ui.exercises.ExercisesScreen
import com.flowtimer.app.ui.home.HomeScreen
import com.flowtimer.app.ui.session.SessionScreen
import com.flowtimer.app.ui.session.SessionViewModel
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class AppTab { Home, Exercises, Build, Progress }

/**
 * App root — GetFitPro-style tab shell in the Flowtimer design. Four tabs
 * (Home / Exercises / Build / Progress) hosted in an always-visible glass
 * bottom bar; Home is the start tab. Exercise detail, the guided session and
 * settings are full-screen routes/overlays above the bar. The legacy timer
 * tab is gone; its engine lives on behind the session + settings screens.
 */
@Composable
fun AppRoot(
    action: AppAction? = null,
    onActionConsumed: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(AppTab.Home) }
    var detailExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var settingsOpen by rememberSaveable { mutableStateOf(false) }
    // v4.0: the rest-music library opens from Settings and stacks above it —
    // Back returns to Settings, not to the tab.
    var restMusicOpen by rememberSaveable { mutableStateOf(false) }
    // Rep counter (plan §4.10): wizard + profile overlays above everything,
    // permission requests funnel through one AppRoot-level host.
    var calibrationExerciseId by rememberSaveable { mutableStateOf<String?>(null) }
    var calibrationProfilesOpen by rememberSaveable { mutableStateOf(false) }
    val repCounterPermissionTick = remember { kotlinx.coroutines.flow.MutableStateFlow(0) }
    // Phase 23: the drop editor stacks above the library; Back closes the
    // editor first, then the library, then Settings.
    var editorTrackId by rememberSaveable { mutableStateOf<Long?>(null) }
    // V4 §2.1/§3.2: a running session no longer *is* the screen — the stage is
    // a route you can leave and come back to. Leaving it (Back, or a tab tap)
    // minimises the session into the dock instead of finalising it and writing
    // it away, which is what used to happen: one Back gesture and the workout
    // was committed as COMPLETED with no confirmation and no undo.
    var stageVisible by rememberSaveable { mutableStateOf(false) }

    // The live session lives in a view model, not in this composable's state:
    // the guided session is a process-wide thing (sensors + foreground service)
    // and must not end because the activity was recreated. The workout name
    // travels with it (SessionController.sessionName), so it needs no state
    // here either.
    val app = LocalContext.current.applicationContext as FlowtimerApp
    val sessionViewModel: SessionViewModel = viewModel {
        SessionViewModel(app.database, app.timerEngine, app.timerPreferences, app, app.repCounterController)
    }
    val session by sessionViewModel.controller.collectAsStateWithLifecycle()

    // Every start path goes through here so the stage always opens.
    val startSession: (List<SessionItem>, String) -> Unit = { items, name ->
        sessionViewModel.start(items.map { it.id }, name, items)
        stageVisible = true
    }

    // Entry points from outside the app (V4 §3.6): launcher shortcut and
    // quick-settings tile. Resolved here because only this composable holds the
    // session and the overlay state; the intent itself was parsed in the
    // activity so no Intent plumbing leaks into navigation.
    LaunchedEffect(action) {
        when (action) {
            null -> Unit
            AppAction.OpenSettings -> {
                settingsOpen = true
                onActionConsumed()
            }
            AppAction.StartFreeTraining -> {
                onActionConsumed()
                // Nothing to start without a history — the app opens on Home,
                // where the exercise picker is one tap away. With a history,
                // the last-logged exercise is the honest guess at what is on
                // the bar right now.
                val lastSet = app.database.setLogDao().observeAll().first().maxByOrNull { it.dateMs }
                val item = lastSet?.let { set ->
                    app.database.exerciseDao().observeById(set.exerciseId).first()
                }?.let { exercise ->
                    previewItem(exercise.id, exercise.name, exercise.muscle)
                }
                if (item != null) {
                    tab = AppTab.Home
                    startSession(listOf(item), FREE_TRAINING)
                } else {
                    // No history: land on the exercise picker, where a new
                    // user's first move is (V4 §3.6 promised this — the branch
                    // was simply missing).
                    tab = AppTab.Exercises
                }
            }
        }
    }

    // Back priority: overlays before the stage, the stage before the pages.
    //
    // The rest-music library can be opened from the rest card while a session
    // runs. It covers the stage completely, so Back must close the library
    // first; otherwise the gesture would minimise the session underneath and
    // the user would end up on the tab with the library still on top.
    //
    // A running session deliberately does NOT end on Back: it is not an
    // overlay to dismiss, it is a mode. Backing out of the stage minimises it
    // (the dock keeps it reachable), and only the explicit "Beenden" in the
    // dock or on the summary finalises the workout. With the stage closed and
    // no overlay open, Back is the system's again — the app exits like any
    // other launcher app instead of silently committing a training session.
    //
    // PredictiveBackHandler instead of BackHandler (V4 §3.8): the priority
    // chain is unchanged, but the gesture now previews the destination screen
    // while the finger is still down, like the rest of Android 16/17. The
    // action runs only after the gesture completes — `progress` is collected
    // until the flow ends without cancellation.
    // The calibration wizard registers its own BackHandler while dirty;
    // this handler must explicitly ignore the wizard state so both never
    // consume the same gesture (plan §4.10).
    PredictiveBackHandler(
        enabled = calibrationExerciseId == null &&
            ((session != null && stageVisible) ||
                detailExerciseId != null || editorTrackId != null || restMusicOpen ||
                calibrationProfilesOpen || settingsOpen || tab != AppTab.Home),
    ) { progress ->
        progress.collect { }
        when {
            editorTrackId != null -> editorTrackId = null
            restMusicOpen -> restMusicOpen = false
            calibrationProfilesOpen -> calibrationProfilesOpen = false
            settingsOpen -> settingsOpen = false
            session != null && stageVisible -> stageVisible = false
            detailExerciseId != null -> detailExerciseId = null
            else -> tab = AppTab.Home
        }
    }

    // Materialised once: a delegated state property cannot be smart-cast, and
    // the shell needs the same value in three places (route, dock, nav bar).
    val liveSession = session
    val stageOpen = liveSession != null && stageVisible
    val minimizedSession = liveSession?.takeIf { !stageVisible }
    // V4 §3.9: ≥ 600 dp is a different shell (nav rail + master-detail), not
    // just a wider bottom bar. Live configuration, so unfolding switches it
    // without an activity restart.
    val wide = rememberIsWideLayout()

    val backdrop = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
        rememberLayerBackdrop { drawContent() }
    } else {
        null
    }

    CompositionLocalProvider(LocalGlassBackdrop provides backdrop) {
        CompositionLocalProvider(
            com.flowtimer.app.ui.sensor.LocalRepCounterNav provides
                com.flowtimer.app.ui.sensor.RepCounterNavActions(
                    openProfiles = { calibrationProfilesOpen = true },
                    openCalibration = { exerciseId ->
                        stageVisible = false
                        calibrationExerciseId = exerciseId
                    },
                    requestPermissions = { repCounterPermissionTick.value++ },
                ),
        ) {
        com.flowtimer.app.ui.sensor.RepCounterPermissionHost(repCounterPermissionTick)
        Box(modifier = Modifier.fillMaxSize()) {
            if (backdrop != null) {
                Box(modifier = Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                    AmbientBackground(modifier = Modifier.matchParentSize())
                }
            } else {
                AmbientBackground(modifier = Modifier.matchParentSize())
            }

            // The route tree, extracted so the compact shell (bottom bar) and
            // the wide shell (nav rail + master-detail) render exactly the
            // same content — the two layouts differ in chrome only.
            val content: @Composable () -> Unit = {
                val detailId = detailExerciseId
                // V4 §3.9: on the Exercises tab a large screen keeps the list
                // beside the detail instead of replacing it. Everywhere else an
                // exercise detail stays a full-screen route, so opening one
                // from Home keeps working exactly as before.
                val twoPane = wide && tab == AppTab.Exercises
                when {
                    // The stage remains dark even when the shell is Light;
                    // Phase 21 owns the equivalent Light-stage redesign.
                    stageOpen -> com.flowtimer.app.ui.theme.FlowtimerTheme(isDark = true) {
                        SessionScreen(
                            controller = liveSession!!,
                            // Back / the stage's own back arrow minimises the
                            // session; the summary's "Fertig" ends it.
                            onMinimize = { stageVisible = false },
                            onFinish = {
                                sessionViewModel.end()
                                stageVisible = false
                            },
                            onOpenRestMusic = { restMusicOpen = true },
                            onOpenCounterSettings = {
                                stageVisible = false
                                settingsOpen = true
                            },
                            onOpenCalibration = { exerciseId ->
                                stageVisible = false
                                calibrationExerciseId = exerciseId
                            },
                        )
                    }

                    detailId != null && !twoPane -> ExerciseDetailScreen(
                        exerciseId = detailId,
                        onBack = { detailExerciseId = null },
                        onStartSession = { item ->
                            detailExerciseId = null
                            startSession(listOf(item), FREE_TRAINING)
                        },
                        onOpenCalibration = { calibrationExerciseId = it },
                    )

                    twoPane -> Row(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.weight(2f).fillMaxHeight()) {
                            ExercisesScreen(onOpenExercise = { detailExerciseId = it })
                        }
                        Box(modifier = Modifier.weight(3f).fillMaxHeight()) {
                            if (detailId != null) {
                                ExerciseDetailScreen(
                                    exerciseId = detailId,
                                    onBack = { detailExerciseId = null },
                                    onStartSession = { item ->
                                        detailExerciseId = null
                                        startSession(listOf(item), FREE_TRAINING)
                                    },
                                    onOpenCalibration = { calibrationExerciseId = it },
                                )
                            } else {
                                DetailPanePlaceholder(stringResource(R.string.detail_pane_placeholder))
                            }
                        }
                    }

                    else -> when (tab) {
                        AppTab.Home -> HomeScreen(
                            onOpenExercise = { detailExerciseId = it },
                            onGoExercises = { tab = AppTab.Exercises },
                            onOpenSettings = { settingsOpen = true },
                        )

                        AppTab.Exercises -> ExercisesScreen(onOpenExercise = { detailExerciseId = it })
                        AppTab.Build -> BuilderScreen(onStartSession = { items, workoutName ->
                            startSession(items, workoutName.ifBlank { FREE_TRAINING })
                        })
                        AppTab.Progress -> HistoryScreen(
                            onStartSession = { items, name -> startSession(items, name) },
                        )
                    }
                }
            }

            val dock: @Composable () -> Unit = {
                if (minimizedSession != null) {
                    ActiveSessionDock(
                        controller = minimizedSession,
                        onResume = {
                            stageVisible = true
                            tab = AppTab.Home
                        },
                        onEnd = {
                            sessionViewModel.end()
                            stageVisible = false
                        },
                        modifier = Modifier.padding(
                            horizontal = FlowtimerSpacing.md,
                            vertical = FlowtimerSpacing.xs,
                        ),
                    )
                }
            }

            if (wide) {
                // Large screen: the rail owns navigation, so the content keeps
                // the full height and the dock stacks underneath it.
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                ) {
                    FlowtimerNavRail(
                        selected = tab,
                        onSelect = { tab = it },
                        modifier = Modifier
                            .align(Alignment.CenterVertically)
                            .padding(start = FlowtimerSpacing.md),
                    )
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) { content() }
                        if (detailExerciseId == null && !stageOpen) dock()
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding(),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                    ) { content() }

                    // V4 §3.2: the bar stays visible while a session runs as long
                    // as the stage itself is closed. Hiding it made the dock
                    // impossible: there was no place left to show a session that
                    // was running but not on screen.
                    if (detailExerciseId == null && !stageOpen) {
                        dock()
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(
                                    horizontal = FlowtimerSpacing.md,
                                    vertical = FlowtimerSpacing.md,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            GlassNavPill(
                                selected = tab,
                                onSelect = { tab = it },
                            )
                        }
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
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = FlowtimerAlpha.Scrim))) {
                    SettingsOverlay(
                        onClose = { settingsOpen = false },
                        onOpenRestMusic = { restMusicOpen = true },
                    )
                }
            }

            // v4.0: the library sits above Settings and covers it completely,
            // so closing it returns to the settings panel underneath.
            AnimatedVisibility(
                visible = restMusicOpen,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize().background(FlowtimerColors.ScaffoldBackground)) {
                    val editorId = editorTrackId
                    if (editorId != null) {
                        RestTrackEditorScreen(
                            trackId = editorId,
                            onBack = { editorTrackId = null },
                        )
                    } else {
                        RestMusicLibraryScreen(
                            onBack = { restMusicOpen = false },
                            onOpenTrack = { editorTrackId = it },
                        )
                    }
                }
            }

            // Calibration management above Settings (plan §4.9).
            AnimatedVisibility(
                visible = calibrationProfilesOpen,
                enter = slideInVertically { it },
                exit = slideOutVertically { it },
                modifier = Modifier.fillMaxSize(),
            ) {
                Box(Modifier.fillMaxSize().background(FlowtimerColors.ScaffoldBackground)) {
                    com.flowtimer.app.ui.sensor.CalibrationProfilesScreen(
                        onClose = { calibrationProfilesOpen = false },
                        onOpenCalibration = { calibrationExerciseId = it },
                    )
                }
            }

            // Calibration wizard on top of everything (plan §4.8/§4.10);
            // AppTab's back handler ignores this state (see above).
            val wizardExerciseId = calibrationExerciseId
            if (wizardExerciseId != null) {
                Box(Modifier.fillMaxSize().background(FlowtimerColors.ScaffoldBackground)) {
                    com.flowtimer.app.ui.sensor.CalibrationWizardScreen(
                        exerciseId = wizardExerciseId,
                        onClose = { calibrationExerciseId = null },
                    )
                }
            }
        }
        }
    }
}

/** Settings as a full-screen overlay (GetFitPro-style) with a back header. */
@Composable
private fun SettingsOverlay(onClose: () -> Unit, onOpenRestMusic: () -> Unit) {
    val context = LocalContext.current
    val app = context.applicationContext as FlowtimerApp
    // The settings panel reads the app-scoped engine directly (V4 §2.3). It used
    // to go through TimerViewModel, a 24-member pass-through of which this screen
    // used 13 — a leftover of the removed timer tab, and the only reason
    // TimerViewModelFactory existed. Everything here is an app-scoped singleton
    // anyway, exactly like `timerPreferences.darkMode` two lines below.
    val engine = app.timerEngine
    val sensitivity by engine.sensitivity.collectAsStateWithLifecycle()
    val minSetDurationSec by engine.minSetDurationSec.collectAsStateWithLifecycle()
    val restTrigger by engine.restTrigger.collectAsStateWithLifecycle()
    val soundVolume by engine.soundVolume.collectAsStateWithLifecycle()
    val vibrationDurationMs by engine.vibrationDurationMs.collectAsStateWithLifecycle()
    val soundEnabled by engine.soundEnabled.collectAsStateWithLifecycle()
    val duckAudio by engine.duckAudio.collectAsStateWithLifecycle()
    val darkMode by app.timerPreferences.darkMode.collectAsStateWithLifecycle(initialValue = true)
    val autoMode by app.timerPreferences.autoMode.collectAsStateWithLifecycle(initialValue = true)
    // v4.0 Phase 25: the rest-music block writes through RestMusicSettings only;
    // the orchestrator listens to the same flows and re-aligns on the next tick.
    val restMusicMode by app.restMusicSettings.mode.collectAsStateWithLifecycle(
        initialValue = RestMusicMode.OFF,
    )
    val restMusicTrackId by app.restMusicSettings.trackId.collectAsStateWithLifecycle(
        initialValue = RestMusicSettings.NO_TRACK,
    )
    val restMusicLatency by app.restMusicSettings.latencyOffsetMs.collectAsStateWithLifecycle(
        initialValue = 0,
    )
    val restTracks by remember(app.restTrackRepository) {
        app.restTrackRepository.observeAll()
    }.collectAsStateWithLifecycle(emptyList())
    val settingsScope = rememberCoroutineScope()
    val soundUri by app.timerEngine.soundUri.collectAsStateWithLifecycle()
    // Live sensor path of this device — the UAT reads it off the settings
    // screen instead of guessing which detection pipeline ran.
    val sensorPipeline by app.timerEngine.sensorPipeline.collectAsStateWithLifecycle()
    // Where the rest signal comes from: the picked system sound or the
    // spoken announcement.
    val soundMode by app.timerEngine.soundMode.collectAsStateWithLifecycle()
    // The name of the picked sound ("Flute"), so the "Aktiv" line names it
    // instead of always saying "Standardton".
    val defaultSoundTitle = stringResource(R.string.settings_sound_default)
    val soundTitle = remember(soundUri, defaultSoundTitle) {
        if (soundUri.isEmpty()) {
            defaultSoundTitle
        } else {
            RingtoneManager.getRingtone(context, soundUri.toUri())
                ?.getTitle(context)
                ?: defaultSoundTitle
        }
    }
    // Counts for the delete dialog, so it can name what is about to go.
    val exercises by app.database.exerciseDao().observeAll().collectAsStateWithLifecycle(emptyList())
    val sessions by app.database.sessionDao().observeCompleted()
        .collectAsStateWithLifecycle(emptyList())

    val systemSoundLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)?.let { uri ->
                engine.selectSound(uri.toString())
            }
        }
    }

    val soundPickerTitle = stringResource(R.string.sound_picker_title)

    SettingsScreen(
        sensitivity = sensitivity,
        onSensitivitySelected = engine::selectSensitivity,
        minSetDurationSec = minSetDurationSec,
        onMinSetDurationSelected = engine::selectMinSetDuration,
        onPickSystemSound = {
            // Picking a system sound means the chime mode — the announcement
            // is the alternative, not an addition.
            engine.selectSoundMode(SoundMode.SYSTEM)
            systemSoundLauncher.launch(
                Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                    putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, soundPickerTitle)
                },
            )
        },
        onSelectAnnouncement = { engine.selectSoundMode(SoundMode.ANNOUNCEMENT) },
        soundMode = soundMode,
        soundTitle = soundTitle,
        restTrigger = restTrigger,
        onRestTriggerSelected = engine::selectRestTrigger,
        soundVolume = soundVolume,
        onSoundVolumeChanged = engine::selectSoundVolume,
        onSoundVolumePreview = { volume ->
            if (soundMode == SoundMode.ANNOUNCEMENT) {
                // The announcement has no "pick a sound" step, so the
                // preview plays the file the user would hear first.
                RestFeedback.announce(context, 60, volume)
            } else {
                RestFeedback.preview(context, soundUri.ifEmpty { null }, volume)
            }
        },
        soundEnabled = soundEnabled,
        onSoundEnabledChanged = engine::selectSoundEnabled,
        duckAudio = duckAudio,
        onDuckAudioChanged = engine::selectDuckAudio,
        vibrationDurationMs = vibrationDurationMs,
        onVibrationDurationChanged = engine::selectVibrationDuration,
        onVibrationPreview = { durationMs ->
            RestFeedback.previewVibration(context, durationMs.toLong())
        },
        darkMode = darkMode,
        onDarkModeChanged = app::setDarkMode,
        autoMode = autoMode,
        onAutoModeChanged = app::setAutoMode,
        exerciseCount = exercises.size,
        sessionCount = sessions.size,
        onDeleteAllData = app::deleteAllTrainingData,
        sensorPipeline = sensorPipeline,
        onOpenRestMusic = onOpenRestMusic,
        restMusicMode = restMusicMode,
        onRestMusicModeSelected = { mode ->
            settingsScope.launch { app.restMusicSettings.saveMode(mode) }
        },
        // Deliberately without isPlayable(): the row should name the configured
        // song even while it is still unanalysed. "Not playable" belongs in the
        // library, not in a silent omission.
        restMusicTrackTitle = restTracks.firstOrNull { it.id == restMusicTrackId }?.title,
        restMusicTrackCount = restTracks.size,
        restMusicLatencyMs = restMusicLatency,
        onRestMusicLatencyChanged = { ms ->
            settingsScope.launch { app.restMusicSettings.saveLatencyOffsetMs(ms) }
        },
        modifier = Modifier.background(FlowtimerColors.ScaffoldBackground),
        onBack = onClose,
    )
}

/**
 * Always-visible glass bottom navigation pill. Four icon-only items; the
 * selected one sits on a white pill with a black glyph (Nothing inverted
 * selection), the rest stay muted.
 *
 * Icon-only was a deliberate change of the tab bar: the German tab names
 * ("Fortschritt") did not fit the 72 dp column in the label role and were
 * cut off mid-word. The names now live in the accessibility label instead
 * of in a text line, so the tab still announces itself to TalkBack.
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
            modifier = Modifier.padding(
                horizontal = FlowtimerSpacing.md,
                vertical = FlowtimerSpacing.sm,
            ),
            horizontalArrangement = Arrangement.spacedBy(FlowtimerSpacing.sm),
        ) {
            NavItem(R.drawable.ic_tab_home, stringResource(R.string.tab_home), selected == AppTab.Home) { onSelect(AppTab.Home) }
            NavItem(R.drawable.ic_tab_exercises, stringResource(R.string.tab_exercises), selected == AppTab.Exercises) { onSelect(AppTab.Exercises) }
            NavItem(R.drawable.ic_tab_build, stringResource(R.string.tab_build), selected == AppTab.Build) { onSelect(AppTab.Build) }
            NavItem(R.drawable.ic_tab_progress, stringResource(R.string.tab_progress), selected == AppTab.Progress) { onSelect(AppTab.Progress) }
        }
    }
}

@Composable
internal fun NavItem(
    iconRes: Int,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    // Equal-sized, identically-shaped pill behind every item; the selected one
    // is filled white (Nothing inverted selection), the rest stay transparent.
    // Icons only: the glyph carries the meaning, the name is announced.
    Box(
        modifier = Modifier
            .size(FlowtimerSize.navItemWidth)
            .heightIn(min = FlowtimerSize.touchTarget)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            // The name is no longer written under the icon, so it has to live
            // on the focusable node itself — a content description on the
            // icon would leave the tab announced without a name.
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // White dot behind the active glyph: the Nothing inverted selection
        // for an icon-only bar. The dot, not a filled block, is what marks
        // the current tab.
        Box(
            modifier = Modifier
                .size(FlowtimerSize.navIndicator)
                .clip(FlowtimerRadius.pill)
                .background(if (selected) FlowtimerColors.TextDisplay else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(iconRes),
                // The label is already on the selectable node above; a second
                // one here would make every tab read itself out twice.
                contentDescription = null,
                tint = if (selected) {
                    if (FlowtimerColors.isDark) FlowtimerColors.Black else FlowtimerColors.OnPrimary
                } else FlowtimerColors.TextSecondary,
                modifier = Modifier.size(FlowtimerSize.navIcon),
            )
        }
    }
}
