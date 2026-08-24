package com.flowtimer.app.domain

/** Target progress fraction, clamped to 0..1 (proto L951). */
fun targetPct(cur: Double, start: Double, target: Double): Double {
    val denom = (target - start).let { if (it == 0.0) 1.0 else it }
    return ((cur - start) / denom).coerceIn(0.0, 1.0)
}
