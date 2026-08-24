package com.flowtimer.app.ui.builder

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.data.TimerPreferences
import com.flowtimer.app.data.db.ExerciseDao
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Phase 15 Builder: assemble a workout from the user's own exercises —
 * order (up/down), set stepper per exercise, workout name, persisted draft
 * (PlanStore-Wiring via TimerPreferences) and session start.
 */
class BuilderViewModel(
    private val exerciseDao: ExerciseDao,
    private val preferences: TimerPreferences,
) : ViewModel() {

    data class DraftItem(val exerciseId: String, val name: String, val sets: Int)

    /** The user's exercise library for the picker. */
    val allExercises = exerciseDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /** One-shot draft restore (PlanStore-Wiring). */
    suspend fun loadDraft(): Pair<List<DraftItem>, String> {
        val name = preferences.planName.first()
        return decodeDraft(preferences.planDraft.first()).mapNotNull { (id, sets) ->
            exerciseDao.byId(id)?.let { DraftItem(it.id, it.name, sets) }
        } to name
    }

    fun persist(draftItems: List<DraftItem>, name: String) {
        viewModelScope.launch {
            preferences.savePlanDraft(
                encodeDraft(draftItems.map { it.exerciseId to it.sets }),
                name,
            )
        }
    }

    companion object {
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
