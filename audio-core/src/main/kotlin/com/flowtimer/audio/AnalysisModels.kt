package com.flowtimer.audio

/**
 * Ergebnis einer Song-Analyse (Bauplan §7). Welle 1 legt nur die Form fest —
 * erzeugt wird sie erst in Phase 23 (`TrackAnalyzer` + `DropDetector`).
 */
data class TrackAnalysis(
    val durationMs: Long,
    val waveform: Waveform,
    val drops: List<DropCandidate>,
    /** Index in [drops] des Drops, der standardmaessig ausgerichtet wird (E6). */
    val primaryDropIndex: Int = 0,
    /** Feine Huellkurve fuer die Zoom-Ansicht des Editors; leer bei Alt-Analysen. */
    val envelope: BandEnvelope = BandEnvelope.EMPTY,
    /** Lautheitsnormung auf -14 LUFS, geklemmt 0.5..2.0 (N1). */
    val gain: Double = 1.0,
    val analysisVersion: Int = CURRENT_VERSION,
) {
    /** Der primaere Drop, oder `null`, wenn die Analyse keinen gefunden hat. */
    val primaryDrop: DropCandidate?
        get() = drops.getOrNull(primaryDropIndex)

    companion object {
        /**
         * Steigt, sobald sich der Algorithmus aendert — dann "neu analysieren" (N8).
         * 3: Band-Huellkurve fuer den Editor, Haupt-Drop nach Score statt Zeit.
         */
        const val CURRENT_VERSION = 3
    }
}

/**
 * Wellenform als reine Huellkurve (Bauplan §7.2): [columnCount] Spalten ueber
 * die Gesamtdauer, je Spalte das Maximum zweier kurzer Probe-Fenster, auf
 * 0..[PEAK_MAX] normiert.
 */
data class Waveform(
    val peaks: List<Short>,
    val columnCount: Int = COLUMN_COUNT,
) {
    init {
        require(columnCount > 0) { "columnCount must be > 0, got $columnCount" }
        require(peaks.size == columnCount) {
            "waveform needs $columnCount columns, got ${peaks.size}"
        }
    }

    companion object {
        const val COLUMN_COUNT = 1600

        /** 0..1 linear auf Short abgebildet. */
        const val PEAK_MAX = Short.MAX_VALUE
    }
}

/**
 * RMS-Huellkurve je [frameMs]-Frame fuer die Zoom-Ansicht des Editors: [total]
 * ist das ganze Signal, [bass] der Anteil unter 150 Hz. Beide sind mit
 * derselben Skala auf 0..255 normiert, damit der Bass als Teil des Gesamtpegels
 * gezeichnet werden kann. Die Uebersichts-[Waveform] hat 130 ms pro Spalte und
 * ist fuer ein Acht-Sekunden-Fenster zu grob; hier ist ein Kick ein eigener Ausschlag.
 */
class BandEnvelope(
    val frameMs: Int,
    val total: ByteArray,
    val bass: ByteArray,
) {
    init {
        require(frameMs > 0) { "frameMs must be > 0, got $frameMs" }
        require(total.size == bass.size) {
            "bands must share a frame count, got ${total.size}/${bass.size}"
        }
    }

    val frameCount: Int get() = total.size

    fun isEmpty(): Boolean = total.isEmpty()

    /** 0..[LEVEL_MAX] */
    fun totalAt(frame: Int): Int = total[frame].toInt() and 0xFF

    /** 0..[LEVEL_MAX] */
    fun bassAt(frame: Int): Int = bass[frame].toInt() and 0xFF

    companion object {
        const val LEVEL_MAX = 255

        val EMPTY = BandEnvelope(FrameEnergy.FRAME_MS, ByteArray(0), ByteArray(0))
    }
}

/**
 * Ein erkannter Drop als Zeitpunkt in Millisekunden. [score] ist die relative
 * Sprunghoehe gegenueber der Umgebung — nur fuer die Auswahl des primaeren
 * Drops, nicht fuer die Ausrichtung relevant.
 */
data class DropCandidate(
    val timeMs: Long,
    val score: Double = 0.0,
) {
    init {
        require(timeMs >= 0) { "drop time must be >= 0, got $timeMs" }
        require(score.isFinite()) { "drop score must be finite, got $score" }
    }
}
