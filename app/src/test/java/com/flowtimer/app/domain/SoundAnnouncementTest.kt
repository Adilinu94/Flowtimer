package com.flowtimer.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The spoken announcement fires on a *crossing*, not on a value: a countdown
 * that jumps (the user picks a shorter rest mid-run) must not announce a
 * minute that is gone, and a countdown that ticks must announce exactly once
 * per threshold.
 */
class SoundAnnouncementTest {

    @Test
    fun `the three thresholds are one minute, thirty seconds and ten`() {
        assertEquals(listOf(60, 30, 10), SoundAnnouncement.thresholds)
    }

    @Test
    fun `crossing a threshold announces it`() {
        assertEquals(60, SoundAnnouncement.thresholdCrossed(previous = 61, current = 60))
        assertEquals(30, SoundAnnouncement.thresholdCrossed(previous = 31, current = 30))
        assertEquals(10, SoundAnnouncement.thresholdCrossed(previous = 11, current = 10))
    }

    @Test
    fun `a tick inside a threshold announces nothing`() {
        assertNull(SoundAnnouncement.thresholdCrossed(previous = 45, current = 44))
        assertNull(SoundAnnouncement.thresholdCrossed(previous = 30, current = 30))
        assertNull(SoundAnnouncement.thresholdCrossed(previous = 30, current = 29))
    }

    @Test
    fun `a jumped countdown announces nothing`() {
        // The user picked a 30 s rest while a 90 s rest was running: the
        // minute is gone, so nobody wants to hear "one minute" now.
        assertNull(SoundAnnouncement.thresholdCrossed(previous = 90, current = 30))
        // The rest was extended: the countdown grows, nothing is crossed.
        assertNull(SoundAnnouncement.thresholdCrossed(previous = 30, current = 60))
    }

    @Test
    fun `a rest shorter than a minute only announces the lower thresholds`() {
        assertNull(SoundAnnouncement.thresholdCrossed(previous = 45, current = 44))
        assertEquals(30, SoundAnnouncement.thresholdCrossed(previous = 31, current = 30))
    }
}
