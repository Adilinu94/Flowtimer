package com.flowtimer.app.service

import android.app.Notification
import androidx.core.app.NotificationCompat
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Pins what the notification shows — and above all *where* it shows it.
 *
 * The remaining time is the **title**, not the text: a collapsed
 * notification shows the title prominently, while the text line is the first
 * thing that gets truncated or hidden. "How long is left" is the one thing
 * the user looks at, so it goes where it cannot disappear.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "de")
class TimerNotificationBuilderTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun build(state: TimerState): Notification =
        TimerNotificationBuilder.build(context, state)

    @Test
    fun `the remaining time is the title of the countdown notification`() {
        val notification = build(
            TimerState(
                phase = TimerPhase.Running,
                remainingSeconds = 90,
                restTargetSeconds = 90,
                restLabel = "Bankdruecken",
                exerciseName = "Bankdruecken",
                currentSet = 2,
                totalSets = 5,
            ),
        )
        assertEquals(
            "the remaining time must be the title, so it is visible without expanding",
            "1:30",
            notification.extras.getString(Notification.EXTRA_TITLE),
        )
    }

    @Test
    fun `the countdown notification names the exercise and the set in the text`() {
        val notification = build(
            TimerState(
                phase = TimerPhase.Running,
                remainingSeconds = 42,
                restTargetSeconds = 90,
                exerciseName = "Bankdruecken",
                currentSet = 2,
                totalSets = 5,
            ),
        )
        val text = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertTrue("the exercise must be named: $text", text.contains("Bankdruecken"))
        assertTrue("the set counter must be named: $text", text.contains("2"))
    }

    @Test
    fun `the work stage shows the exercise as the title and a hint in the text`() {
        val notification = build(
            TimerState(
                phase = TimerPhase.Idle,
                sessionActive = true,
                exerciseName = "Bankdruecken",
                currentSet = 1,
                totalSets = 3,
            ),
        )
        assertEquals(
            "Bankdruecken",
            notification.extras.getString(Notification.EXTRA_TITLE),
        )
        val text = notification.extras.getString(Notification.EXTRA_TEXT).orEmpty()
        assertTrue("the hint must ask for the values: $text", text.contains("Gewicht"))
    }

    @Test
    fun `the work stage offers weight, reps and the log action`() {
        val notification = build(
            TimerState(
                phase = TimerPhase.Idle,
                sessionActive = true,
                exerciseName = "Bankdruecken",
                currentSet = 1,
                totalSets = 3,
            ),
        )
        val actions = notification.actions ?: emptyArray()
        assertEquals(3, actions.size)
        val titles = actions.map { it.title?.toString() }
        assertTrue("no weight field: $titles", titles.any { it?.contains("Gewicht") == true })
        assertTrue("no reps field: $titles", titles.any { it?.contains("Wdh") == true })
        assertTrue("no log action: $titles", titles.any { it?.contains("Satz loggen") == true })
        // Two of the three actions carry an inline input field.
        val withInput = actions.count { it.remoteInputs?.isNotEmpty() == true }
        assertEquals("weight and reps are typed into the notification", 2, withInput)
    }

    @Test
    fun `the resting countdown keeps the transport actions`() {
        val notification = build(
            TimerState(
                phase = TimerPhase.Running,
                remainingSeconds = 30,
                restTargetSeconds = 90,
                sessionActive = true,
                exerciseName = "Bankdruecken",
            ),
        )
        val titles = (notification.actions ?: emptyArray()).map { it.title?.toString() }
        assertTrue("no pause action: $titles", titles.any { it?.contains("Pause") == true })
        assertTrue("no skip action: $titles", titles.any { it?.contains("Skip") == true })
    }

    @Test
    fun `the overtime shows the plus in the title`() {
        val notification = build(
            TimerState(
                phase = TimerPhase.Overtime,
                overtimeSeconds = 12,
                exerciseName = "Bankdruecken",
            ),
        )
        assertEquals(
            "+0:12",
            notification.extras.getString(Notification.EXTRA_TITLE),
        )
    }

    @Test
    fun `the notification is a live update while the rest runs`() {
        val notification = build(
            TimerState(
                phase = TimerPhase.Running,
                remainingSeconds = 42,
                restTargetSeconds = 90,
                sessionActive = true,
            ),
        )
        // The progress style is what makes it a Live Update on Android 16+.
        val style = notification.extras.getString(
            "androidx.core.app.extra.COMPAT_TEMPLATE",
        )
        assertNotNull("the rest must carry the progress style", style)
        assertTrue(
            "the progress style is the Live Update template",
            style!!.contains("ProgressStyle"),
        )
        assertEquals(
            NotificationCompat.CATEGORY_ALARM,
            notification.category,
        )
    }
}
