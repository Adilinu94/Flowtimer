package com.flowtimer.app.restmusic

import kotlinx.coroutines.flow.Flow

/** Testbare Sicht des Orchestrators auf die Einstellungen — kein DataStore. */
interface RestMusicPreferences {
    val mode: Flow<RestMusicMode>
    val trackId: Flow<Long>
    val latencyOffsetMs: Flow<Int>
    val lastTrackId: Flow<Long>

    suspend fun saveLastTrackId(id: Long)
}
