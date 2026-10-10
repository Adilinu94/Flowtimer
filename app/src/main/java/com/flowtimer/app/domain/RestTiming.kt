package com.flowtimer.app.domain

/**
 * The one place rest/set bookkeeping happens (V4 §2.6).
 *
 * Both the standalone engine ([com.flowtimer.app.service.TimerEngine]) and the
 * training orchestrator ([com.flowtimer.app.ui.session.SessionController]) used
 * to carry their own copy of this arithmetic: five fields each, the same branch
 * for the sensor path, the same fallback chain for a missing timestamp, the
 * same `overtime = actual - target`. Two truths for one number — a change had to
 * be made twice, and the second copy was the one that got forgotten.
 *
 * Two clocks are injected so the value is a plain JVM test:
 *  * [wallClockMs] is what gets persisted (a timestamp must be wall clock), and
 *  * [elapsedMs] is monotonic and is the **only** clock used for deltas, so a
 *    DST switch or a clock correction can no longer turn a 2-minute rest into
 *    hours (V4 §2.9, P-5-5: monotonic in-memory, wall clock at the persistence
 *    boundary).
 *
 * Paused countdown time is excluded from the rest in both directions (V4 §2.2):
 * pausing is the documented "I have to step away" case, and billing that time
 * as rest would silently corrupt the history the whole app is built on.
 *
 * Not thread safe by itself — every caller owns one instance on one dispatcher.
 */
class RestTiming(
    private val wallClockMs: () -> Long,
    private val elapsedMs: () -> Long,
) {

    private var setStartedAtWall: Long? = null
    private var setStartedElapsed: Long? = null
    private var restStartedAtWall: Long? = null
    private var restStartedElapsed: Long? = null
    private var restTargetSeconds: Int = 0
    private var pausedTotalMs: Long = 0L
    private var pausedAtElapsed: Long? = null

    /** Length of the rest that is currently being measured. */
    val targetSeconds: Int get() = restTargetSeconds

    /** The phone was put down — a set is running. */
    fun onSetStarted() {
        setStartedAtWall = wallClockMs()
        setStartedElapsed = elapsedMs()
    }

    /**
     * A rest countdown begins. [targetSeconds] is what the user asked for; the
     * pause offset belongs to exactly one rest and is reset here.
     */
    fun onRestStarted(targetSeconds: Int) {
        restStartedAtWall = wallClockMs()
        restStartedElapsed = elapsedMs()
        restTargetSeconds = targetSeconds
        pausedTotalMs = 0L
        pausedAtElapsed = null
    }

    /**
     * The rest duration changed mid-flight (preset pick or nudge). The start
     * timestamp stays — the rest began when it began — only the target moves.
     */
    fun retargetRest(targetSeconds: Int) {
        restTargetSeconds = targetSeconds
    }

    /** The countdown is frozen. Idempotent. */
    fun onPaused() {
        if (pausedAtElapsed == null) pausedAtElapsed = elapsedMs()
    }

    /** The countdown continues; the frozen stretch is added to the offset. */
    fun onResumed() {
        val pausedAt = pausedAtElapsed ?: return
        pausedTotalMs += (elapsedMs() - pausedAt).coerceAtLeast(0L)
        pausedAtElapsed = null
    }

    /** A new session begins: nothing from the previous one survives. */
    fun reset() {
        setStartedAtWall = null
        setStartedElapsed = null
        restStartedAtWall = null
        restStartedElapsed = null
        restTargetSeconds = 0
        pausedTotalMs = 0L
        pausedAtElapsed = null
    }

    /** The set was logged; its start timestamps have been consumed. */
    fun onSetLogged() {
        setStartedAtWall = null
        setStartedElapsed = null
    }

    /**
     * The numbers for one [SetCompleted], computed once for both callers.
     *
     * Field convention (unchanged, 05-02): the rest fields describe the rest
     * that PRECEDED the completed set.
     *  * sensor path  — actual = pick-up minus rest start (the pick-up *is* the
     *    set's end),
     *  * manual path  — actual = now minus rest start (button press, no
     *    put-down for this set index).
     */
    fun snapshot(fromSensor: Boolean): RestSnapshot {
        val now = wallClockMs()
        val nowElapsed = elapsedMs()

        // A snapshot taken while the countdown is frozen must not count the
        // still-open pause either.
        val pauseOffsetMs = pausedTotalMs + (pausedAtElapsed?.let { nowElapsed - it } ?: 0L)

        val restElapsed = restStartedElapsed
        val restActualSeconds = when {
            fromSensor && setStartedElapsed != null && restElapsed != null ->
                secondsBetween(restStarted = restElapsed, until = setStartedElapsed!!, pauseOffsetMs)

            restElapsed != null ->
                secondsBetween(restStarted = restElapsed, until = nowElapsed, pauseOffsetMs)

            else -> 0
        }

        return RestSnapshot(
            setStartedAt = when {
                fromSensor && setStartedAtWall != null -> setStartedAtWall!!
                restStartedAtWall != null -> restStartedAtWall!!
                else -> now
            },
            restTargetSeconds = restTargetSeconds,
            restActualSeconds = restActualSeconds,
            overtimeSeconds = (restActualSeconds - restTargetSeconds).coerceAtLeast(0),
        )
    }

    private fun secondsBetween(restStarted: Long, until: Long, pauseOffsetMs: Long): Int =
        ((until - restStarted - pauseOffsetMs) / 1000L).coerceAtLeast(0L).toInt()
}

/** What one completed set contributes to the recording. */
data class RestSnapshot(
    val setStartedAt: Long,
    val restTargetSeconds: Int,
    val restActualSeconds: Int,
    val overtimeSeconds: Int,
)
