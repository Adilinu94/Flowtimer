package com.flowtimer.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.ToneGenerator
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.net.toUri
import com.flowtimer.app.R

object RestFeedback {

    private val lock = Any()

    /**
     * Extra loudness for the chime and the announcement, in milli-decibels.
     *
     * The app's own volume slider can only scale *within* the system stream
     * volume (the alarm stream was at 7 of 15 on the test device), and the
     * bundled files already peak at -2 dBFS. So the player is as loud as it
     * can get — and still loses against music. The LoudnessEnhancer is the
     * platform's answer for exactly this: a gain stage behind the player.
     * Devices that do not implement it simply ignore it.
     */
    private const val LOUDNESS_GAIN_MB = 600

    /**
     * Playback speed of the countdown-from-ten announcement.
     *
     * Measured on the bundled file (hull curve, 25 ms windows): the speech
     * runs from 0.05 s to 8.82 s — eleven segments, "10" … "1" plus the
     * "GO" — followed by 3.2 s of silence. At normal speed the "GO" is
     * therefore heard while the display still shows ~1.9 s.
     *
     * At 0.81 the numbers land on their own second ("10" at 9.94 s, "9" at
     * 9.01 s, "1" at 1.03 s) and the "GO" starts exactly when the display
     * reaches zero. The pitch stays unchanged (PlaybackParams changes the
     * speed, not the pitch).
     */
    private const val COUNTDOWN_SPEED = 0.81f

    // Pre-warmed player for the end-of-rest chime (UAT: synchronous prepare()
    // of a custom MP3 costs several hundred ms and delayed the tone ~1 s).
    // Keyed by uri|volume — consumed by play() so exactly one start per prepare.
    private var preparedPlayer: MediaPlayer? = null
    private var preparedKey: String? = null

    /**
     * End-of-rest feedback: vibration plus the chime when a headphone/headset
     * output is connected (gym-quietness rule — never the phone speaker).
     * [volume] scales the chime, [vibrationMs] the vibration, [soundEnabled]
     * disables the chime entirely (vibration only) and [duckAudio] briefly
     * lowers other audio so the chime stays audible (UAT).
     */
    fun play(
        context: Context,
        soundUri: String?,
        volume: Float = 1f,
        vibrationMs: Long = 1000L,
        soundEnabled: Boolean = true,
        duckAudio: Boolean = true,
    ) {
        vibrate(context, vibrationMs)
        // "Nur Vibration": sound fully off — no chime, no ducking.
        if (!soundEnabled) return
        if (!isHeadphoneConnected(context)) return
        // UAT: briefly duck other audio (music/podcast) so the chime is
        // audible; abandoned as soon as playback finishes.
        val duck = if (duckAudio) requestDuck(context) else null
        playSound(context, soundUri, volume) {
            duck?.let { abandonDuck(context, it) }
        }
    }

    /**
     * Pre-warms the chime while the countdown is still running: prepare() is
     * the expensive half of playback, paid here instead of at time zero.
     * Best-effort — play() falls back to a cold player when keys mismatch.
     */
    fun prepare(context: Context, soundUri: String?, volume: Float) {
        val key = "$soundUri|$volume"
        synchronized(lock) {
            if (preparedKey == key) return
            preparedPlayer?.release()
            preparedPlayer = null
            preparedKey = null
        }
        if (soundUri.isNullOrEmpty()) return
        try {
            val player = buildPlayer(
                context,
                soundUri,
                volume.coerceIn(0f, 1f),
                // Same sink the playback uses, so the pre-warmed player is
                // pinned to the headset as well.
                headphoneSink(context),
            )
            player.prepare()
            synchronized(lock) {
                if (preparedKey == null) {
                    preparedPlayer = player
                    preparedKey = key
                } else {
                    // A fresher prepare() already won the race.
                    player.release()
                }
            }
        } catch (_: Exception) {
            // Pre-warm only — the cold path in playSound() stays intact.
        }
    }

    /**
     * Settings preview (UAT): plays the selected chime at the given volume.
     * It obeys the same gym-quietness gate as [play] — only through a connected
     * headphone/headset, never the phone speaker. Without one it stays silent.
     */
    fun preview(context: Context, soundUri: String?, volume: Float) {
        if (isHeadphoneConnected(context)) {
            playSound(context, soundUri, volume) {}
        }
    }

    /** Settings preview (UAT): fires the vibration alone at the configured duration. */
    fun previewVibration(context: Context, durationMs: Long) {
        vibrate(context, durationMs)
    }

    /**
     * Light haptic punctuation (anti-slop "haptics are punctuation"): a short,
     * low-amplitude tick on confirmations (set logged, session finished) —
     * clearly distinct from the 100 ms+ rest-end alert.
     */
    fun tick(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return
        try {
            vibrator.vibrate(VibrationEffect.createOneShot(15L, 128))
        } catch (_: Exception) {
            // Best-effort — a rejected tick must never break a confirm.
        }
    }

