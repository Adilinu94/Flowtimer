package com.flowtimer.app.domain

import kotlin.math.roundToInt

/**
 * Personal-best logic, ported from GetFitPro (proto bestFor, L769-774)
 * without the bodyweight branch — Flowtimer's library carries weighted
 * exercises only (Bauplan §2, decision 5).
 *
 * PR = max weight, tiebreak on reps; estimated 1RM = round(w * (1 + reps/30)).
 */
fun bestFor(sets: List<LoggedSet>): Best? {
    if (sets.isEmpty()) return null
    var b = sets[0]
    for (x in sets) if (x.weightKg > b.weightKg || (x.weightKg == b.weightKg && x.reps > b.reps)) b = x
    return Best(b.weightKg, b.reps, (b.weightKg * (1 + b.reps / 30.0)).roundToInt(), b.dateMs)
}

/** Estimated one-rep max (proto: round(w * (1 + reps/30))). */
fun e1rm(weightKg: Double, reps: Int): Int = (weightKg * (1 + reps / 30.0)).roundToInt()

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
