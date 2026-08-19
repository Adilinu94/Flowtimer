package com.flowtimer.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "timer_prefs")

class TimerPreferences(private val context: Context) {

    companion object {
        val SELECTED_PRESET_KEY = intPreferencesKey("selected_preset")
        val SOUND_URI_KEY = stringPreferencesKey("sound_uri")

        /**
         * Motion detection sensitivity level.
         * Value range: 0 = low (conservative, default), 1 = medium, 2 = high (aggressive).
         */
        val SENSITIVITY_KEY = intPreferencesKey("sensitivity")

        /**
         * Minimum set duration in seconds before a pick-up counts as a completed set.
         * Value range: 0..600, where 0 = no minimum duration (default).
         */
        val MIN_SET_DURATION_KEY = intPreferencesKey("min_set_duration_sec")

        /**
         * Weekly session goal for the dashboard ring (DASH-02).
         * Value range: 1..7, default 3.
         */
        val WEEKLY_GOAL_KEY = intPreferencesKey("weekly_goal")

        /**
         * Whether the user finished or skipped the first-run onboarding (Phase 8).
         * False until the user completes the intro once; never reset afterwards.
         */
        val ONBOARDING_DONE_KEY = booleanPreferencesKey("onboarding_done")

        /**
         * Whether the rest countdown starts when the phone is PUT DOWN
         * (true) instead of picked up (false, the zero-tap default). UAT.
         */
        val REST_STARTS_ON_PUT_DOWN_KEY = booleanPreferencesKey("rest_starts_on_put_down")

        /**
         * Chime volume, 0..1 (1 = full). Applied to MediaPlayer playback
         * and the fallback tone. UAT.
         */
        val SOUND_VOLUME_KEY = floatPreferencesKey("sound_volume")

        /**
         * Vibration duration in ms at the end of the rest countdown.
         * Value range: 100..2000, default 1000. UAT.
         */
        val VIBRATION_DURATION_KEY = intPreferencesKey("vibration_duration")

        /** Whether the rest chime plays at all (false = vibration only). UAT. */
        val SOUND_ENABLED_KEY = booleanPreferencesKey("sound_enabled")

        /** Whether other audio is briefly ducked while the chime plays. UAT. */
        val DUCK_AUDIO_KEY = booleanPreferencesKey("duck_audio")

        /**
         * v2 (Phase 11): library seeded at least once. Survives "Alle Daten
         * löschen" — the flag only guards the one-time asset import.
         */
        val SEEDED_KEY = booleanPreferencesKey("seeded")

        /**
         * v2 Auto-Modus (Phase 13/15): pick-up = log set + start rest,
         * put-down = "Set läuft". Off = manual buttons only.
         */
        val AUTO_MODE_KEY = booleanPreferencesKey("auto_mode")

        /** v2 (UX-Prinzip 7): show the smart weight suggestion in sessions. */
        val SMART_SUGGESTION_KEY = booleanPreferencesKey("smart_suggestion")
    }

    val selectedPreset: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[SELECTED_PRESET_KEY] ?: 90
    }

    val soundUri: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[SOUND_URI_KEY] ?: ""
    }

    val sensitivity: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[SENSITIVITY_KEY] ?: 0
    }

    val minSetDurationSec: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[MIN_SET_DURATION_KEY] ?: 0
    }

    val weeklyGoal: Flow<Int> = context.dataStore.data.map { preferences ->
        (preferences[WEEKLY_GOAL_KEY] ?: 3).coerceIn(1, 7)
    }

    val onboardingDone: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[ONBOARDING_DONE_KEY] ?: false
    }

    val restStartsOnPutDown: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[REST_STARTS_ON_PUT_DOWN_KEY] ?: false
    }

    val soundVolume: Flow<Float> = context.dataStore.data.map { preferences ->
        (preferences[SOUND_VOLUME_KEY] ?: 1f).coerceIn(0f, 1f)
    }

    val vibrationDurationMs: Flow<Int> = context.dataStore.data.map { preferences ->
        (preferences[VIBRATION_DURATION_KEY] ?: 1000).coerceIn(100, 2000)
    }

    val soundEnabled: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[SOUND_ENABLED_KEY] ?: true
    }

    val duckAudio: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[DUCK_AUDIO_KEY] ?: true
    }

    val seeded: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[SEEDED_KEY] ?: false
    }

    val autoMode: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[AUTO_MODE_KEY] ?: true
    }

    val smartSuggestion: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[SMART_SUGGESTION_KEY] ?: true
    }

    suspend fun saveSelectedPreset(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[SELECTED_PRESET_KEY] = seconds
        }
    }

    suspend fun saveSoundUri(uri: String) {
        context.dataStore.edit { preferences ->
            preferences[SOUND_URI_KEY] = uri
        }
    }

    /** Saves the motion sensitivity level (0 = low, 1 = medium, 2 = high). */
    suspend fun saveSensitivity(level: Int) {
        context.dataStore.edit { preferences ->
            preferences[SENSITIVITY_KEY] = level.coerceIn(0, 2)
        }
    }

    /** Saves the minimum set duration in seconds (0..600, 0 = no minimum). */
    suspend fun saveMinSetDurationSec(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[MIN_SET_DURATION_KEY] = seconds.coerceIn(0, 600)
        }
    }

    /** Saves the weekly session goal (1..7, DASH-02). */
    suspend fun saveWeeklyGoal(goal: Int) {
        context.dataStore.edit { preferences ->
            preferences[WEEKLY_GOAL_KEY] = goal.coerceIn(1, 7)
        }
    }

    /** Persists that onboarding is done — the intro never shows again. */
    suspend fun saveOnboardingDone() {
        context.dataStore.edit { preferences ->
            preferences[ONBOARDING_DONE_KEY] = true
        }
    }

    /** Saves which motion event starts the rest countdown (UAT). */
    suspend fun saveRestStartsOnPutDown(value: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[REST_STARTS_ON_PUT_DOWN_KEY] = value
        }
    }

    /** Saves the chime volume 0..1 (UAT). */
    suspend fun saveSoundVolume(volume: Float) {
        context.dataStore.edit { preferences ->
            preferences[SOUND_VOLUME_KEY] = volume.coerceIn(0f, 1f)
        }
    }

    /** Saves the vibration duration 100..2000 ms (UAT). */
    suspend fun saveVibrationDuration(durationMs: Int) {
        context.dataStore.edit { preferences ->
            preferences[VIBRATION_DURATION_KEY] = durationMs.coerceIn(100, 2000)
        }
    }

    /** Saves whether the chime plays at all (false = vibration only). UAT. */
    suspend fun saveSoundEnabled(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SOUND_ENABLED_KEY] = enabled
        }
    }

    /** Saves whether other audio is ducked during the chime. UAT. */
    suspend fun saveDuckAudio(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[DUCK_AUDIO_KEY] = enabled
        }
    }

    /** v2: marks the one-time library seed as done. */
    suspend fun saveSeeded() {
        context.dataStore.edit { preferences ->
            preferences[SEEDED_KEY] = true
        }
    }

    /** v2 Auto-Modus toggle (pick-up logs + rests, put-down marks the set). */
    suspend fun saveAutoMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[AUTO_MODE_KEY] = enabled
        }
    }

    /** v2: smart weight suggestion on/off. */
    suspend fun saveSmartSuggestion(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[SMART_SUGGESTION_KEY] = enabled
        }
    }
}