    /**
     * Distinct double-tick for a sensor-triggered transition. The paired pulse
     * makes the otherwise invisible automation legible when the user is
     * holding the phone at the moment the rest begins.
     */
    fun sensorTrigger(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return
        val effect = VibrationEffect.createWaveform(
            longArrayOf(0L, 16L, 55L, 16L),
            intArrayOf(0, 128, 0, 180),
            -1,
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(
                    effect,
                    VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_TOUCH)
                        .build(),
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        } catch (_: Throwable) {
            // Best-effort — sensor feedback must never interrupt the session.
        }
    }

    fun isHeadphoneConnected(context: Context): Boolean = headphoneSink(context) != null

    /**
     * The headphone/headset output the chime may route to, or null. Media-capable
     * outputs only: A2DP (classic Bluetooth), BLE headsets/speakers (LE Audio),
     * and wired/USB headsets. SCO is deliberately excluded — it is call audio
     * (HFP), and forcing a media stream onto it produced silence (regression:
     * the old setPreferredDevice call picked the SCO device before A2DP).
     */
    private fun headphoneSink(context: Context): AudioDeviceInfo? {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { device ->
            device.isSink && isHeadphone(device)
        }
    }

    private fun isHeadphone(device: AudioDeviceInfo): Boolean = when (device.type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER -> true
        else -> false
    }

    /**
     * Requests transient focus with ducking so the currently-playing app
     * lowers its volume while our chime plays (automatic ducking, API 26+).
     * Returns the request to abandon later, or null when ducking is not
     * granted — playback still proceeds in that case.
     */
    private fun requestDuck(context: Context): AudioFocusRequest? {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(
                // USAGE_MEDIA on purpose: the ducking is decided by the
                // focus request, and an alarm-usage request is not honoured
                // as a ducking request — the focus stack never showed it, so
                // the switch did nothing. The playback itself keeps its own
                // alarm attributes (and its headset routing).
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .build()
        val granted = try {
            audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        } catch (_: Exception) {
            false
        }
        return if (granted) request else null
    }

    /** Restores the ducked apps' volume; safe to call more than once. */
    private fun abandonDuck(context: Context, request: AudioFocusRequest) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        try {
            audioManager.abandonAudioFocusRequest(request)
        } catch (_: Exception) {
            // Best-effort — the system also releases focus if the process dies.
        }
    }

