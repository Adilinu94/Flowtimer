package com.flowtimer.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "timer_prefs")

class TimerPreferences(private val context: Context) {

    companion object {
        val SELECTED_PRESET_KEY = intPreferencesKey("selected_preset")
    }

    val selectedPreset: Flow<Int> = context.dataStore.data.map { preferences ->
        preferences[SELECTED_PRESET_KEY] ?: 90
    }

    suspend fun saveSelectedPreset(seconds: Int) {
        context.dataStore.edit { preferences ->
            preferences[SELECTED_PRESET_KEY] = seconds
        }
    }
}
