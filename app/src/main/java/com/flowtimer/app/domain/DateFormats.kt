package com.flowtimer.app.domain

import java.time.DayOfWeek
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

/**
 * The app's date formats, all built from **one** locale (V4 §2.4).
 *
 * Before this, four UI files each declared their own formatter: Home and the
 * week bars pinned `Locale.GERMAN` while History and Session detail used the
 * implicit system locale. On a German device that produced two date styles
 * side by side ("Freitag, 12. September" next to "Fri, 12 Sep"), and on any
 * other device the German ones simply came out German. A pattern like
 * `"EEEE, d. MMMM"` is also German-shaped (the ordinal dot), so translating it
 * was never going to be a matter of swapping the locale.
 *
 * Format selection therefore goes through [FormatStyle], which every locale
 * defines sensibly, instead of a hand-written pattern.
 *
 * Kept in the domain layer on purpose: it is pure, unit-testable, and it keeps
 * `java.time` out of the composables' static initialisers (a static field
 * holding a locale freezes whatever locale was active at class-load time).
 */
class AppDateFormats(val locale: Locale) {

    /**
     * Screen header with weekday and full date:
     * `Freitag, 12. September 2026` / `Friday, September 12, 2026`.
     *
     * Note the explicit `withLocale`: `ofLocalizedDate(style)` answers with the
     * *default* format locale, not the one asked for, so without it every
     * locale would produce German output on a German device.
     */
    val longDate: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale)

    /**
     * Timestamped rows in the list and detail screens:
     * `12.09.2026, 18:30` / `Sep 12, 2026, 6:30 PM`.
     */
    val dateTime: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)

    /** Date without a time, for the PR list and target rows: `12.09.2026`. */
    val shortDate: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale)

    /**
     * Month headline for the grouped history list: `September 2026` /
     * `September 2026`. Built from the locale's month names, so the grouping
     * header is translated even though it is generated in a view model.
     */
    val monthYear: DateTimeFormatter =
        DateTimeFormatter.ofPattern("LLLL yyyy", locale)

    /**
     * The week-start label in the bar chart's accessibility description:
     * `12.09.26` / `9/12/26`. It is never drawn on the canvas (only the session
     * count is), so the compact localized form fits without a hand-written
     * pattern — the one it replaced was hard-coded German (`d.M.`).
     */
    val weekMonthDate: DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(FormatStyle.SHORT).withLocale(locale)

    /**
     * Weekday abbreviations, Monday-first (`Mo Di Mi…` / `Mon Tue Wed…`),
     * for the week strip. Derived from the locale rather than a literal list;
     * the trailing dot German CLDR appends would make the 36 dp circles read
     * as an abbreviation of an abbreviation, so it is dropped.
     */
    val weekdayShort: List<String> = DayOfWeek.entries.map { day ->
        day.getDisplayName(TextStyle.SHORT, locale).removeSuffix(".")
    }

    companion object {
        /**
         * Formats for the locale the resources are currently resolving to.
         * Cached per locale so [ofLocalizedDate] is not rebuilt on every
         * recomposition of a list.
         */
        @Volatile
        private var cached: Pair<Locale, AppDateFormats>? = null

        fun current(locale: Locale = Locale.getDefault()): AppDateFormats {
            cached?.let { (cachedLocale, formats) ->
                if (cachedLocale == locale) return formats
            }
            return AppDateFormats(locale).also { cached = locale to it }
        }
    }
}
