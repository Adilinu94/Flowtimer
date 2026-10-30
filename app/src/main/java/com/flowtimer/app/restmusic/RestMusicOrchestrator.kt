package com.flowtimer.app.restmusic

import android.os.SystemClock
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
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
) {

    private data class Config(
        val mode: RestMusicMode,
        val trackId: Long,
        val latencyOffsetMs: Int,
    )

    private enum class Suspension { Transient, Permanent, Unplugged }

    private val _uiState = MutableStateFlow<RestMusicUiState>(RestMusicUiState.Off)
    val uiState: StateFlow<RestMusicUiState> = _uiState.asStateFlow()

    private var tracks: List<RestTrackEntity> = emptyList()
    private var config = Config(RestMusicMode.OFF, RestMusicSettings.NO_TRACK, 0)
    private var lastPlayedId: Long? = null

    private var current: RestTrackEntity? = null
    private var prepared: RestTrackEntity? = null
    private var wasResting = false
    private var deadline: Long? = null
    private var previewActive = false
    private var suspended: Suspension? = null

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

    private fun stopAll() {
        if (current == null && prepared == null && _uiState.value is RestMusicUiState.Off) return
        player.stop()
        current = null
        prepared = null
        suspended = null
        wasResting = false
        _uiState.value = RestMusicUiState.Off
    }

    private fun newRest(state: TimerState) {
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
        _uiState.value = RestMusicUiState.Playing(track.title, drop, desired)
    }

    private fun noFit(track: RestTrackEntity, drops: List<Long>) {
        player.stop()
        _uiState.value = RestMusicUiState.NoFit(track.title, maxRestSec(drops))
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
        val candidates = tracks.filter { track ->
            track.analysisVersion == RestTrackEntity.ANALYSIS_CURRENT &&
                DropTimes.parse(track.dropsMsCsv).isNotEmpty()
        }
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
        player.load(track.id, library.fileFor(track), track.gain.toFloat())
        prepared = track
    }

    private fun onInterruption(interruption: PlayerInterruption) {
        synchronized(this) {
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
    }
}
