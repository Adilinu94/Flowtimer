package com.flowtimer.app.restmusic

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GainAudioProcessorTest {

    private val pcm16Stereo = AudioProcessor.AudioFormat(SAMPLE_RATE, CHANNELS, C.ENCODING_PCM_16BIT)

    @Test
    fun unityGainKeepsTheSample() {
        assertEquals(1234.toShort(), scalePcm16(1234, 1f))
    }

    @Test
    fun doubleGainDoublesTheSample() {
        assertEquals(2000.toShort(), scalePcm16(1000, 2f))
        assertEquals((-2000).toShort(), scalePcm16(-1000, 2f))
    }

    @Test
    fun halfGainHalvesTheSample() {
        assertEquals(500.toShort(), scalePcm16(1000, 0.5f))
    }

    @Test
    fun positiveOverflowClampsAtMax() {
        assertEquals(Short.MAX_VALUE, scalePcm16(Short.MAX_VALUE, 2f))
    }

    @Test
    fun negativeOverflowClampsAtMin() {
        assertEquals(Short.MIN_VALUE, scalePcm16(Short.MIN_VALUE, 2f))
    }

    @Test
    fun zeroGainSilences() {
        assertEquals(0.toShort(), scalePcm16(1234, 0f))
    }

    @Test
    fun pcm16InputIsAcceptedAsIs() {
        val processor = GainAudioProcessor()

        assertEquals(pcm16Stereo, processor.configure(pcm16Stereo))
        assertTrue(processor.isActive())
    }

    @Test
    fun floatInputIsRejected() {
        val processor = GainAudioProcessor()
        val floatFormat = AudioProcessor.AudioFormat(SAMPLE_RATE, CHANNELS, C.ENCODING_PCM_FLOAT)

        assertEquals(AudioProcessor.AudioFormat.NOT_SET, processor.configure(floatFormat))
        assertFalse(processor.isActive())
    }

    @Test
    fun gainTwoDoublesEveryFrameOnTheBuffer() {
        val processor = GainAudioProcessor()
        processor.configure(pcm16Stereo)
        processor.flush()
        processor.gain = 2f
        val input = bufferOf(100, -200, 1000, -2000)

        processor.queueInput(input)
        val output = processor.getOutput().order(ByteOrder.nativeOrder())

        assertEquals(8, output.remaining())
        assertEquals(200.toShort(), output.short)
        assertEquals((-400).toShort(), output.short)
        assertEquals(2000.toShort(), output.short)
        assertEquals((-4000).toShort(), output.short)
    }

    private fun bufferOf(vararg samples: Short): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        for (sample in samples) buffer.putShort(sample)
        buffer.flip()
        return buffer
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val CHANNELS = 2
    }
}
