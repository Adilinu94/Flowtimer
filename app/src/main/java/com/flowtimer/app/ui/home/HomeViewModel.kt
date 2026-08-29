package com.flowtimer.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Read-side view model for the Home (Heute) tab — the GetFitPro-style start
 * screen. Exposes the two reactive sources the screen derives its stats from:
 * completed sessions (week aggregation, streak, stat cards) and the exercise
 * library (muscle-category counts). Writes keep living in the SessionRecorder.
 */
class HomeViewModel(db: FlowtimerDatabase) : ViewModel() {

    /**
     * Finalized sessions only — the same source the Fortschritt tab reads.
     * With observeAll() the currently open session was counted here but not
     * there, so the two tabs disagreed on week count and streak.
     */
    val sessions: StateFlow<List<WorkoutSessionEntity>> =
        db.sessionDao().observeCompleted()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val exercises: StateFlow<List<ExerciseEntity>> =
        db.exerciseDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val setLogs: StateFlow<List<SetLogEntity>> =
        db.setLogDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
