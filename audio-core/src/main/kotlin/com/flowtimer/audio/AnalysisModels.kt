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
    /** Lautheitsnormung auf -14 LUFS, geklemmt 0.5..2.0 (N1). */
    val gain: Double = 1.0,
    val analysisVersion: Int = CURRENT_VERSION,
) {
    /** Der primaere Drop, oder `null`, wenn die Analyse keinen gefunden hat. */
    val primaryDrop: DropCandidate?
        get() = drops.getOrNull(primaryDropIndex)

    companion object {
        /** Steigt, sobald sich der Algorithmus aendert — dann "neu analysieren" (N8). */
        const val CURRENT_VERSION = 2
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
