package com.flowtimer.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.domain.Best
import com.flowtimer.app.domain.SessionRecord
import com.flowtimer.app.domain.WeekResult
import com.flowtimer.app.domain.bestForLogs
import com.flowtimer.app.domain.streakCount
import com.flowtimer.app.domain.weekAgg
import com.flowtimer.app.domain.weekStartLocal
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/**
 * Everything the Home (Heute) tab renders, precomputed.
 *
 * These derivations used to live in `remember {}` blocks inside the composable,
 * i.e. they ran on the UI thread on every recomposition that changed one of
 * their keys — and each of them walks the whole session/set-log history. With a
 * few hundred sessions that is a measurable frame cost for numbers that only
 * change when the database does.
 */
data class HomeUiState(
    val today: LocalDate,
    /** Hour of day of the last tick — the greeting is picked from this. */
    val hour: Int,
    val week: WeekResult,
    val streak: Int,
    val sessionDays: Set<LocalDate>,
    val exercises: List<ExerciseEntity>,
    val muscleCounts: Map<String, Int>,
    val lastByExercise: Map<String, SetLogEntity?>,
    val bestByExercise: Map<String, Best?>,
)

/**
 * Read-side view model for the Home (Heute) tab — the GetFitPro-style start
 * screen. Exposes the three reactive sources the screen derives its stats from:
 * completed sessions (week aggregation, streak, stat cards), the exercise
 * library (muscle-category counts) and the set logs (last/PR per exercise).
 * Writes keep living in the SessionRecorder.
 */
/**
 * Pure derivation behind [HomeViewModel.state]: top-level and side-effect free
 * so it stays unit-testable without Android, a database or a clock. Every
 * dependency (including the time zone) is a parameter.
 */
fun deriveHomeUiState(
    sessions: List<WorkoutSessionEntity>,
    exercises: List<ExerciseEntity>,
    setLogs: List<SetLogEntity>,
    nowMs: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): HomeUiState {
    val todayTime = Instant.ofEpochMilli(nowMs).atZone(zone)
    val sessionsByExercise = setLogs.groupBy { it.exerciseId }

    return HomeUiState(
        today = todayTime.toLocalDate(),
        hour = todayTime.hour,
        week = weekAgg(
            sessions.map {
                SessionRecord(
                    id = it.id,
                    dateMs = it.dateMs,
                    name = it.name,
                    durationSec = it.durationSec,
                    totalSets = it.totalSets,
                    volumeKg = it.volumeKg,
                    prs = it.prs,
                )
            },
            // Same zone for the week start and the bucketing, otherwise the two
            // can disagree about which day a session belongs to.
            weekStartLocal(nowMs, zone),
            zone,
        ),
        streak = streakCount(sessions.map { it.dateMs }, nowMs, zone),
        // The shared WeekStrip works on calendar dates, not on a weekday
        // index — that index used to come from Calendar.DAY_OF_WEEK with a
        // hand-rolled Monday-first offset, a second way to get the same week
        // wrong.
        sessionDays = sessions
            .map { Instant.ofEpochMilli(it.dateMs).atZone(zone).toLocalDate() }
            .toSet(),
        exercises = exercises,
        muscleCounts = exercises.groupingBy { it.muscle }.eachCount(),
        lastByExercise = sessionsByExercise
            .mapValues { (_, logs) -> logs.maxByOrNull { it.dateMs } },
        bestByExercise = sessionsByExercise
            .mapValues { (_, logs) -> bestForLogs(logs) },
    )
}

class HomeViewModel(db: FlowtimerDatabase) : ViewModel() {

    /**
     * Finalized sessions only — the same source the Fortschritt tab reads.
     * With observeAll() the currently open session was counted here but not
     * there, so the two tabs disagreed on week count and streak.
     */
    private val sessions: StateFlow<List<WorkoutSessionEntity>> =
        db.sessionDao().observeCompleted()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val exercises: StateFlow<List<ExerciseEntity>> =
        db.exerciseDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val setLogs: StateFlow<List<SetLogEntity>> =
        db.setLogDao().observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * The clock the greeting/date/"today" derive from. It used to be a single
     * `remember { System.currentTimeMillis() }`, so an app that stayed open
     * across midnight (or across the morning) kept greeting the user with
     * yesterday's date. One tick per minute is enough for a date headline.
     */
    private val now: StateFlow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(NOW_TICK_MS)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), System.currentTimeMillis())

    val state: StateFlow<HomeUiState> = combine(
        sessions,
        exercises,
        setLogs,
        now,
    ) { sessions, exercises, setLogs, nowMs ->
        deriveHomeUiState(sessions, exercises, setLogs, nowMs)
    }
        // viewModelScope is Dispatchers.Main.immediate: without this the week
        // aggregation, the streak and the per-exercise grouping all ran on the
        // UI thread.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), initialUiState())

    private companion object {
        const val NOW_TICK_MS = 60_000L

        /**
         * Empty-but-well-formed initial state: the screen renders its empty
         * states instead of a hole while the first DB emission is in flight.
         */
        fun initialUiState(): HomeUiState {
            val nowMs = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val todayTime = Instant.ofEpochMilli(nowMs).atZone(zone)
            return HomeUiState(
                today = todayTime.toLocalDate(),
                hour = todayTime.hour,
                week = weekAgg(emptyList(), weekStartLocal(nowMs), zone),
                streak = 0,
                sessionDays = emptySet(),
                exercises = emptyList(),
                muscleCounts = emptyMap(),
                lastByExercise = emptyMap(),
                bestByExercise = emptyMap(),
            )
        }
    }
}
