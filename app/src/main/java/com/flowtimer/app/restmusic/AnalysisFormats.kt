package com.flowtimer.app.restmusic

import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Speicherformate der Analyse (Schema v10):
 *
 * - Wellenform als 2 Bytes je Spalte (Short, little endian). Die Spaltenzahl
 *   steht im Code ([com.flowtimer.audio.Waveform.COLUMN_COUNT]), nicht in den
 *   Bytes — sie ist Teil des Analyse-Vertrags, nicht der Zeile.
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

object DropTimes {

    fun toCsv(drops: List<Long>): String = drops.joinToString(",")

    fun parse(csv: String): List<Long> =
        csv.split(',')
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it >= 0 }
}
