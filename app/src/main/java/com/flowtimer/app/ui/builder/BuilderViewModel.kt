package com.flowtimer.app.ui.builder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.ExerciseDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Phase 15 Builder: assemble a workout from the user's own exercises —
 * order (up/down), set stepper per exercise, workout name, persisted draft
 * (PlanStore-Wiring via TimerPreferences) and session start.
 *
 * The draft lives HERE, not in the composable. It used to be `remember`ed in
 * [BuilderScreen] while the "already restored" guard was `rememberSaveable`:
 * after a rotation the guard survived and the items did not, so the plan came
 * back empty — and the next keystroke persisted that empty list over the
 * saved draft. A ViewModel outlives configuration changes, so the guard and
 * the data it guards now share one lifetime.
 */
class BuilderViewModel(
    private val exerciseDao: ExerciseDao,
    private val preferences: TimerPreferences,
) : ViewModel() {

    data class DraftItem(val exerciseId: String, val name: String, val sets: Int)

    /** The user's exercise library for the picker. */
    val allExercises = exerciseDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _items = MutableStateFlow<List<DraftItem>>(emptyList())
    val items: StateFlow<List<DraftItem>> = _items.asStateFlow()

    private val _name = MutableStateFlow("")
    val name: StateFlow<String> = _name.asStateFlow()

    /**
     * How many persisted draft entries pointed at exercises that no longer
     * exist. Those are dropped on restore; without this the plan would just
     * silently come back shorter than the user left it.
     */
    private val _droppedOnRestore = MutableStateFlow(0)
    val droppedOnRestore: StateFlow<Int> = _droppedOnRestore.asStateFlow()

    /**
     * Set counts the user configured, kept per exercise id so that removing
     * an exercise in the picker and adding it back does not silently reset a
     * carefully dialled 8 to the default 3.
     */
    private val rememberedSets = mutableMapOf<String, Int>()

    private var persistJob: Job? = null

    /** True while an edit has not yet reached DataStore. */
    private var dirty = false

    init {
        viewModelScope.launch {
            val savedName = preferences.planName.first()
            val encoded = decodeDraft(preferences.planDraft.first())
            val restored = encoded.mapNotNull { (id, sets) ->
                exerciseDao.byId(id)?.let { DraftItem(it.id, it.name, sets) }
            }
            restored.forEach { rememberedSets[it.exerciseId] = it.sets }
            _droppedOnRestore.value = encoded.size - restored.size
            _items.value = restored
            _name.value = savedName
        }
    }

    fun acknowledgeDropped() {
        _droppedOnRestore.value = 0
    }

    fun setName(value: String) {
        _name.value = value
        schedulePersist()
    }

    fun setSets(index: Int, sets: Int) = mutate { list ->
        val item = list[index]
        val clamped = sets.coerceIn(1, MAX_SETS_PER_EXERCISE)
        rememberedSets[item.exerciseId] = clamped
        list[index] = item.copy(sets = clamped)
    }

    fun moveUp(index: Int) = mutate { list ->
        if (index > 0) list.add(index - 1, list.removeAt(index))
    }

    fun moveDown(index: Int) = mutate { list ->
        if (index < list.size - 1) list.add(index + 1, list.removeAt(index))
    }

    fun removeAt(index: Int) = mutate { list ->
        if (index in list.indices) list.removeAt(index)
    }

    /** Picker tap: in the plan -> out, out -> in (restoring its set count). */
    fun toggle(exerciseId: String, exerciseName: String) = mutate { list ->
        val existing = list.indexOfFirst { it.exerciseId == exerciseId }
        if (existing >= 0) {
            list.removeAt(existing)
        } else {
            list.add(
                DraftItem(
                    exerciseId = exerciseId,
                    name = exerciseName,
                    sets = rememberedSets[exerciseId] ?: DEFAULT_SETS,
                ),
            )
        }
    }

    private fun mutate(transform: (MutableList<DraftItem>) -> Unit) {
        _items.value = _items.value.toMutableList().also(transform)
        schedulePersist()
    }

    /**
     * Debounced, shared by the name and the plan itself. The name was debounced
     * from the start, but every stepper tap, reorder and removal wrote the full
     * draft to DataStore immediately — one disk write per tap on the +
     * button. The draft is one small string, so a trailing-edge debounce is
     * enough to collapse a burst of taps into a single write.
     */
    private fun schedulePersist() {
        dirty = true
        persistJob?.cancel()
        persistJob = viewModelScope.launch {
            delay(PERSIST_DEBOUNCE_MS)
            persistNow()
        }
    }

    private fun persistNow() {
        val snapshot = _items.value
        val currentName = _name.value
        viewModelScope.launch {
            try {
                preferences.savePlanDraft(
                    encodeDraft(snapshot.map { it.exerciseId to it.sets }),
                    currentName,
                )
                dirty = false
            } catch (_: Throwable) {
                // Stay dirty: the final flush in onCleared gets another chance.
            }
        }
    }

    /**
     * Flushes an edit that is still inside the debounce window. Without this a
     * tap followed by leaving the app within [PERSIST_DEBOUNCE_MS] was lost.
     * `viewModelScope` is already cancelled at this point, so the flush runs on
     * its own short-lived scope.
     */
    override fun onCleared() {
        persistJob?.cancel()
        if (dirty) {
            val items = _items.value
            val name = _name.value
            val flushScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
            flushScope.launch {
                try {
                    preferences.savePlanDraft(
                        encodeDraft(items.map { it.exerciseId to it.sets }),
                        name,
                    )
                } finally {
                    flushScope.cancel()
                }
            }
        }
    }

    companion object {
        const val MAX_SETS_PER_EXERCISE = 10
        const val DEFAULT_SETS = 3
        private const val PERSIST_DEBOUNCE_MS = 400L

        fun encodeDraft(pairs: List<Pair<String, Int>>): String =
            pairs.joinToString(";") { "${it.first}:${it.second}" }

        fun decodeDraft(raw: String): List<Pair<String, Int>> =
            if (raw.isBlank()) {
                emptyList()
            } else {
                raw.split(";").mapNotNull { entry ->
                    val idx = entry.indexOf(':')
                    if (idx <= 0) {
                        null
                    } else {
                        val id = entry.substring(0, idx)
                        val sets = entry.substring(idx + 1).toIntOrNull()
                        if (id.isNotBlank() && sets != null && sets > 0) id to sets else null
                    }
                }
            }
    }
}
