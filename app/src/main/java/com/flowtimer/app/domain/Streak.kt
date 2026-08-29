package com.flowtimer.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import com.training.core.streakCount as coreStreakCount

const val DAY_MS = 86_400_000L

/**
 * Consecutive calendar days (back from today) with at least one session
 * (proto streakCount, L780). Today is optional: if there's no session
 * today, counting starts from yesterday.
 *
 * Adapter auf `training-core` (design.md Abschnitt 2): Der Kern bekommt
 * die Tagesgrenze als [ZoneId] statt als Funktion. `maxGapDays = 0` ist
 * genau Flowtimers Verhalten — Fusion uebergibt dort 2 (E4b).
 *
 * [zone] steuert die Tagesgrenze. Tests nutzen den UTC-Default fuer
 * Determinismus; die App uebergibt die Geraetezone, damit Streaks der
 * lokalen Mitternacht folgen (konsistent mit der Wochenaggregation).
 *
 * Dies ist die EINE Streak-Definition der App. Das Dashboard hatte eine
 * zweite mit anderen Regeln (nur Sessions mit >= 2 Saetzen, heute
 * verpflichtend) — Home und Fortschritt zeigten damit systematisch
 * verschiedene Zahlen fuer denselben Nutzer.
 */
fun streakCount(sessionDates: List<Long>, now: Long, zone: ZoneId = ZoneOffset.UTC): Int =
    coreStreakCount(sessionDates, now, zone, maxGapDays = 0)

/**
 * Die laengste je erreichte Serie aufeinanderfolgender Trainingstage.
 * Nutzt denselben Begriff von "Trainingstag" wie [streakCount], damit
 * aktuelle und beste Serie vergleichbar bleiben.
 */
fun bestStreakCount(sessionDates: List<Long>, zone: ZoneId = ZoneOffset.UTC): Int {
    if (sessionDates.isEmpty()) return 0
    val days: List<LocalDate> = sessionDates
        .map { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
        .distinct()
        .sorted()

    var best = 0
    var run = 0
    var previous: LocalDate? = null
    for (day in days) {
        run = if (previous != null && day == previous.plusDays(1)) run + 1 else 1
        if (run > best) best = run
        previous = day
    }
    return best
}