    /**
     * UAT: explicit waveform amplitude instead of DEFAULT_AMPLITUDE (some
     * devices map DEFAULT to a near-imperceptible pulse) and alarm-usage
     * attributes so Doze cannot defer the pulse.
     *
     * The usage hint travels via VibrationAttributes on API 33+ and via
     * AudioAttributes below that. The version gate matters: the
     * `vibrate(VibrationEffect, VibrationAttributes)` overload only exists
     * from API 33, but this was gated on S (31) — on Android 12/12L that
     * raises NoSuchMethodError, which is an Error and would have sailed past
     * the `catch (Exception)` below straight into a crash.
     */
    private fun vibrate(context: Context, durationMs: Long) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return
        val duration = durationMs.coerceIn(100L, 2000L)
        // One-shot with explicit amplitude: createWaveform needs matching
        // timing/amplitude arrays and crashed on mismatch (UAT regression).
        val effect = VibrationEffect.createOneShot(duration, 255)
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                vibrator.vibrate(
                    effect,
                    VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build(),
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(
                    effect,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
            }
        } catch (_: Throwable) {
            // A rejected vibration (OEM policy, missing overload) must not take
            // the chime down — Throwable, not Exception, so a linkage error on
            // an unexpected OEM build is contained too.
        }
    }

    private fun playSound(context: Context, soundUri: String?, volume: Float, onFinished: () -> Unit) {
        val clamped = volume.coerceIn(0f, 1f)
        if (!soundUri.isNullOrEmpty()) {
            // The sink the chime is allowed to use. Passing it explicitly is
            // what keeps the alarm usage off the phone speaker — see
            // [buildPlayer].
            val sink = headphoneSink(context)
            val prepared = takePreparedPlayer(soundUri, clamped)
            val player = prepared ?: try {
                buildPlayer(context, soundUri, clamped, sink).apply { prepare() }
            } catch (_: Exception) {
                null
            }
            if (player != null) {
                try {
                    // Attached after prepare(): the audio session must exist.
                    val enhancer = attachLoudnessEnhancer(player)
                    player.setOnCompletionListener {
                        it.release()
                        enhancer?.release()
                        onFinished()
                    }
                    player.start()
                    return
                } catch (_: Exception) {
                    player.release()
                }
            }
            // MediaPlayer failed: the tone fallback uses STREAM_MUSIC, which
            // follows the headphone/A2DP sink — never the phone speaker.
        }
        playTone(clamped, onFinished)
    }

    /** Hands out the pre-warmed player when it matches uri/volume exactly. */
    private fun takePreparedPlayer(soundUri: String, volume: Float): MediaPlayer? {
        val key = "$soundUri|$volume"
        synchronized(lock) {
            val player = preparedPlayer
            if (player != null && preparedKey == key) {
                preparedPlayer = null
                preparedKey = null
                return player
            }
        }
        return null
    }

    /**
     * The attributes the chime plays and requests focus with.
     *
     * API 28+ (P): USAGE_ALARM + CONTENT_TYPE_SONIFICATION — the chime is an
     * alert, not media.
     *
     * - The alarm stream is **not** silenced by the ringer switch. On the
     *   USAGE_MEDIA path a silent phone swallowed the whole BT output, so the
     *   end of a rest passed by in silence — the exact failure a timer must
     *   not have.
     * - It follows the alarm volume, not the media volume, so the chime does
     *   not disappear when the phone is on 5/15 for music.
     *
     * API 26/27 (O): `setPreferredDevice()` does not exist yet, and the alarm
     * usage would route to the **phone speaker** — with a Bluetooth headset
     * connected. That would break the gym-quietness rule, so the media usage
     * stays there: the chime goes to the headset, and a silenced phone still
     * swallows it. Two old Android versions, one trade-off, documented.
     */
    internal fun chimeAudioAttributes(): AudioAttributes =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        } else {
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
        }

    private fun buildPlayer(
        context: Context,
        soundUri: String,
        volume: Float,
        sink: AudioDeviceInfo?,
    ): MediaPlayer {
        return MediaPlayer().apply {
            setDataSource(context, soundUri.toUri())
            setAudioAttributes(chimeAudioAttributes())
            // Only ever the headset — never the SCO call device, never the
            // speaker. A null sink means "no headset": the gate in play()/
            // preview() has already refused to play in that case.
            // (API 28+ only — see [chimeAudioAttributes].)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                sink?.let { setPreferredDevice(it) }
            }
            setVolume(volume, volume)
            setOnCompletionListener { it.release() }
        }
    }

    /**
     * The platform's loudness stage behind a prepared player.
     *
     * The app's own volume slider cannot exceed the system stream volume, so
     * a chime at 100 % is still 47 % of the device's alarm level on the test
     * phone. This is the only lever left that does not touch the system
     * settings — and it is exactly what the platform provides for it.
     *
     * Returns null when the device does not implement the effect; the
     * playback then simply stays as loud as the stream allows.
     */
    private fun attachLoudnessEnhancer(player: MediaPlayer): LoudnessEnhancer? {
        return try {
            val session = player.audioSessionId
            if (session == 0) return null
            // The platform API has no "isAvailable" query any more: either the
            // effect exists for this session or the constructor throws.
            LoudnessEnhancer(session).apply {
                setTargetGain(LOUDNESS_GAIN_MB)
                enabled = true
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun playTone(volume: Float, onFinished: () -> Unit) {
        val tone = try {
            // STREAM_MUSIC, not STREAM_ALARM: the ToneGenerator cannot be
            // pinned to a device, and the alarm stream would land on the
            // phone speaker. The tone is the fallback for a missing sound
            // file, so the gym rule wins there.
            ToneGenerator(AudioManager.STREAM_MUSIC, (volume * 100).toInt().coerceIn(0, 100))
        } catch (_: Exception) {
            onFinished()
            return
        }
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 800)
        Handler(Looper.getMainLooper()).postDelayed({
            tone.release()
            onFinished()
        }, 1500L)
    }

    /**
     * The spoken time announcement: one minute, thirty seconds, a countdown
     * from ten. The files ship with the app (`res/raw`), so the announcement
     * works without a picked sound and without network.
     *
     * The countdown-from-ten file is played slower (see [COUNTDOWN_SPEED]) so
     * that its "GO" lands exactly on zero; the other two are announcements,
     * not a cadence, and run at normal speed.
     *
     * The countdown-from-ten file *is* the end signal — it counts down to
     * zero — so in this mode the end-of-rest chime is replaced by it (see
     * [com.flowtimer.app.data.SoundMode]).
     */
    fun announce(context: Context, remainingSeconds: Int, volume: Float) {
        val raw: Int
        val speed: Float
        when (remainingSeconds) {
            60 -> {
                raw = R.raw.announce_1min
                speed = 1f
            }
            30 -> {
                raw = R.raw.announce_30s
                speed = 1f
            }
            10 -> {
                raw = R.raw.announce_10s
                speed = COUNTDOWN_SPEED
            }
            else -> return
        }
        val sink = headphoneSink(context)
        val fd = try {
            context.resources.openRawResourceFd(raw)
        } catch (_: Exception) {
            return
        } ?: return
        try {
            val player = MediaPlayer().apply {
                setDataSource(fd.fileDescriptor, fd.startOffset, fd.declaredLength)
                setAudioAttributes(chimeAudioAttributes())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    sink?.let { setPreferredDevice(it) }
                }
                setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
                prepare()
            }
            val enhancer = attachLoudnessEnhancer(player)
            player.setOnCompletionListener {
                it.release()
                enhancer?.release()
                fd.close()
            }
            if (speed != 1f) {
                // PlaybackParams changes the speed, not the pitch.
                player.playbackParams = PlaybackParams().setSpeed(speed)
            }
            player.start()
        } catch (_: Exception) {
            fd.close()
        }
    }
}
