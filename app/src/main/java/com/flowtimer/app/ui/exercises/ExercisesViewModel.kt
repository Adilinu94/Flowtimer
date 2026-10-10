package com.flowtimer.app.ui.exercises

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.db.ExerciseDao
import com.flowtimer.app.data.db.SetLogDao
import com.flowtimer.app.data.db.TargetDao
import com.flowtimer.app.domain.Best
import com.flowtimer.app.domain.MUSCLE_KEYS
import com.flowtimer.app.domain.bestForLogs
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SetLogEntity
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** An exercise joined with its personal best and last logged set. */
data class ExerciseRow(
    val exercise: ExerciseEntity,
    val best: Best?,
    val last: SetLogEntity?,
)

/**
 * Read/write view model for the Übungen tab (v2 custom library): the
 * user-created exercises combined with set_logs into per-exercise
 * PR/last values, filtered by the live search query and muscle chip.
 * create()/delete() are the only writes — there is no seeded library.
 */
class ExercisesViewModel(
    private val exerciseDao: ExerciseDao,
    private val setLogDao: SetLogDao,
    private val targetDao: TargetDao,
) : ViewModel() {

    /** Muscle keys (v2 custom library, filter + picker); labels via `muscleLabel()`. */
    val muscles = MUSCLE_KEYS

    private val query = MutableStateFlow("")
    private val muscle = MutableStateFlow<String?>(null)

    private val all: StateFlow<List<ExerciseRow>> = combine(
        exerciseDao.observeAll(),
        setLogDao.observeAll(),
    ) { exercises, logs ->
        val byExercise = logs.groupBy { it.exerciseId }
        exercises.map { ex ->
            val sets = byExercise[ex.id].orEmpty()
            ExerciseRow(
                exercise = ex,
                best = bestForLogs(sets),
                last = sets.maxByOrNull { it.dateMs },
            )
        }
    }
        // viewModelScope is Dispatchers.Main.immediate: without this the whole
        // set_logs table was grouped and reduced on the UI thread on every
        // emission, which gets worse the longer the history grows.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val visible: StateFlow<List<ExerciseRow>> = combine(all, query, muscle) { rows, q, m ->
        rows.filter { row ->
            (m == null || row.exercise.muscle == m) &&
                (q.isBlank() || row.exercise.name.contains(q.trim(), ignoreCase = true))
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Whether any exercise exists at all (distinguishes empty vs. filtered-empty). */
    val hasExercises: StateFlow<Boolean> = all
        .map { it.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val searchQuery: StateFlow<String> = query.asStateFlow()
    val selectedMuscle: StateFlow<String?> = muscle.asStateFlow()

    fun setQuery(value: String) {
        query.value = value
    }

    /** Tap the active chip again clears the filter. */
    fun setMuscle(value: String?) {
        muscle.value = if (muscle.value == value) null else value
    }

    fun create(name: String, muscle: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch {
            // A failed insert must not take the process down — an uncaught
            // exception in launch reaches the default handler even under
            // SupervisorJob.
            runCatching {
                exerciseDao.insert(
                    ExerciseEntity(
                        id = UUID.randomUUID().toString(),
                        name = trimmed,
                        muscle = muscle,
                    ),
                )
            }
        }
    }

    fun delete(id: String) {
        viewModelScope.launch {
            runCatching {
                setLogDao.deleteForExercise(id)
                // Goals reference the exercise without a foreign key, so they
                // have to be cleaned up explicitly — otherwise they linger as
                // orphans that the history silently skips.
                targetDao.deleteForExercise(id)
                exerciseDao.delete(id)
            }
        }
    }
}
