package com.flowtimer.app.domain

/**
 * When the spoken time announcement fires during a rest.
 *
 * Three thresholds: one minute, thirty seconds and a countdown from ten.
 * The files themselves live in `res/raw` and are played by
 * `RestFeedback.announce`.
 *
 * The crossing is detected, not the value: a countdown that jumps (the user
 * picks a shorter rest mid-run) must not announce a minute that is gone.
 * A natural tick changes the remaining seconds by 0 or 1, a jump by more —
 * that difference is what separates the two.
 */
object SoundAnnouncement {

    /** The remaining seconds at which an announcement is spoken. */
    val thresholds = listOf(60, 30, 10)

    /**
     * The threshold that was just crossed, or null.
     *
     * @param previous remaining seconds before the step
     * @param current remaining seconds after the step
     */
    fun thresholdCrossed(previous: Int, current: Int): Int? {
        // Not a countdown tick (0 or 1 s) but a jump: the rest was changed.
        if (previous - current !in 0..2) return null
        return thresholds.firstOrNull { previous > it && current <= it }
    }
}
