package com.flowtimer.app.domain

import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * The formats used to be hand-written patterns in four UI files, two of them
 * pinned to `Locale.GERMAN` (V4 §2.4). These tests pin down what the shared
 * source actually produces, so a "fix" cannot silently turn the German header
 * into a US-ordered date or drop the ordinal dot.
 */
class DateFormatsTest {

    @Test
    fun germanHeaderUsesGermanMonthName() {
        val text = AppDateFormats(Locale.GERMAN)
            .longDate
            .format(LocalDate.of(2026, 9, 12))

        assertEquals("Samstag, 12. September 2026", text)
    }

    @Test
    fun englishHeaderUsesEnglishMonthName() {
        val text = AppDateFormats(Locale.US)
            .longDate
            .format(LocalDate.of(2026, 9, 12))

        assertEquals("Saturday, September 12, 2026", text)
    }

    @Test
    fun timestampFollowsTheLocale() {
        val moment = LocalDateTime.of(2026, 9, 12, 18, 30)

        assertEquals(
            "12.09.2026, 18:30",
            AppDateFormats(Locale.GERMAN).dateTime.format(moment),
        )
        assertNotEquals(
            "12.09.2026, 18:30",
            AppDateFormats(Locale.US).dateTime.format(moment),
        )
    }

    @Test
    fun weekdaysAreLocalisedAndStartOnMonday() {
        val german = AppDateFormats(Locale.GERMAN).weekdayShort
        val english = AppDateFormats(Locale.US).weekdayShort

        assertEquals(7, german.size)
        assertEquals(7, english.size)
        // Monday first is a product decision (weekStartLocal), not a locale one.
        assertEquals("Mo", german.first())
        assertEquals("Mon", english.first())
    }

    /** The cache must not hand out formats built for a different locale. */
    @Test
    fun currentIsCachedPerLocale() {
        val german = AppDateFormats.current(Locale.GERMAN)
        assertSame(german, AppDateFormats.current(Locale.GERMAN))

        val english = AppDateFormats.current(Locale.US)
        assertNotEquals(german.longDate, english.longDate)
        assertSame(english, AppDateFormats.current(Locale.US))
    }

    @Test
    fun weekLabelIsLocalised() {
        val week = LocalDate.of(2026, 9, 7)

        assertNotEquals(
            AppDateFormats(Locale.GERMAN).weekMonthDate.format(week),
            AppDateFormats(Locale.US).weekMonthDate.format(week),
        )
    }
}
