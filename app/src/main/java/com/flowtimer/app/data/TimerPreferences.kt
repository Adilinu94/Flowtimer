package com.flowtimer.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import java.util.WeakHashMap
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * One store per application context, not one per process.
 *
 * `preferencesDataStore` keeps its instance in a property delegate for the
 * whole process. Under Robolectric that pinned the first test's temporary
 * filesDir: later test classes read and wrote a directory that had already
 * been deleted or that still held another test's values. The result was an
 * order-dependent gate (IOException on rename, or defaults that were not
 * defaults).
 *
 * Production still has exactly one application context, so this is the same
 * single store and the same file as before
 * (`filesDir/datastore/timer_prefs.preferences_pb`). Tests get a fresh store
 * per Robolectric application instead of sharing the first one.
 *
 * Internal (not private) so the DataStore migration test can seed the legacy
 * keys directly — production code always goes through the typed API below.
 */
private val dataStoreLock = Any()
private val dataStores = WeakHashMap<Context, DataStore<Preferences>>()

internal val Context.dataStore: DataStore<Preferences>
    get() = synchronized(dataStoreLock) {
        val appContext = applicationContext
        dataStores.getOrPut(appContext) {
            PreferenceDataStoreFactory.create(
                produceFile = { appContext.preferencesDataStoreFile("timer_prefs") },
            )
        }
    }

class TimerPreferences(private val context: Context) : SessionPreferences {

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
         * Legacy (pre-Manuel-Modus): whether the rest countdown started on
         * PUT DOWN (true) or pick-up (false). Kept for the one-way migration
         * into [REST_TRIGGER_KEY]; never written anymore.
         */
        val REST_STARTS_ON_PUT_DOWN_KEY = booleanPreferencesKey("rest_starts_on_put_down")

        /**
         * The rest-start trigger, persisted by [RestTrigger] name (never by
         * ordinal — reordering the enum must not remap a user's choice).
         */
        val REST_TRIGGER_KEY = stringPreferencesKey("rest_trigger")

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

        /**
         * Where the rest signal comes from: the picked system sound or the
         * spoken time announcement. Stored by name (see [SoundMode]).
         */
        val SOUND_MODE_KEY = stringPreferencesKey("sound_mode")

        /** Whether other audio is briefly ducked while the chime plays. UAT. */
        val DUCK_AUDIO_KEY = booleanPreferencesKey("duck_audio")

        /**
         * v2 Auto-Modus (Phase 13/15): pick-up = log set + start rest,
         * put-down = "Set läuft". Off = manual buttons only.
         */
        val AUTO_MODE_KEY = booleanPreferencesKey("auto_mode")

        /**
         * v2 (Phase 13): per-exercise rest duration ("Restdauer pro Übung
         * merken"). Stored as a single string of `id=seconds;id=seconds` —
         * exercise ids are UUIDs (no ';' or '='), so the encoding is
         * collision-free without a serialization dependency.
         */
        val REST_PER_EXERCISE_KEY = stringPreferencesKey("rest_per_exercise")

        /** v2 (Settings): dark surface toggle. Off = the Kit-Light default. */
        val DARK_MODE_KEY = booleanPreferencesKey("dark_mode")

        /**
         * v2 (Phase 15): persisted workout draft — `id:sets;id:sets` pairs in
         * builder order plus the workout name. Exercise ids are UUIDs (no
         * ';' ':' '='), so a simple encoding stays collision-free.
         */
        val PLAN_DRAFT_KEY = stringPreferencesKey("plan_draft")
        val PLAN_NAME_KEY = stringPreferencesKey("plan_name")

        /**
         * v4.0 (Phase 22): how the rest pause picks a song, stored by
         * [com.flowtimer.app.restmusic.RestMusicMode] name. Unknown values read
         * as OFF — a stale or foreign value must not put the app into a mode
         * whose behaviour it does not know.
         */
        val REST_MUSIC_MODE_KEY = stringPreferencesKey("rest_music_mode")

        /** v4.0: the fixed track id, -1 = none chosen yet. */
        val REST_MUSIC_TRACK_ID_KEY = longPreferencesKey("rest_music_track_id")

        /**
         * v4.0: manual compensation for output latency in ms, clamped
         * -200..+200. The unset default comes from the device (see
         * [com.flowtimer.app.restmusic.RestMusicSettings]).
         */
        val REST_MUSIC_LATENCY_MS_KEY = intPreferencesKey("rest_music_latency_ms")

        /** v4.0: last track played, so RANDOM can avoid an immediate repeat. */
        val REST_MUSIC_LAST_TRACK_ID_KEY = longPreferencesKey("rest_music_last_track_id")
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

