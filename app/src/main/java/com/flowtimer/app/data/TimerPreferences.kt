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
}
