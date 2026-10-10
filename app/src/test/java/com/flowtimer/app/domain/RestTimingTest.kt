package com.flowtimer.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * V4 §2.6 — the arithmetic that decides what a set's rest entry says was
 * duplicated in two classes and covered by zero tests. These are the numbers
 * the training history is built from, so each path gets an explicit case.
 */
class RestTimingTest {

    /** Controllable wall clock + monotonic clock. */
    private class FakeClock {
        var wall: Long = 1_700_000_000_000L
        var elapsed: Long = 10_000L

        fun advance(ms: Long) {
            wall += ms
            elapsed += ms
        }
    }

    private fun timing(clock: FakeClock) = RestTiming(
        wallClockMs = { clock.wall },
        elapsedMs = { clock.elapsed },
    )

    @Test
    fun `sensor path measures rest from rest start to pick-up`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(90)
        clock.advance(95_000L)   // 95 s of rest pass
        t.onSetStarted()         // the phone was put down, set begins
        clock.advance(30_000L)   // 30 s set
        val snap = t.snapshot(fromSensor = true)

        assertThat(snap.restTargetSeconds).isEqualTo(90)
        assertThat(snap.restActualSeconds).isEqualTo(95)
        assertThat(snap.overtimeSeconds).isEqualTo(5)
        // The set started when the phone was put down, not when the pick-up fired.
        assertThat(snap.setStartedAt).isEqualTo(clock.wall - 30_000L)
    }

    @Test
    fun `manual path measures rest from rest start to now`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(60)
        clock.advance(72_000L)
        val snap = t.snapshot(fromSensor = false)

        assertThat(snap.restActualSeconds).isEqualTo(72)
        assertThat(snap.overtimeSeconds).isEqualTo(12)
        // No set timestamp from a put-down: the rest start is the honest anchor.
        assertThat(snap.setStartedAt).isEqualTo(clock.wall - 72_000L)
    }

    @Test
    fun `a rest inside its target has no overtime`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(120)
        clock.advance(80_000L)

        val snap = t.snapshot(fromSensor = false)
        assertThat(snap.restActualSeconds).isEqualTo(80)
        assertThat(snap.overtimeSeconds).isEqualTo(0)
    }

    @Test
    fun `paused time is not billed as rest - manual path`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(60)
        clock.advance(20_000L)
        t.onPaused()
        clock.advance(30_000L)   // frozen: must not count
        t.onResumed()
        clock.advance(10_000L)   // 20_000 + 10_000 = 30 s of real rest

        val snap = t.snapshot(fromSensor = false)
        assertThat(snap.restActualSeconds).isEqualTo(30)
    }

    @Test
    fun `paused time is not billed as rest - sensor path`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(60)
        clock.advance(20_000L)
        t.onPaused()
        clock.advance(45_000L)
        t.onResumed()
        clock.advance(5_000L)
        t.onSetStarted()
        clock.advance(40_000L)

        val snap = t.snapshot(fromSensor = true)
        assertThat(snap.restActualSeconds).isEqualTo(25)
        assertThat(snap.overtimeSeconds).isEqualTo(0)
    }

    @Test
    fun `snapshot while still paused excludes the open pause`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(60)
        clock.advance(15_000L)
        t.onPaused()
        clock.advance(50_000L)   // still paused when the set is logged

        val snap = t.snapshot(fromSensor = false)
        assertThat(snap.restActualSeconds).isEqualTo(15)
    }

    @Test
    fun `pause is idempotent and resume without pause is a no-op`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onResumed()            // nothing to resume
        t.onRestStarted(60)
        clock.advance(10_000L)
        t.onPaused()
        t.onPaused()             // second pause must not restart the offset
        clock.advance(5_000L)
        t.onResumed()
        clock.advance(10_000L)

        assertThat(t.snapshot(fromSensor = false).restActualSeconds).isEqualTo(20)
    }

    @Test
    fun `pause offset is scoped to one rest`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(60)
        t.onPaused()
        clock.advance(30_000L)
        t.onResumed()
        clock.advance(60_000L)
        assertThat(t.snapshot(fromSensor = false).restActualSeconds).isEqualTo(60)

        // Next rest: the previous pause must not shrink it.
        t.onRestStarted(60)
        clock.advance(60_000L)
        assertThat(t.snapshot(fromSensor = false).restActualSeconds).isEqualTo(60)
    }

    @Test
    fun `retarget keeps the start but moves the target`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(60)
        clock.advance(30_000L)
        t.retargetRest(180)

        val snap = t.snapshot(fromSensor = false)
        assertThat(snap.restActualSeconds).isEqualTo(30)
        assertThat(snap.restTargetSeconds).isEqualTo(180)
        assertThat(snap.overtimeSeconds).isEqualTo(0)
    }

    @Test
    fun `no rest known yields zeroes and the current wall clock`() {
        val clock = FakeClock()
        val t = timing(clock)

        val snap = t.snapshot(fromSensor = true)
        assertThat(snap.restActualSeconds).isEqualTo(0)
        assertThat(snap.restTargetSeconds).isEqualTo(0)
        assertThat(snap.overtimeSeconds).isEqualTo(0)
        assertThat(snap.setStartedAt).isEqualTo(clock.wall)
    }

    @Test
    fun `reset clears everything and set-logged clears the set anchor`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(90)
        clock.advance(90_000L)
        t.onSetStarted()
        t.onSetLogged()
        clock.advance(10_000L)

        // After logging, the set anchor is gone but the rest anchor remains.
        val afterLog = t.snapshot(fromSensor = true)
        assertThat(afterLog.restActualSeconds).isEqualTo(100)

        t.reset()
        assertThat(t.targetSeconds).isEqualTo(0)
        assertThat(t.snapshot(fromSensor = false).restActualSeconds).isEqualTo(0)
    }

    @Test
    fun `a clock jump backwards cannot produce negative rest`() {
        val clock = FakeClock()
        val t = timing(clock)

        t.onRestStarted(60)
        clock.advance(10_000L)
        clock.elapsed -= 30_000L   // monotonic clock misbehaving / re-basing

        assertThat(t.snapshot(fromSensor = false).restActualSeconds).isEqualTo(0)
    }
}
