package com.flowtimer.app.restmusic

import com.flowtimer.app.entity.RestTrackEntity
import java.io.File
import kotlinx.coroutines.flow.Flow

/** Testbare Sicht des Orchestrators auf die Bibliothek — kein Android, kein Room. */
interface RestMusicLibrary {
    fun observeAll(): Flow<List<RestTrackEntity>>

    suspend fun markPlayed(id: Long, atMs: Long)

    fun fileFor(track: RestTrackEntity): File

    /** False when the row survived but the audio file is gone. */
    fun exists(track: RestTrackEntity): Boolean
}
