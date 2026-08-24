package com.flowtimer.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.domain.Best
import com.flowtimer.app.domain.LoggedSet
import com.flowtimer.app.domain.bestFor
import com.flowtimer.app.entity.TargetEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A personal best joined with its exercise (PR-Liste, Phase 14). */
data class PrEntry(
    val exerciseId: String,
    val name: String,
    val muscle: String,
    val best: Best,
)

/** A weight target joined with its exercise and the current best (Phase 14). */
data class TargetEntry(
    val target: TargetEntity,
    val name: String,
    val currentKg: Double,
)

/**
 * Read-side view model for the Verlauf tab (07, extended in Phase 14): the
 * session list, the weekly goal, plus the derived PR list and target progress.
 * Session writes stay in the SessionRecorder; history deletion is a user
 * action on finalized rows only; PR/target lists are reactive over the DAO
 * flows so they reflect new logs and deleted targets immediately.
 */
class HistoryViewModel(
    private val preferences: TimerPreferences,
    db: FlowtimerDatabase,
) : ViewModel() {

    private val sessionDao = db.sessionDao()
    private val exerciseDao = db.exerciseDao()
    private val setLogDao = db.setLogDao()
    private val targetDao = db.targetDao()

    val weeklyGoal: StateFlow<Int> = preferences.weeklyGoal
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 3)

    private val _sessions = MutableStateFlow<List<SessionWithSets>>(emptyList())
    val sessions: StateFlow<List<SessionWithSets>> = _sessions.asStateFlow()

    /** Personal bests, one per exercise, sorted by estimated 1RM (desc). */
    val prs: StateFlow<List<PrEntry>> = combine(
        exerciseDao.observeAll(),
        setLogDao.observeAll(),
    ) { exercises, logs ->
        val byId = exercises.associateBy { it.id }
        logs.groupBy { it.exerciseId }
            .mapNotNull { (id, sets) ->
                val exercise = byId[id] ?: return@mapNotNull null
                val best = bestFor(sets.map { LoggedSet(it.exerciseId, it.weightKg, it.reps, it.dateMs) })
                best?.let { PrEntry(id, exercise.name, exercise.muscle, it) }
            }
            .sortedByDescending { it.best.e1rm }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Weight targets with the current best weight for progress. */
    val targets: StateFlow<List<TargetEntry>> = combine(
        targetDao.observeAll(),
        exerciseDao.observeAll(),
        setLogDao.observeAll(),
    ) { targets, exercises, logs ->
        val byId = exercises.associateBy { it.id }
        val bestByExercise = logs.groupBy { it.exerciseId }.mapValues { (_, sets) ->
            bestFor(sets.map { LoggedSet(it.exerciseId, it.weightKg, it.reps, it.dateMs) })?.weightKg ?: 0.0
        }
        targets.mapNotNull { target ->
            val exercise = byId[target.exerciseId] ?: return@mapNotNull null
            TargetEntry(target, exercise.name, bestByExercise[target.exerciseId] ?: 0.0)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _sessions.value = try {
                sessionDao.sessionsWithSets()
            } catch (t: Throwable) {
                emptyList()
            }
        }
    }

    /** HIST-03: remove a finalized session (sets cascade via FK). */
    fun deleteSession(id: String) {
        viewModelScope.launch {
            try {
                sessionDao.deleteSession(id)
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

    /** Phase 14: remove a target. */
    fun deleteTarget(id: String) {
        viewModelScope.launch {
            try {
                targetDao.delete(id)
            } catch (_: Throwable) {
                // best effort — the reactive list reflects reality
            }
        }
    }
}
