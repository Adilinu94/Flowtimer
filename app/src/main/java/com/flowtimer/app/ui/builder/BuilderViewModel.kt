package com.flowtimer.app.ui.builder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.ExerciseDao
import kotlinx.coroutines.Job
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

    private var nameWriteJob: Job? = null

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
        // Debounced: this used to write to DataStore on every single keystroke.
        nameWriteJob?.cancel()
        nameWriteJob = viewModelScope.launch {
            delay(NAME_WRITE_DEBOUNCE_MS)
            persistNow()
        }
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
        persistNow()
    }

    private fun persistNow() {
        val snapshot = _items.value
        val currentName = _name.value
        viewModelScope.launch {
            preferences.savePlanDraft(
                encodeDraft(snapshot.map { it.exerciseId to it.sets }),
                currentName,
            )
        }
    }

    companion object {
        const val MAX_SETS_PER_EXERCISE = 10
        const val DEFAULT_SETS = 3
        private const val NAME_WRITE_DEBOUNCE_MS = 400L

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
