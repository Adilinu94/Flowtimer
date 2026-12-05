package com.flowtimer.app.sensor.ble

import com.flowtimer.sensor.domain.SampleTimingQuality
import com.flowtimer.sensor.domain.SensorSample
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToLong

/**
 * Stateful device-time → monotonic-time conversion (plan §5.4).
 *
 * The wire timestamp is a uint32 `millis()` of the chip. This class:
 * - unwraps it to a monotonic [Long] across the 2^32 wrap (~49.7 days),
 * - passes v2 batches through immediately (20 ms spacing is guaranteed),
 * - holds exactly ONE v1 batch back and interpolates its intra-batch
 *   positions between its own base timestamp and the NEXT batch's base
 *   ([SampleTimingQuality.INTERPOLATED]) — v1 firmware gives no spacing
 *   guarantee, so the parser's nominal 20 ms positions must not be trusted,
 * - flushes a held v1 batch as [SampleTimingQuality.ESTIMATED] when no
 *   successor arrives within [flushTimeoutMs], bounding live latency;
 *   calibration discards ESTIMATED samples for axis/threshold derivation,
 * - resynchronises on backward epoch jumps (chip reboot) instead of
 *   fabricating negative or absurd durations.
 *
 * Missing batches produce NO invented samples — the gap stays visible in
 * the dedup/health counters upstream.
 */
class LegacyBatchTimebase(
    private val scope: CoroutineScope,
    private val flushTimeoutMs: Long = DEFAULT_FLUSH_TIMEOUT_MS,
    private val onEmit: (List<SensorSample>) -> Unit,
) {
    private class HeldBatch(
        val samples: List<SensorSample>,
        val baseUnwrappedMs: Long,
    )

    private var held: HeldBatch? = null
    private var flushJob: Job? = null
    private var lastRaw32: Long? = null
    private var epochOffsetMs: Long = 0L

    var exactSamples = 0
        private set
    var interpolatedSamples = 0
        private set
    var estimatedSamples = 0
        private set

    /**
     * Offers one parsed batch. The first sample's timestamp is the raw
     * unsigned-32 batch base produced by [BleProtocolParser].
     */
    @Synchronized
    fun offer(samples: List<SensorSample>) {
        if (samples.isEmpty()) return
        val rawBase = samples.first().timestampMs and 0xFFFF_FFFFL
        val base = unwrap(rawBase)
        when (samples.first().protocolVersion) {
            BleProtocolParser.PROTOCOL_VERSION_V2 -> {
                flushHeldEstimated()
                emit(samples.mapIndexed { i, s ->
                    s.copy(
                        timestampMs = base + i * BleProtocolParser.SAMPLE_INTERVAL_MS,
                        timingQuality = SampleTimingQuality.EXACT,
                    )
                })
            }

            1 -> {
                flushHeldInterpolated(nextBaseMs = base)
                held = HeldBatch(samples, base)
                scheduleFlush()
            }

            else -> {
                // Unknown/synthetic source: pass through untouched (tests,
                // fake provider) — timing honesty stays UNKNOWN.
                flushHeldEstimated()
                emit(samples)
            }
        }
    }

    /** Flushes any held batch as ESTIMATED (disconnect/reconnect paths). */
    @Synchronized
    fun flushNow() = flushHeldEstimated()

    @Synchronized
    fun reset() {
        flushJob?.cancel()
        flushJob = null
        held = null
        lastRaw32 = null
        epochOffsetMs = 0L
        exactSamples = 0
        interpolatedSamples = 0
        estimatedSamples = 0
    }

    @Synchronized
    fun close() {
        flushJob?.cancel()
        flushJob = null
        held = null
    }

    // --- internals ---------------------------------------------------------

    private fun unwrap(raw32: Long): Long {
        val last = lastRaw32
        lastRaw32 = raw32
        if (last != null) {
            val backwards = last - raw32
            when {
                // Forward wrap across 2^32: continue monotonically.
                backwards > HALF_UINT32 -> epochOffsetMs += UINT32_SPAN_MS
                // Backward jump that is not a wrap: chip rebooted (millis
                // restarted). Resynchronise the epoch instead of letting
                // timestamps run backwards through the pipeline.
                backwards > RESYNC_BACKWARD_MS -> {
                    epochOffsetMs = 0L
                    flushHeldEstimated()
                }
            }
        }
        return raw32 + epochOffsetMs
    }

    private fun scheduleFlush() {
        flushJob?.cancel()
        flushJob =
            scope.launch {
                delay(flushTimeoutMs)
                flushHeldEstimated()
            }
    }

    private fun flushHeldInterpolated(nextBaseMs: Long) {
        val batch = held ?: return
        held = null
        flushJob?.cancel()
        flushJob = null
        val segmentMs = nextBaseMs - batch.baseUnwrappedMs
        if (segmentMs <= 0L) {
            emitEstimated(batch)
            return
        }
        val count = batch.samples.size
        val spacingMs = segmentMs.toDouble() / count
        emit(
            batch.samples.mapIndexed { i, s ->
                val quality =
                    if (i == 0) SampleTimingQuality.EXACT else SampleTimingQuality.INTERPOLATED
                s.copy(
                    timestampMs = batch.baseUnwrappedMs + (i * spacingMs).roundToLong(),
                    timingQuality = quality,
                )
            },
        )
    }

    private fun flushHeldEstimated() {
        val batch = held ?: return
        held = null
        flushJob?.cancel()
        flushJob = null
        emitEstimated(batch)
    }

    private fun emitEstimated(batch: HeldBatch) {
        emit(
            batch.samples.mapIndexed { i, s ->
                s.copy(
                    timestampMs = batch.baseUnwrappedMs + i * BleProtocolParser.SAMPLE_INTERVAL_MS,
                    timingQuality = SampleTimingQuality.ESTIMATED,
                )
            },
        )
    }

    private fun emit(samples: List<SensorSample>) {
        samples.forEach { sample ->
            when (sample.timingQuality) {
                SampleTimingQuality.EXACT -> exactSamples++
                SampleTimingQuality.INTERPOLATED -> interpolatedSamples++
                SampleTimingQuality.ESTIMATED -> estimatedSamples++
                SampleTimingQuality.UNKNOWN -> Unit
            }
        }
        onEmit(samples)
    }

    companion object {
        const val DEFAULT_FLUSH_TIMEOUT_MS = 120L
        private const val UINT32_SPAN_MS = 1L shl 32
        private const val HALF_UINT32 = 1L shl 31
        /** Backward jumps beyond this are treated as a chip reboot (epoch reset). */
        private const val RESYNC_BACKWARD_MS = 5_000L
    }
}
