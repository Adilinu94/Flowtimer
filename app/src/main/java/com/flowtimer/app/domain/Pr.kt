package com.flowtimer.app.domain

import com.training.core.PrCalculator
import com.training.core.TrainedSegment
import com.training.core.WorkoutMath
import kotlin.math.roundToInt

/**
 * Adapter auf `training-core` (design.md Abschnitt 2/5): Die PR-Wahrheit
 * liegt im Kern (`PrCalculator.bestSet`, `WorkoutMath.estimatedOneRmKg`);
 * hier bleiben nur Flowtimers UI-Typen [LoggedSet] und [Best].
 *
 * Verhalten unveraendert: PR = hoechste Last, Gleichstand entscheidet mehr
 * Reps; geschaetztes 1RM = round(w * (1 + reps/30)).
 */
fun bestFor(sets: List<LoggedSet>): Best? {
    val best = PrCalculator.bestSet(sets.map { TrainedSegment(it.weightKg, it.reps, it.dateMs) }) ?: return null
    return Best(best.loadKg, best.reps, e1rm(best.loadKg, best.reps), best.completedAtEpochMs)
}

/**
 * Estimated one-rep max as a whole number. Der Kern liefert `null`
 * ausserhalb 1..10 Reps oder bei Last <= 0; Flowtimer zeigt dort 0 an —
 * das war schon vor der Kern-Extraktion so (`e1rm(0.0, 10) == 0`).
 */
fun e1rm(weightKg: Double, reps: Int): Int =
    WorkoutMath.estimatedOneRmKg(weightKg, reps)?.roundToInt() ?: 0

/** A single logged working set (mirrors set_logs). */
data class LoggedSet(
    val exerciseId: String,
    val weightKg: Double,
    val reps: Int,
    val dateMs: Long,
)

/** Derived personal best for an exercise. */
data class Best(
    val weightKg: Double,
    val reps: Int,
    val e1rm: Int,
    val dateMs: Long,
)
