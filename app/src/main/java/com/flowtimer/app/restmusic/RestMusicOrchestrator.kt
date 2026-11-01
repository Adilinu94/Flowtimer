package com.flowtimer.app.restmusic

import android.os.SystemClock
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Verbindet Timer und Wiedergabe: waehlt den Song, rechnet
 * `drop − remaining − latencyOffset` und richtet bei jedem Tick neu aus.
 *
 * `onTimerState` ist bewusst synchron und liest nur Cache-Felder, die vier
 * Sammler im [scope] aktuell halten — im Moment des Restendes darf keine
 * Coroutine und kein Fremd-Thread dazwischenliegen.
 *
 * Der Stopp haengt an `sessionActive`, nicht an `restTargetSeconds`: `advanceToNext()`
 * setzt das Restziel auf 0, waehrend die Session weiterlaeuft (K1) — dann wird
 * nur der naechste Song vorgeladen.
 */
class RestMusicOrchestrator(
    private val player: RestMusicPlayer,
    private val library: RestMusicLibrary,
    private val settings: RestMusicPreferences,
    private val scope: CoroutineScope,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
    private val now: () -> Long = { System.currentTimeMillis() },
    private val random: Random = Random.Default,
    private val onMeasurement: (RestMusicMeasurement) -> Unit = {},
) {

    private data class Config(
        val mode: RestMusicMode,
        val trackId: Long,
        val latencyOffsetMs: Int,
    )

    private enum class Suspension { Transient, Permanent, Unplugged, Failed }

    private val _uiState = MutableStateFlow<RestMusicUiState>(RestMusicUiState.Off)
    val uiState: StateFlow<RestMusicUiState> = _uiState.asStateFlow()

    private var tracks: List<RestTrackEntity> = emptyList()
    private var config = Config(RestMusicMode.OFF, RestMusicSettings.NO_TRACK, 0)
    private var lastPlayedId: Long? = null

    private var current: RestTrackEntity? = null
    private var prepared: RestTrackEntity? = null
    private var wasResting = false
    private var deadline: Long? = null
    private var currentDropMs: Long? = null
    private var currentStartMs: Long? = null
    private var previewActive = false
    private var suspended: Suspension? = null

    private var editorJob: Job? = null
    private var editorTrack: RestTrackEntity? = null
    private var editorDropMs = 0L
    private val _editorPosition = MutableStateFlow(0L)

    /**
     * Die Stelle, die gerade zu hoeren ist: Dateiposition minus Latenz-Offset,
     * dasselbe Modell wie bei der Rest-Ausrichtung. So deckt sich der Playhead
     * im Editor mit dem Drop, den der Nutzer hoert, auch ueber Bluetooth.
     */
    val editorPosition: StateFlow<Long> = _editorPosition.asStateFlow()
    private val _editorPlaying = MutableStateFlow(false)
    val editorPlaying: StateFlow<Boolean> = _editorPlaying.asStateFlow()

    init {
        scope.launch {
            library.observeAll().collect { tracks = it }
        }
        scope.launch {
            combine(settings.mode, settings.trackId, settings.latencyOffsetMs) { mode, trackId, offset ->
                Config(mode, trackId, offset)
            }.collect { next ->
                if (next != config) prepared = null
                config = next
            }
        }
        scope.launch {
            settings.lastTrackId.collect { id ->
                if (id != RestMusicSettings.NO_TRACK) lastPlayedId = id
            }
        }
        scope.launch {
            player.interruptions.collect(::onInterruption)
        }
    }

    /**
     * Die Reihenfolge der Zweige ist verbindlich: ein Nudge laeuft durch einen
     * transienten Idle-Zustand ohne Deadline und darf das Lied nicht anfassen.
     */
    @Synchronized
    fun onTimerState(state: TimerState) {
        if (previewActive) return

        val resting = state.sessionActive &&
            state.restTargetSeconds > 0 &&
            state.phase != TimerPhase.Overtime

        // The measurement belongs to the transition out of the rest, before
        // prepareNext() loads the following song and resets the position.
        if (wasResting && !resting && state.sessionActive && suspended == null) {
            measure()
        }

        when {
            !state.sessionActive -> stopAll()
            resting && !wasResting -> newRest(state)
            resting && state.targetEndElapsed != null -> {
                deadline = state.targetEndElapsed
                align(state.targetEndElapsed)
            }
            state.phase == TimerPhase.Paused -> player.pause()
            !resting && current != null -> prepareNext()
        }
        wasResting = resting
    }

    /** Vorhoeren im Editor: Timer-Ereignisse werden ignoriert, bis der Modus endet. */
    @Synchronized
    fun setPreviewMode(active: Boolean) {
        previewActive = active
        if (!active) player.pause()
    }

    @Synchronized
    fun preview(trackId: Long, dropMs: Long) {
        previewActive = true
        currentDropMs = null
        val track = tracks.firstOrNull { it.id == trackId } ?: return
        if (player.currentTrackId != track.id) {
            player.load(track.id, library.fileFor(track), track.gain.toFloat())
        }
        player.seekTo((dropMs - PREVIEW_LEAD_MS).coerceAtLeast(0))
        player.play()
        scope.launch {
            delay(PREVIEW_LEAD_MS + PREVIEW_TAIL_MS)
            if (previewActive) player.pause()
        }
    }

    @Synchronized
    fun stopPreview() {
        previewActive = false
        player.pause()
    }

    /**
     * Editor-Wiedergabe: setzt [EDITOR_PREROLL_MS] vor dem Drop ein, damit der
     * Aufbau zu hoeren ist — nur so laesst sich beurteilen, ob der Marker zu
     * frueh oder zu spaet sitzt. Laeuft dann weiter, springt am Songende an
     * denselben Einsatz zurueck und blockiert die Rest-Ausrichtung, solange
     * der Editor offen ist. Slider, Ziehen und Feinschritte rufen
     * [seekEditorPreview] auf.
     */
    @Synchronized
    fun startEditorPreview(trackId: Long, dropMs: Long) {
        val track = tracks.firstOrNull { it.id == trackId } ?: return
        previewActive = true
        editorTrack = track
        editorDropMs = dropMs.coerceIn(0L, track.durationMs)
        currentDropMs = null
        currentStartMs = null
        if (!library.exists(track)) {
            _editorPlaying.value = false
            return
        }
        if (player.currentTrackId != track.id) {
            player.load(track.id, library.fileFor(track), track.gain.toFloat())
        }
        player.seekTo(editorStartMs())
        player.play()
        _editorPosition.value = heard(editorStartMs())
        _editorPlaying.value = true
        editorJob?.cancel()
        editorJob = scope.launch {
            while (isActive) {
                val position = player.positionMs.coerceIn(0L, track.durationMs)
                _editorPosition.value = heard(position)
                if (position >= track.durationMs - EDITOR_LOOP_MARGIN_MS) {
                    player.seekTo(editorStartMs())
                    _editorPosition.value = heard(editorStartMs())
                    if (_editorPlaying.value) player.play()
                }
                delay(EDITOR_TICK_MS)
            }
        }
    }

    private fun editorStartMs(): Long = (editorDropMs - EDITOR_PREROLL_MS).coerceAtLeast(0L)

    private fun heard(positionMs: Long): Long = (positionMs - config.latencyOffsetMs).coerceAtLeast(0L)

    /** Der Drop wurde verschoben; die Wiedergabe setzt mit Vorlauf davor neu ein. */
    @Synchronized
    fun seekEditorPreview(dropMs: Long) {
        val track = editorTrack ?: return
        editorDropMs = dropMs.coerceIn(0L, track.durationMs)
        player.seekTo(editorStartMs())
        _editorPosition.value = heard(editorStartMs())
        if (_editorPlaying.value) player.play()
    }

    /** Kleiner Start/Pause-Knopf: Start setzt immer mit Vorlauf vor dem Drop auf. */
    @Synchronized
    fun toggleEditorPreview() {
        val track = editorTrack ?: return
        if (_editorPlaying.value) {
            player.pause()
            _editorPlaying.value = false
        } else {
            editorDropMs = editorDropMs.coerceIn(0L, track.durationMs)
            player.seekTo(editorStartMs())
            player.play()
            _editorPosition.value = heard(editorStartMs())
            _editorPlaying.value = true
        }
    }

    @Synchronized
    fun stopEditorPreview() {
        previewActive = false
        editorJob?.cancel()
        editorJob = null
        editorTrack = null
        _editorPlaying.value = false
        player.pause()
    }

    private fun stopAll() {
        if (current == null && prepared == null && _uiState.value is RestMusicUiState.Off) return
        player.stop()
        current = null
        prepared = null
        currentDropMs = null
        currentStartMs = null
        suspended = null
        wasResting = false
        _uiState.value = RestMusicUiState.Off
    }

    private fun newRest(state: TimerState) {
        currentDropMs = null
        currentStartMs = null
        val track = chooseTrack()
        if (track == null) {
            player.stop()
            current = null
            prepared = null
            _uiState.value = if (config.mode == RestMusicMode.OFF) {
                RestMusicUiState.Off
            } else {
                RestMusicUiState.NoTracks
            }
            return
        }

        suspended = null
        prepared = null
        current = track
        if (!library.exists(track)) {
            // The row can outlive the file (external cleanup, failed delete).
            // Do not hand a missing path to the player and claim Playing.
            failPlayback(track)
            return
        }
        if (player.currentTrackId != track.id) {
            player.load(track.id, library.fileFor(track), track.gain.toFloat())
        }
        lastPlayedId = track.id
        scope.launch {
            library.markPlayed(track.id, now())
            settings.saveLastTrackId(track.id)
        }

        val end = state.targetEndElapsed ?: return
        deadline = end
        align(end)
    }

    private fun align(deadlineMs: Long) {
        val track = current ?: return
        val remaining = deadlineMs - clock()
        if (remaining <= 0) return
        if (suspended != null) return

        val drops = DropTimes.parse(track.dropsMsCsv)
        if (remaining > track.durationMs) {
            noFit(track, drops)
            return
        }
        val drop = pickDrop(drops, remaining) ?: run {
            noFit(track, drops)
            return
        }

        val desired = (drop - remaining - config.latencyOffsetMs).coerceAtLeast(0)
        if (player.currentTrackId != track.id) {
            player.load(track.id, library.fileFor(track), track.gain.toFloat())
        }
        if (abs(player.positionMs - desired) > SEEK_TOLERANCE_MS) {
            player.seekTo(desired)
        }
        player.play()
        currentDropMs = drop
        currentStartMs = desired
        _uiState.value = RestMusicUiState.Playing(track.title, drop, desired)
    }

    private fun noFit(track: RestTrackEntity, drops: List<Long>) {
        player.stop()
        currentDropMs = null
        currentStartMs = null
        _uiState.value = RestMusicUiState.NoFit(track.title, maxRestSec(drops))
    }

    private fun failPlayback(track: RestTrackEntity) {
        suspended = Suspension.Failed
        player.stop()
        currentDropMs = null
        currentStartMs = null
        _uiState.value = RestMusicUiState.PlaybackFailed(track.title)
    }

    /**
     * One sample at the end of a rest. The tick arrives up to 200 ms late, so
     * the position is projected back onto the deadline before comparing it to
     * the drop. The audible delta adds the configured output latency back.
     */
    private fun measure() {
        val end = deadline ?: return
        val drop = currentDropMs ?: return
        val overshoot = (clock() - end).coerceAtLeast(0)
        val positionAtDeadline = (player.positionMs - overshoot).coerceAtLeast(0)
        val delta = positionAtDeadline - drop
        val offset = config.latencyOffsetMs
        onMeasurement(
            RestMusicMeasurement(
                dropMs = drop,
                deadlineElapsedMs = end,
                startMs = currentStartMs ?: 0,
                positionAtDeadlineMs = positionAtDeadline,
                deltaMs = delta,
                offsetMs = offset,
                audibleDeltaMs = delta + offset,
            ),
        )
        currentDropMs = null
    }

    /** Die laengste Pause, die der Song noch bedienen kann (Obergrenze, nicht Untergrenze). */
    private fun maxRestSec(drops: List<Long>): Int {
        val latest = drops.maxOrNull() ?: return 0
        return ((latest - config.latencyOffsetMs) / 1000).toInt().coerceAtLeast(0)
    }

    private fun pickDrop(drops: List<Long>, remaining: Long): Long? {
        val target = remaining + config.latencyOffsetMs
        val primary = current?.primaryDropMs
        if (primary != null && primary in drops && primary >= target) return primary
        return drops.sorted().firstOrNull { it >= target }
    }

    private fun chooseTrack(): RestTrackEntity? {
        val candidates = tracks.filter { it.isPlayable() }
        return when (config.mode) {
            RestMusicMode.OFF -> null
            // Ein Song ohne Drop wird nicht ersetzt — er ist fuer die Ausrichtung gesperrt.
            RestMusicMode.FIXED -> candidates.firstOrNull { it.id == config.trackId }
            RestMusicMode.RANDOM -> {
                val withoutLast = candidates.filter { it.id != lastPlayedId }
                (withoutLast.ifEmpty { candidates }).randomOrNull(random)
            }
        }
    }

    /** Waehrend des Satzes den naechsten Song laden; das laufende Lied bleibt unangetastet. */
    private fun prepareNext() {
        if (prepared != null || player.isPlaying) return
        val track = chooseTrack() ?: return
        if (!library.exists(track)) return
        player.load(track.id, library.fileFor(track), track.gain.toFloat())
        prepared = track
    }

    private fun onInterruption(interruption: PlayerInterruption) {
        synchronized(this) {
            if (previewActive) {
                // Der Editor hat den Player uebernommen. Ein Fokusverlust oder
                // eine defekte Datei darf die naechste Rest-Ausrichtung nicht
                // als Fehler markieren; der Nutzer startet selbst neu.
                _editorPlaying.value = false
                player.pause()
                return
            }
            when (interruption) {
                PlayerInterruption.FocusLostTransient -> {
                    suspended = Suspension.Transient
                    player.pause()
                }
                PlayerInterruption.FocusLostPermanent -> {
                    suspended = Suspension.Permanent
                    player.pause()
                }
                PlayerInterruption.HeadphonesUnplugged -> {
                    suspended = Suspension.Unplugged
                    player.pause()
                }
                PlayerInterruption.PlaybackFailed -> {
                    val track = current
                    if (track != null) {
                        failPlayback(track)
                    } else {
                        suspended = Suspension.Failed
                        player.stop()
                        currentDropMs = null
                        currentStartMs = null
                        _uiState.value = RestMusicUiState.NoTracks
                    }
                }
                PlayerInterruption.FocusRegained -> {
                    if (suspended == Suspension.Transient) {
                        suspended = null
                        val end = deadline
                        if (end != null) align(end) else player.play()
                    }
                }
            }
        }
    }

    private companion object {
        /** Kein Seek, wenn die Position schon im Band liegt — sonst seekt jeder Tick. */
        const val SEEK_TOLERANCE_MS = 300L

        /** Vorhoeren beginnt so weit vor dem Marker … */
        const val PREVIEW_LEAD_MS = 3_000L

        /** … und laeuft so weit darueber hinaus. */
        const val PREVIEW_TAIL_MS = 1_500L

        /** Vorlauf im Editor: rund zwei Takte bei 128 BPM. */
        const val EDITOR_PREROLL_MS = 4_000L

        /** Editor-Ticker: 20 Positionsupdates pro Sekunde. */
        const val EDITOR_TICK_MS = 50L

        /** So kurz vor dem Songende springt die Editor-Schleife zum Drop zurueck. */
        const val EDITOR_LOOP_MARGIN_MS = 150L
    }
}
