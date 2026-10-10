package com.flowtimer.app.service

import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Pins the clock used by the notification and the countdown.
 *
 * It is formatted with [Locale.ROOT] on purpose: these are digits the user
 * compares at a glance, not prose — an Arabic device must not render them in
 * Arabic-Indic numerals. And the sign belongs to the whole clock, not to the
 * seconds field, which is how `-5` used to come out as `0:-5`.
 *
 * Deliberately kept to the pure formatter: the notification's own rendering
 * needs a `Context` (Robolectric), see `design/V4-UMBAU.md` §2.8.
 */
class NotificationClockTest {

    private val original = Locale.getDefault()

    @After
    fun restoreLocale() {
        Locale.setDefault(original)
    }

    @Test
    fun formatsMinutesAndSeconds() {
        assertEquals("0:00", TimerNotificationBuilder.formatTime(0))
        assertEquals("0:09", TimerNotificationBuilder.formatTime(9))
        assertEquals("1:05", TimerNotificationBuilder.formatTime(65))
        assertEquals("10:00", TimerNotificationBuilder.formatTime(600))
    }

    @Test
    fun negativeValuesKeepTheSignOnTheWholeClock() {
        assertEquals("-0:05", TimerNotificationBuilder.formatTime(-5))
        assertEquals("-2:00", TimerNotificationBuilder.formatTime(-120))
    }

    @Test
    fun digitsStayLatinEvenInNonLatinNumberingLocales() {
        // Hindi (Devanagari digits) and Arabic (Arabic-Indic digits) are the
        // locales that would otherwise change the countdown's digits.
        for (locale in listOf(Locale.forLanguageTag("hi-IN"), Locale.forLanguageTag("ar-EG"))) {
            Locale.setDefault(locale)
            assertEquals("1:05", TimerNotificationBuilder.formatTime(65))
        }
    }
}