    val restTrigger: Flow<RestTrigger> = context.dataStore.data.map { preferences ->
        val stored = preferences[REST_TRIGGER_KEY]
        when {
            stored != null ->
                RestTrigger.entries.firstOrNull { it.name == stored } ?: RestTrigger.PICK_UP
            // One-way migration from the legacy boolean: true meant put-down,
            // false (or absent) meant the pick-up default.
            preferences[REST_STARTS_ON_PUT_DOWN_KEY] == true -> RestTrigger.PUT_DOWN
            else -> RestTrigger.PICK_UP
        }
    }

    val soundVolume: Flow<Float> = context.dataStore.data.map { preferences ->
        (preferences[SOUND_VOLUME_KEY] ?: 1f).coerceIn(0f, 1f)
    }

    /** Where the rest signal comes from. Unknown values fall back to the chime. */
    val soundMode: Flow<SoundMode> = context.dataStore.data.map { preferences ->
        val stored = preferences[SOUND_MODE_KEY]
        SoundMode.entries.firstOrNull { it.name == stored } ?: SoundMode.SYSTEM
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

    override val autoMode: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[AUTO_MODE_KEY] ?: true
    }

    /** Per-exercise rest duration memory (exerciseId -> last rest seconds). */
    override val restPerExercise: Flow<Map<String, Int>> = context.dataStore.data.map { preferences ->
        decodeRestMap(preferences[REST_PER_EXERCISE_KEY])
    }

    /** Dark mode toggle (Settings). v3 is Dark-First: default true = dark. */
    val darkMode: Flow<Boolean> = context.dataStore.data.map { preferences ->
        preferences[DARK_MODE_KEY] ?: true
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

    /** Saves which event starts the rest countdown (or MANUAL for buttons only). */
    suspend fun saveRestTrigger(value: RestTrigger) {
        context.dataStore.edit { preferences ->
            preferences[REST_TRIGGER_KEY] = value.name
            // The legacy boolean is dead weight once the enum exists — remove
            // it so the two keys can never disagree again.
            preferences.remove(REST_STARTS_ON_PUT_DOWN_KEY)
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

    /** Saves where the rest signal comes from (chime or time announcement). */
    suspend fun saveSoundMode(mode: SoundMode) {
        context.dataStore.edit { preferences ->
            preferences[SOUND_MODE_KEY] = mode.name
        }
    }

    /** Saves whether other audio is ducked during the chime. UAT. */
    suspend fun saveDuckAudio(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[DUCK_AUDIO_KEY] = enabled
        }
    }

    /** v2 Auto-Modus toggle (pick-up logs + rests, put-down marks the set). */
    suspend fun saveAutoMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[AUTO_MODE_KEY] = enabled
        }
    }

    /** Dark mode on/off. */
    suspend fun saveDarkMode(enabled: Boolean) {
        context.dataStore.edit { preferences ->
            preferences[DARK_MODE_KEY] = enabled
        }
    }

    /** v2: remember the last rest duration chosen for an exercise. */
    override suspend fun saveRestForExercise(exerciseId: String, seconds: Int) {
        context.dataStore.edit { preferences ->
            val current = decodeRestMap(preferences[REST_PER_EXERCISE_KEY])
            preferences[REST_PER_EXERCISE_KEY] = encodeRestMap(current + (exerciseId to seconds.coerceAtLeast(5)))
        }
    }

    /** Phase 15 draft: `id:sets;id:sets` in builder order (empty string = empty). */
    val planDraft: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[PLAN_DRAFT_KEY] ?: ""
    }

    /** Phase 15 draft workout name. */
    val planName: Flow<String> = context.dataStore.data.map { preferences ->
        preferences[PLAN_NAME_KEY] ?: ""
    }

    suspend fun savePlanDraft(draft: String, name: String) {
        context.dataStore.edit { preferences ->
            preferences[PLAN_DRAFT_KEY] = draft
            preferences[PLAN_NAME_KEY] = name
        }
    }
}

/** Decode the `id=seconds;id=seconds` rest map (see REST_PER_EXERCISE_KEY). */
fun decodeRestMap(raw: String?): Map<String, Int> {
    if (raw.isNullOrBlank()) return emptyMap()
    return raw.split(";").mapNotNull { entry ->
        val eq = entry.indexOf('=')
        if (eq <= 0) return@mapNotNull null
        val id = entry.substring(0, eq)
        val seconds = entry.substring(eq + 1).toIntOrNull()
        if (id.isNotBlank() && seconds != null) id to seconds else null
    }.toMap()
}

/** Encode the rest map to the `id=seconds;id=seconds` string. */
fun encodeRestMap(map: Map<String, Int>): String =
    map.entries.joinToString(";") { "${it.key}=${it.value}" }
