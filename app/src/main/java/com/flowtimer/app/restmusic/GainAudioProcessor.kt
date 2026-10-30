package com.flowtimer.app.restmusic

import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val MIN_PCM16 = -32768f
private const val MAX_PCM16 = 32767f

/** (sample * gain), in Float geklemmt (Int liefe ueber) und dann auf 16 Bit geschnitten. */
internal fun scalePcm16(sample: Short, gain: Float): Short {
    val scaled = (sample * gain).coerceIn(MIN_PCM16, MAX_PCM16)
    return scaled.toInt().toShort()
}

/**
 * Lautheits-Normung als Sample-Skalierung: ExoPlayer klemmt `setVolume` bei 1.0,
 * ein berechneter Gain ueber 1 waere dort wirkungslos.
 *
 * Bleibt auch bei Gain 1 aktiv (eine Pufferkopie), damit ein Song mit anderem
 * Gain keinen Dekoder-Neuaufbau kostet.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class GainAudioProcessor : BaseAudioProcessor() {

    @Volatile
    var gain: Float = 1f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val bytesPerFrame = inputAudioFormat.bytesPerFrame
        val frames = inputBuffer.remaining() / bytesPerFrame
        val output = replaceOutputBuffer(frames * bytesPerFrame).order(ByteOrder.nativeOrder())
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val currentGain = gain
        while (output.remaining() >= 2 && input.remaining() >= 2) {
            output.putShort(scalePcm16(input.short, currentGain))
        }
        output.flip()
        inputBuffer.position(inputBuffer.limit())
    }
}

/** Haengt den Gain-Prozessor in den AudioSink; ohne das bliebe die Normung unsichtbar. */
@androidx.annotation.OptIn(UnstableApi::class)
class RestMusicRenderersFactory(
    context: Context,
    private val audioProcessors: () -> Array<AudioProcessor>,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink =
        DefaultAudioSink.Builder(context)
            .setAudioProcessors(audioProcessors())
            .setEnableFloatOutput(false)
            .setEnableAudioTrackPlaybackParams(false)
            .build()
}
