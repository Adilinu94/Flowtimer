package com.flowtimer.app.restmusic

import android.content.Context
import android.media.AudioManager
import androidx.datastore.preferences.core.edit
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Rest-Musik settings, kept in the shared `timer_prefs` store next to the
 * timer settings so all of them are backed up and reset together.
 *
 * The latency offset is clamped on read *and* on write: it shifts the computed
 * start time of the song, and a stale value outside ±200 ms would either cut
 * the drop off or start the track noticeably too early.
 */
class RestMusicSettings(
    private val context: Context,
    private val outputLatencyMs: () -> Int = { deviceOutputLatencyMs(context) },
) : RestMusicPreferences {

    companion object {
        const val NO_TRACK = -1L
        const val MIN_OFFSET_MS = -200
        const val MAX_OFFSET_MS = 200

        /**
         * Low-latency output latency in ms, derived from the public
         * `PROPERTY_OUTPUT_FRAMES_PER_BUFFER` and `PROPERTY_OUTPUT_SAMPLE_RATE`:
         * the platform's own `PROPERTY_OUTPUT_LATENCY` is `@hide` and cannot be
         * referenced from app code. One buffer is the floor; negative or
         * larger than the allowed offset is not a latency we can use — then 0
         * keeps the timing honest instead of guessing.
         */
        fun deviceOutputLatencyMs(context: Context): Int {
            val manager = context.getSystemService(AudioManager::class.java) ?: return 0
            val frames = manager.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER)
                ?.trim()
                ?.toIntOrNull()
                ?: return 0
            val sampleRate = manager.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)
                ?.trim()
                ?.toIntOrNull()
                ?: return 0
            if (frames <= 0 || sampleRate <= 0) return 0
            val latencyMs = frames.toLong() * 1000 / sampleRate
            return latencyMs.takeIf { it in 0..MAX_OFFSET_MS }?.toInt() ?: 0
        }
    }

    private val defaultOffsetMs: Int =
        runCatching(outputLatencyMs).getOrDefault(0).takeIf { it in 0..MAX_OFFSET_MS } ?: 0

    override val mode: Flow<RestMusicMode> = context.dataStore.data.map { preferences ->
        val stored = preferences[TimerPreferences.REST_MUSIC_MODE_KEY]
        RestMusicMode.entries.firstOrNull { it.name == stored } ?: RestMusicMode.OFF
    }

    override val trackId: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[TimerPreferences.REST_MUSIC_TRACK_ID_KEY] ?: NO_TRACK
    }

    override val latencyOffsetMs: Flow<Int> = context.dataStore.data.map { preferences ->
        (preferences[TimerPreferences.REST_MUSIC_LATENCY_MS_KEY] ?: defaultOffsetMs)
            .coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
    }

    override val lastTrackId: Flow<Long> = context.dataStore.data.map { preferences ->
        preferences[TimerPreferences.REST_MUSIC_LAST_TRACK_ID_KEY] ?: NO_TRACK
    }

    suspend fun saveMode(value: RestMusicMode) {
        context.dataStore.edit { preferences ->
            preferences[TimerPreferences.REST_MUSIC_MODE_KEY] = value.name
        }
    }

    suspend fun saveTrackId(id: Long) {
        context.dataStore.edit { preferences ->
            preferences[TimerPreferences.REST_MUSIC_TRACK_ID_KEY] = id
        }
    }

    suspend fun saveLatencyOffsetMs(ms: Int) {
        context.dataStore.edit { preferences ->
            preferences[TimerPreferences.REST_MUSIC_LATENCY_MS_KEY] = ms.coerceIn(MIN_OFFSET_MS, MAX_OFFSET_MS)
        }
    }

    override suspend fun saveLastTrackId(id: Long) {
        context.dataStore.edit { preferences ->
            preferences[TimerPreferences.REST_MUSIC_LAST_TRACK_ID_KEY] = id
        }
    }
}
