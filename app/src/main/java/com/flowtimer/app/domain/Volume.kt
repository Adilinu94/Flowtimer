package com.flowtimer.app.domain

import com.flowtimer.app.entity.SessionSetEntity
import com.training.core.Units
import com.training.core.WorkoutMath

/**
 * Volume arithmetic — one place, backed by `training-core`.
 *
 * The core deliberately computes in whole milli-kilograms
 * (see [com.training.core.Units]) because 0.001 kg is not representable as a
 * binary Double, so sums and equality comparisons drift. The app had three
 * separate `weight * reps` Double implementations (SessionEngine,
 * SessionRecorder, and the dashboard), all bypassing that contract.
 *
 * Flowtimer has no load multiplier (no barbell-side modelling), so the
 * multiplier is always 1.
 */
private const val NO_LOAD_MULTIPLIER = 1

/** Volume of a single set in kg. Zero for unweighted (bodyweight) entries. */
fun setVolumeKg(weightKg: Double, reps: Int): Double =
    if (weightKg <= 0.0 || reps <= 0) {
        0.0
    } else {
        WorkoutMath.segmentVolumeKg(weightKg, NO_LOAD_MULTIPLIER, reps)
    }

/** Running total plus one more set, gram-exact. */
fun addVolumeKg(totalKg: Double, weightKg: Double, reps: Int): Double =
    Units.milliToKg(Units.kgToMilli(totalKg) + Units.kgToMilli(setVolumeKg(weightKg, reps)))

/** Total volume of persisted session sets, gram-exact. */
fun sessionVolumeKg(sets: List<SessionSetEntity>): Double =
    Units.milliToKg(
        sets.sumOf { Units.kgToMilli(setVolumeKg(it.weightKg, it.reps)) },
    )
