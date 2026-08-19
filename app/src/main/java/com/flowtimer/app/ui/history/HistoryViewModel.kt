package com.flowtimer.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.data.db.WorkoutSessionDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Read-side view model for the Verlauf tab (07): the session list, the
 * weekly goal and delete. All writes go through the DAO directly — the
 * SessionRecorder stays the single writer for session *events*; history
 * deletion is a user action on finalized rows only.
 */
class HistoryViewModel(
    private val preferences: TimerPreferences,
    private val dao: WorkoutSessionDao,
) : ViewModel() {

    val weeklyGoal: StateFlow<Int> = preferences.weeklyGoal
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 3)

    private val _sessions = MutableStateFlow<List<SessionWithSets>>(emptyList())
    val sessions: StateFlow<List<SessionWithSets>> = _sessions.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _sessions.value = try {
                dao.sessionsWithSets()
            } catch (t: Throwable) {
                emptyList()
            }
        }
    }

    /** HIST-03: remove a finalized session (sets cascade via FK). */
    fun deleteSession(id: String) {
        viewModelScope.launch {
            try {
                dao.deleteSession(id)
            } catch (_: Throwable) {
                // best effort — list refresh below reflects reality
            }
            refresh()
        }
    }

    /** DASH-02: adjust the weekly goal (1..7). */
    fun setWeeklyGoal(goal: Int) {
        viewModelScope.launch { preferences.saveWeeklyGoal(goal) }
    }
}
