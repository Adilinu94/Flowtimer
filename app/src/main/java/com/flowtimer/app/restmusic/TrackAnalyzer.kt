package com.flowtimer.app.restmusic

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.SystemClock
import com.flowtimer.audio.AnalysisLimits
import com.flowtimer.audio.TrackAnalysis
import com.flowtimer.audio.TrackAnalysisPipeline
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Die Datei wurde vor dem Dekodieren abgelehnt; [reason] ist ein Code aus [AnalysisLimits]. */
class TrackAnalysisRejected(val reason: String) : Exception("Analyse abgelehnt: $reason")

/**
 * Dekodiert eine importierte Datei zu mono PCM und schickt sie durch die
 * [TrackAnalysisPipeline] (Bauplan §7).
 */
interface TrackAnalyzer {
    suspend fun analyze(file: File, durationMs: Long, onProgress: (Float) -> Unit): TrackAnalysis
}

/**
 * MediaCodec-Implementierung: MediaExtractor, erster Audio-Track, synchroner
 * Dequeue-Zyklus, Downmix auf mono.
 *
 * Die Rate aus dem Container ist nur die Behauptung; verbindlich ist
 * `INFO_OUTPUT_FORMAT_CHANGED`, weil ein Decoder die Rate aendern darf. Die
 * Pipeline wird deshalb erst danach gebaut.
 *
 * Dieser Pfad ist auf dem Host nicht ausfuehrbar (MediaCodec ist Geraete-API,
 * unter Robolectric liefert er nichts) — er ist kompiliert und im SUMMARY als
 * ungetestet ausgewiesen.
 */
class MediaCodecTrackAnalyzer : TrackAnalyzer {

    override suspend fun analyze(
        file: File,
        durationMs: Long,
        onProgress: (Float) -> Unit,
    ): TrackAnalysis {
        AnalysisLimits.rejectReason(durationMs)?.let { throw TrackAnalysisRejected(it) }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(file.absolutePath)
            val trackIndex = (0 until extractor.trackCount).firstOrNull { index ->
                extractor.getTrackFormat(index)
                    .getString(MediaFormat.KEY_MIME)
                    ?.startsWith("audio/") == true
            } ?: throw IllegalStateException("${file.name}: kein Audio-Track")

            extractor.selectTrack(trackIndex)
            val format = extractor.getTrackFormat(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME)
                ?: throw IllegalStateException("${file.name}: MIME-Typ fehlt")

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()
            return decode(codec, extractor, durationMs, onProgress)
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun decode(
        codec: MediaCodec,
        extractor: MediaExtractor,
        durationMs: Long,
        onProgress: (Float) -> Unit,
    ): TrackAnalysis {
        val info = MediaCodec.BufferInfo()
        var pipeline: TrackAnalysisPipeline? = null
        var channels = 0
        var sampleRate = 0
        var encoding = AudioFormat.ENCODING_PCM_16BIT
        var inputDone = false
        var outputDone = false
        var decodedFrames = 0L
        var idleRounds = 0
        var lastReportMs = 0L

        while (!outputDone) {
            if (!inputDone) {
                val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                if (inputIndex >= 0) {
                    val buffer = codec.getInputBuffer(inputIndex)
                        ?: throw IllegalStateException("Decoder lieferte keinen Input-Buffer")
                    val size = extractor.readSampleData(buffer, 0)
                    if (size < 0) {
                        codec.queueInputBuffer(
                            inputIndex,
                            0,
                            0,
                            0L,
                            MediaCodec.BUFFER_FLAG_END_OF_STREAM,
                        )
                        inputDone = true
                    } else {
                        codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                        extractor.advance()
                    }
                }
            }

            when (val outputIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)) {
                MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    // A decoder that never ends while the input is already
                    // closed would spin forever on a corrupt stream.
                    if (inputDone) {
                        idleRounds++
                        if (idleRounds > MAX_IDLE_ROUNDS) {
                            throw IllegalStateException("Decoder lieferte kein Ende der Spur")
                        }
                    }
                }

                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val outputFormat = codec.outputFormat
                    sampleRate = outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    channels = outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    encoding = if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    } else {
                        AudioFormat.ENCODING_PCM_16BIT
                    }
                    pipeline = TrackAnalysisPipeline(sampleRate, durationMs)
                }

                else -> {
                    if (outputIndex >= 0) {
                        val frames = pipeline
                        if (info.size > 0 && frames != null) {
                            val buffer = codec.getOutputBuffer(outputIndex)
                                ?: throw IllegalStateException("Decoder lieferte keinen Output-Buffer")
                            val mono = toMono(readPcm(buffer, info, encoding), channels)
                            frames.feed(mono)
                            decodedFrames += mono.size

                            val now = SystemClock.elapsedRealtime()
                            if (now - lastReportMs >= PROGRESS_INTERVAL_MS) {
                                lastReportMs = now
                                val totalFrames = durationMs * sampleRate / 1_000
                                val progress = if (totalFrames > 0) {
                                    (decodedFrames.toDouble() / totalFrames).toFloat()
                                } else {
                                    1f
                                }
                                onProgress(progress.coerceIn(0f, 1f))
                            }
                        }
                        codec.releaseOutputBuffer(outputIndex, false)
                        if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                    }
                }
            }
        }

        onProgress(1f)
        val finished = pipeline ?: throw IllegalStateException("Decoder lieferte kein Audio")
        return finished.finish()
    }

    private fun readPcm(
        buffer: ByteBuffer,
        info: MediaCodec.BufferInfo,
        encoding: Int,
    ): FloatArray {
        buffer.position(info.offset)
        buffer.limit(info.offset + info.size)
        buffer.order(ByteOrder.LITTLE_ENDIAN)
        return when (encoding) {
            AudioFormat.ENCODING_PCM_16BIT ->
                FloatArray(info.size / 2) { buffer.short / 32768f }

            AudioFormat.ENCODING_PCM_FLOAT ->
                FloatArray(info.size / 4) { buffer.float }

            AudioFormat.ENCODING_PCM_8BIT ->
                FloatArray(info.size) { ((buffer.get().toInt() and 0xFF) - 128) / 128f }

            else -> throw IllegalStateException("Nicht unterstuetzte PCM-Kodierung $encoding")
        }
    }

    /** Downmix (L + R) * 0.5; mehr als zwei Kanaele werden auf die ersten zwei gekuerzt. */
    private fun toMono(samples: FloatArray, channels: Int): FloatArray = when {
        channels <= 1 -> samples
        channels == 2 -> FloatArray(samples.size / 2) {
            (samples[it * 2] + samples[it * 2 + 1]) * 0.5f
        }

        else -> FloatArray(samples.size / channels) { frame ->
            var sum = 0f
            for (channel in 0 until 2) sum += samples[frame * channels + channel]
            sum * 0.5f
        }
    }

    private companion object {
        const val TIMEOUT_US = 10_000L
        const val PROGRESS_INTERVAL_MS = 100L

        /** 5 s ohne Output nach geschlossenem Input: die Spur ist kaputt (T-23-04). */
        const val MAX_IDLE_ROUNDS = 500
    }
}
