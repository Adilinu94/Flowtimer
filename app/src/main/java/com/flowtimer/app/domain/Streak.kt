package com.flowtimer.app.domain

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
 */
fun streakCount(sessionDates: List<Long>, now: Long, zone: ZoneId = ZoneOffset.UTC): Int =
    coreStreakCount(sessionDates, now, zone, maxGapDays = 0)
