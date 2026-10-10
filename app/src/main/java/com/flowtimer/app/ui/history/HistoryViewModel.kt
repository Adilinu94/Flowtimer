package com.flowtimer.app.ui.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.db.SessionWithSets
import com.flowtimer.app.domain.AppDateFormats
import com.flowtimer.app.domain.Best
import com.flowtimer.app.domain.bestForLogs
import com.flowtimer.app.entity.TargetEntity
import com.flowtimer.app.ui.components.WeekBars
import com.flowtimer.app.ui.dashboard.DashboardData
import com.flowtimer.app.ui.dashboard.Stats
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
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
 * Time window of the history list (V4 §3.3). The list used to be one
 * ungrouped, unfiltered run over everything; past a few dozen sessions
 * "which session was that?" became a scrolling exercise.
 */
enum class HistoryPeriod(val days: Int?) {
    ThirtyDays(30),
    ThreeMonths(90),
    OneYear(365),
    All(null),
}

/** One calendar month of sessions, newest month first (V4 §3.3). */
data class HistoryGroup(
    val label: String,
    val sessions: List<SessionWithSets>,
)

/**
 * The filtered, month-grouped session list plus the two counts the empty state
 * needs to tell "no history yet" apart from "nothing matched".
 */
data class HistoryListState(
    val groups: List<HistoryGroup> = emptyList(),
    val total: Int = 0,
    val matched: Int = 0,
) {
    val isFiltered: Boolean get() = matched != total
}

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

    /**
     * Reactive session list. This used to be a MutableStateFlow filled by an
     * imperative refresh() in init — since the view model outlives a session,
     * the Fortschritt tab showed stale data after finishing a workout until
     * something else happened to call refresh().
     */
    val sessions: StateFlow<List<SessionWithSets>> = sessionDao.observeSessionsWithSets()
        .catch { emit(emptyList()) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * The dashboard header's derived numbers (streak, weekly ring, day strip,
     * 8-week bars). They used to be `remember`ed inside [DashboardSection], i.e.
     * the whole history was grouped and reduced on the UI thread by the
     * composable itself.
     */
    val dashboard: StateFlow<DashboardData> = sessions
        .map { sessions ->
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            DashboardData(
                today = today,
                stats = Stats.from(sessions, zone, today),
                sessionDays = sessions
                    .map { Instant.ofEpochMilli(it.session.dateMs).atZone(zone).toLocalDate() }
                    .toSet(),
                bars = WeekBars.from(sessions, zone, today),
                isEmpty = sessions.isEmpty(),
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardData.empty())

    /** Personal bests, one per exercise, sorted by estimated 1RM (desc). */
    val prs: StateFlow<List<PrEntry>> = combine(
        exerciseDao.observeAll(),
        setLogDao.observeAll(),
    ) { exercises, logs ->
        val byId = exercises.associateBy { it.id }
        logs.groupBy { it.exerciseId }
            .mapNotNull { (id, sets) ->
                val exercise = byId[id] ?: return@mapNotNull null
                val best = bestForLogs(sets)
                best?.let { PrEntry(id, exercise.name, exercise.muscle, it) }
            }
            .sortedByDescending { it.best.e1rm }
    }
        // Grouping and reducing the whole set_logs table belongs off the main
        // dispatcher — viewModelScope is Main.immediate.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Weight targets with the current best weight for progress. */
    val targets: StateFlow<List<TargetEntry>> = combine(
        targetDao.observeAll(),
        exerciseDao.observeAll(),
        setLogDao.observeAll(),
    ) { targets, exercises, logs ->
        val byId = exercises.associateBy { it.id }
        val bestByExercise = logs.groupBy { it.exerciseId }.mapValues { (_, sets) ->
            bestForLogs(sets)?.weightKg ?: 0.0
        }
        targets.mapNotNull { target ->
            val exercise = byId[target.exerciseId] ?: return@mapNotNull null
            TargetEntry(target, exercise.name, bestByExercise[target.exerciseId] ?: 0.0)
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val query = MutableStateFlow("")
    private val period = MutableStateFlow(HistoryPeriod.All)

    fun setQuery(value: String) {
        query.value = value
    }

    fun setPeriod(value: HistoryPeriod) {
        period.value = value
    }

    /**
     * Search + period window + month grouping, all off the main thread. The
     * grouping and the free-text match run over the whole history (every set
     * name is searched), which is exactly the kind of reduction that must not
     * happen during composition.
     */
    val listState: StateFlow<HistoryListState> = combine(
        sessions,
        query,
        period,
    ) { all, text, window ->
        val zone = ZoneId.systemDefault()
        val cutoff = window.days?.let { LocalDate.now(zone).minusDays(it.toLong()) }
        val needle = text.trim()

        val matched = all.filter { entry ->
            val date = Instant.ofEpochMilli(entry.session.dateMs).atZone(zone).toLocalDate()
            val inWindow = cutoff == null || !date.isBefore(cutoff)
            val matchesText = needle.isEmpty() ||
                entry.session.name.contains(needle, ignoreCase = true) ||
                entry.sets.any { it.name.contains(needle, ignoreCase = true) }
            inWindow && matchesText
        }

        val monthYear = AppDateFormats.current().monthYear
        HistoryListState(
            groups = matched
                .groupBy {
                    Instant.ofEpochMilli(it.session.dateMs).atZone(zone).toLocalDate()
                        .withDayOfMonth(1)
                }
                .entries
                .sortedByDescending { it.key }
                .map { (month, entries) ->
                    HistoryGroup(
                        label = month.format(monthYear),
                        sessions = entries.sortedByDescending { it.session.dateMs },
                    )
                },
            total = all.size,
            matched = matched.size,
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryListState())

    /** HIST-03: remove a finalized session (sets cascade via FK). */
    fun deleteSession(id: String) {
        viewModelScope.launch {
            try {
                sessionDao.deleteSession(id)
            } catch (_: Throwable) {
                // best effort — the reactive list reflects reality
            }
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
