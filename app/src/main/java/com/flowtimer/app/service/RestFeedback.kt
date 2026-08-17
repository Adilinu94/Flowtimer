package com.flowtimer.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

object RestFeedback {

    /**
     * End-of-rest feedback: vibration plus the chime when Bluetooth audio is
     * connected (v1.0 gym-quietness rule). [volume] scales the chime (UAT).
     */
    fun play(context: Context, soundUri: String?, volume: Float = 1f) {
        vibrate(context)
        if (isBluetoothAudioConnected(context)) {
            playSound(context, soundUri, volume)
        }
    }

    /**
     * Settings preview (UAT): plays the selected chime at the given volume
     * on whatever output is active — no vibration, no Bluetooth gate, so
     * the user always hears what they configured.
     */
    fun preview(context: Context, soundUri: String?, volume: Float) {
        playSound(context, soundUri, volume)
    }

    fun isBluetoothAudioConnected(context: Context): Boolean {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        return devices.any { device ->
            (device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO) && device.isSink
        }
    }

    private fun vibrate(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val effect = VibrationEffect.createOneShot(1000L, VibrationEffect.DEFAULT_AMPLITUDE)
        vibrator.vibrate(effect)
    }

    private fun playSound(context: Context, soundUri: String?, volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        if (!soundUri.isNullOrEmpty()) {
            try {
                val player = MediaPlayer().apply {
                    setDataSource(context, Uri.parse(soundUri))
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build(),
                    )
                    setVolume(clamped, clamped)
                    setOnCompletionListener { it.release() }
                    prepare()
                    start()
                }
            } catch (_: Exception) {
                playTone(clamped)
            }
        } else {
            playTone(clamped)
        }
    }

    private fun playTone(volume: Float) {
        val tone = ToneGenerator(AudioManager.STREAM_ALARM, (volume * 100).toInt().coerceIn(0, 100))
        tone.startTone(ToneGenerator.TONE_PROP_BEEP, 800)
        Handler(Looper.getMainLooper()).postDelayed({ tone.release() }, 1500L)
    }
}
