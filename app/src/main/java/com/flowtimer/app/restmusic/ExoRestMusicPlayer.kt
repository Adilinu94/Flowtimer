package com.flowtimer.app.restmusic

import android.content.Context
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import java.io.File
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * ExoPlayer hinter [RestMusicPlayer].
 *
 * Alle Player-Zugriffe laufen auf dem Main-Looper; die oeffentlichen Methoden
 * duerfen von jedem Thread kommen und posten dann dorthin. Die Position wird
 * aus einem Anker plus Uhr geschaetzt, weil `currentPosition` nur auf dem
 * Player-Thread gelesen werden darf, der Orchestrator aber aus seinem Tick liest.
 *
 * Geraeteverhalten (hoerbarer Start, Fokusverlust, Kopfhoerer-ab) ist auf dem
 * Host nicht pruefbar — kein Audio-Ausgabepfad unter Robolectric.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class ExoRestMusicPlayer(context: Context) : RestMusicPlayer {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val gainProcessor = GainAudioProcessor()

    private val events = MutableSharedFlow<PlayerInterruption>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    override val interruptions: Flow<PlayerInterruption> = events.asSharedFlow()

    private val player: ExoPlayer = ExoPlayer.Builder(
        appContext,
        RestMusicRenderersFactory(appContext) { arrayOf(gainProcessor) },
    )
        // setLooper, nicht setPlaybackLooper: 1.11 lehnt den Main-Looper als
        // Playback-Looper ausdruecklich ab; der App-Looper ist gemeint.
        .setLooper(Looper.getMainLooper())
        // Der Fokus wird bewusst selbst verwaltet: request in play(), abandon in
        // pause()/stop(), damit der Orchestrator die Unterbrechung sieht.
        .setAudioAttributes(MEDIA_ATTRIBUTES, /* handleAudioFocus = */ false)
        .setSeekParameters(SeekParameters.EXACT)
        .setWakeMode(C.WAKE_MODE_LOCAL)
        .setHandleAudioBecomingNoisy(true)
        .build()

    @Volatile
    override var currentTrackId: Long? = null
        private set

    @Volatile
    override var isPlaying: Boolean = false
        private set

    private val positionAnchorMs = AtomicLong(0)
    private val positionAnchorAtMs = AtomicLong(0)

    @Volatile
    private var anchorCountsUp = false

    override val positionMs: Long
        get() {
            val anchor = positionAnchorMs.get()
            if (!anchorCountsUp) return anchor
            val drift = (SystemClock.elapsedRealtime() - positionAnchorAtMs.get()).coerceAtLeast(0)
            return anchor + drift
        }

    private var focusRequest: AudioFocusRequest? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        mainHandler.post {
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    // Musik wird nicht geduckt, sondern pausiert; die Rueckgabe
                    // richtet der Orchestrator neu aus.
                    player.pause()
                    markPosition(player.currentPosition, countsUp = false)
                    events.tryEmit(PlayerInterruption.FocusLostTransient)
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    player.pause()
                    markPosition(player.currentPosition, countsUp = false)
                    abandonFocus()
                    events.tryEmit(PlayerInterruption.FocusLostPermanent)
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    events.tryEmit(PlayerInterruption.FocusRegained)
                }
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(playing: Boolean) {
            isPlaying = playing
            markPosition(player.currentPosition, countsUp = playing)
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) {
            markPosition(player.currentPosition, countsUp = player.isPlaying)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            markPosition(0, countsUp = player.isPlaying)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) {
                markPosition(player.currentPosition, countsUp = false)
                events.tryEmit(PlayerInterruption.HeadphonesUnplugged)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            // Missing file, corrupt container or decoder failure: pause, give
            // the focus back and let the orchestrator show a stable state. No
            // automatic retry from here.
            isPlaying = false
            markPosition(player.currentPosition, countsUp = false)
            abandonFocus()
            events.tryEmit(PlayerInterruption.PlaybackFailed)
        }
    }

    init {
        player.addListener(playerListener)
    }

    override fun load(trackId: Long, file: File, gain: Float) = onPlayerThread {
        gainProcessor.gain = gain
        player.setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
        player.prepare()
        player.playWhenReady = false
        currentTrackId = trackId
        markPosition(0, countsUp = false)
    }

    override fun seekTo(positionMs: Long) = onPlayerThread {
        player.seekTo(positionMs.coerceAtLeast(0))
        markPosition(player.currentPosition, countsUp = player.isPlaying)
    }

    override fun play() = onPlayerThread {
        requestFocus()
        player.play()
        markPosition(player.currentPosition, countsUp = true)
    }

    override fun pause() = onPlayerThread {
        player.pause()
        markPosition(player.currentPosition, countsUp = false)
        abandonFocus()
    }

    override fun stop() = onPlayerThread {
        player.stop()
        markPosition(0, countsUp = false)
        abandonFocus()
    }

    override fun release() = onPlayerThread {
        player.removeListener(playerListener)
        player.release()
        abandonFocus()
        isPlaying = false
    }

    private fun requestFocus() {
        if (focusRequest != null) return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(FOCUS_ATTRIBUTES)
            .setOnAudioFocusChangeListener(focusListener, mainHandler)
            .build()
        val granted = try {
            audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: Exception) {
            false
        }
        if (granted) {
            focusRequest = request
        } else {
            player.pause()
            markPosition(player.currentPosition, countsUp = false)
            events.tryEmit(PlayerInterruption.FocusLostPermanent)
        }
    }

    private fun abandonFocus() {
        val request = focusRequest ?: return
        focusRequest = null
        try {
            audioManager.abandonAudioFocusRequest(request)
        } catch (_: Exception) {
            // Best-effort — das System gibt den Fokus auch beim Prozessende frei.
        }
    }

    private fun markPosition(positionMs: Long, countsUp: Boolean) {
        positionAnchorMs.set(positionMs.coerceAtLeast(0))
        positionAnchorAtMs.set(SystemClock.elapsedRealtime())
        anchorCountsUp = countsUp
    }

    private fun onPlayerThread(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private companion object {
        val MEDIA_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val FOCUS_ATTRIBUTES: PlatformAudioAttributes = PlatformAudioAttributes.Builder()
            .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
            .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
    }
}
