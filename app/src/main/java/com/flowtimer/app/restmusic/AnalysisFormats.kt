package com.flowtimer.app.restmusic

import com.flowtimer.audio.BandEnvelope
import com.flowtimer.audio.FrameEnergy
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Speicherformate der Analyse (Schema v10):
 *
 * - Wellenform als 2 Bytes je Spalte (Short, little endian). Die Spaltenzahl
 *   steht im Code ([com.flowtimer.audio.Waveform.COLUMN_COUNT]), nicht in den
 *   Bytes — sie ist Teil des Analyse-Vertrags, nicht der Zeile.
 * - Band-Huellkurve (Schema v11) als Bytepaare je 20-ms-Frame: Gesamtpegel,
 *   dann Bass, je 0..255. Die Frame-Laenge steht wie die Spaltenzahl im Code.
 * - Drops als komma-getrennte Millisekunden in Zeitreihenfolge; leer heisst
 *   "keine Drops".
 */
object WaveformCodec {

    fun encode(peaks: List<Short>): ByteArray {
        val bytes = ByteArray(peaks.size * 2)
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (peak in peaks) buffer.putShort(peak)
        return bytes
    }

    fun decode(bytes: ByteArray): List<Short> {
        if (bytes.size < 2) return emptyList()
        val buffer = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        return List(bytes.size / 2) { buffer.short }
    }
}

object EnvelopeCodec {

    fun encode(envelope: BandEnvelope): ByteArray {
        val bytes = ByteArray(envelope.frameCount * 2)
        for (frame in 0 until envelope.frameCount) {
            bytes[frame * 2] = envelope.total[frame]
            bytes[frame * 2 + 1] = envelope.bass[frame]
        }
        return bytes
    }

    /** Leer bei Zeilen vor Schema v11 oder vor der ersten Analyse. */
    fun decode(bytes: ByteArray): BandEnvelope {
        val frames = bytes.size / 2
        if (frames == 0) return BandEnvelope.EMPTY
        return BandEnvelope(
            frameMs = FrameEnergy.FRAME_MS,
            total = ByteArray(frames) { bytes[it * 2] },
            bass = ByteArray(frames) { bytes[it * 2 + 1] },
        )
    }
}

object DropTimes {

    fun toCsv(drops: List<Long>): String = drops.joinToString(",")

    fun parse(csv: String): List<Long> =
        csv.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it >= 0 }
}
