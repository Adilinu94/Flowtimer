package com.flowtimer.app.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * Ein Song der Rest-Musik-Bibliothek (Bauplan §6, Schema v10, [envelope] seit v11).
 *
 * [analysisVersion] ist die ehrliche Auskunft darueber, ob eine Analyse
 * existiert: 0 = importiert, aber noch nicht analysiert, [ANALYSIS_FAILED] = der
 * letzte Lauf wurde abgelehnt oder ist gescheitert (sichtbar und wiederholbar),
 * 3 = aktuell (Band-Huellkurve fuer den Editor, Haupt-Drop nach Score);
 * 1 und 2 sind aeltere Staende und werden beim App-Start neu analysiert. Ein Wert unter [ANALYSIS_CURRENT] zeigt
 * die Bibliothek mit Hinweis an und macht den Song fuer die Pause unnutzbar (E7) —
 * deshalb braucht es kein Nullable und keinen magischen Drop-Wert.
 */
@Entity(
    tableName = "rest_tracks",
    indices = [Index("lastPlayedAt")],
)
data class RestTrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Dateiname relativ zu `filesDir/resttracks/`, nie ein absoluter Pfad. */
    val fileName: String,
    val durationMs: Long,
    /** 1600 x int16 little endian; leer, solange nicht analysiert. */
    val waveform: ByteArray,
    /** Komma-getrennte Drop-Zeitpunkte in ms; leer, solange nicht analysiert. */
    val dropsMsCsv: String,
    val primaryDropMs: Long,
    /** Lautheitsnormung auf -14 LUFS, geklemmt 0.5..2.0 (N1). */
    val gain: Double = 1.0,
    val analysisVersion: Int = ANALYSIS_UNANALYSED,
    val createdAt: Long,
    val lastPlayedAt: Long = 0,
    /** Gesamt- und Basspegel je 20-ms-Frame (siehe EnvelopeCodec); leer vor v11 oder vor der Analyse. */
    @ColumnInfo(defaultValue = "x''")
    val envelope: ByteArray = ByteArray(0),
) {
    companion object {
        /** Importiert, aber noch nicht analysiert. */
        const val ANALYSIS_UNANALYSED = 0

        /** Der letzte Lauf wurde abgelehnt oder ist gescheitert. */
        const val ANALYSIS_FAILED = -1

        /** Aktueller Analyse-Stand, gleich [com.flowtimer.audio.TrackAnalysis.CURRENT_VERSION]. */
        const val ANALYSIS_CURRENT = 3
    }
}
