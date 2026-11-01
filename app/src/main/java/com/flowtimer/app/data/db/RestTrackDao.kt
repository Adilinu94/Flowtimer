package com.flowtimer.app.data.db

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import com.flowtimer.app.entity.RestTrackEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RestTrackDao {
    /** Bibliotheksreihenfolge: Import-Reihenfolge, nicht zuletzt gespielt. */
    @Query("SELECT * FROM rest_tracks ORDER BY createdAt ASC")
    fun observeAll(): Flow<List<RestTrackEntity>>

    @Query("SELECT * FROM rest_tracks WHERE id = :id")
    suspend fun byId(id: Long): RestTrackEntity?

    @Query("SELECT * FROM rest_tracks ORDER BY createdAt ASC")
    suspend fun all(): List<RestTrackEntity>

    /** Gibt die vergebene id zurueck — der Importer braucht sie fuer den Dateinamen nicht, aber fuer die Anzeige. */
    @Insert
    suspend fun insert(track: RestTrackEntity): Long

    /**
     * Schreibt ein vollstaendiges Analyse-Ergebnis. Bewusst ein UPDATE und kein
     * Read-Modify-Write: die Analyse laeuft im Hintergrund, waehrend die Zeile
     * schon sichtbar ist.
     */
    @Query(
        "UPDATE rest_tracks SET waveform = :waveform, dropsMsCsv = :dropsMsCsv, " +
            "primaryDropMs = :primaryDropMs, gain = :gain, analysisVersion = :analysisVersion, " +
            "envelope = :envelope " +
            "WHERE id = :id",
    )
    suspend fun updateAnalysis(
        id: Long,
        waveform: ByteArray,
        dropsMsCsv: String,
        primaryDropMs: Long,
        gain: Double,
        analysisVersion: Int,
        envelope: ByteArray,
    )

    /** Editor-Speichern: nur die Marker, der Rest der Analyse bleibt unangetastet. */
    @Query("UPDATE rest_tracks SET dropsMsCsv = :dropsMsCsv, primaryDropMs = :primaryDropMs WHERE id = :id")
    suspend fun updateDrops(id: Long, dropsMsCsv: String, primaryDropMs: Long)

    @Query("DELETE FROM rest_tracks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE rest_tracks SET lastPlayedAt = :atMs WHERE id = :id")
    suspend fun markPlayed(id: Long, atMs: Long)
}
