package com.flowtimer.app.domain

/**
 * Target progress fraction, clamped to 0..1 (proto L951). Die Berechnung
 * liegt im Kern (`training-core`, design.md Abschnitt 2); dies ist nur der
 * Alias, damit Flowtimers Aufrufstellen unveraendert bleiben.
 */
fun targetPct(cur: Double, start: Double, target: Double): Double = com.training.core.targetPct(cur, start, target)
