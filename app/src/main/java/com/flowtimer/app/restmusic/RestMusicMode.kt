package com.flowtimer.app.restmusic

/**
 * How the rest pause picks a song.
 *
 * OFF: no music (the pre-v4.0 behaviour). FIXED: always the track chosen in
 * the library. RANDOM: any track with a marked drop, never the one that
 * played last.
 *
 * Persisted by name in DataStore (never by ordinal — reordering the entries
 * must not silently remap a user's choice).
 */
enum class RestMusicMode {
    OFF,
    FIXED,
    RANDOM,
}
