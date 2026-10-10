package com.flowtimer.app.domain

import com.training.core.SessionSummary
import com.training.core.weekAggregate
import java.time.ZoneId
import com.training.core.weekStart as coreWeekStart

/**
 * Wochenaggregation liegt im Kern (`training-core`, design.md Abschnitt
 * 2): [WeekResult] ist dessen Typ, hier stehen nur noch die Adapter auf
 * Flowtimers [SessionRecord] und die lokale Zeitzone.
 *
 * Feldnamen des Kerns: `dayVolumeKg` / `totalVolumeKg`.
 */
typealias WeekResult = com.training.core.WeekResult

/**
 * Bucket sessions into the 7 days of the current week from weekStartMs
 * (proto L921-925). Index 0 = the day at weekStartMs. Only sessions
 * on/after weekStartMs count. Die Tag-Zuordnung laeuft im Kern
 * kalendarisch (DST-sicher) statt ueber eine Millisekunden-Differenz.
 */
fun weekAgg(
    sessions: List<SessionRecord>,
    weekStartMs: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): WeekResult =
    weekAggregate(
        sessions.map { SessionSummary(it.dateMs, it.durationSec, it.volumeKg) },
        weekStartMs,
        zone,
    )

/**
 * Monday-00:00 (local) of the current week (proto weekStart, L778).
 *
 * [zone] defaults to the device zone; pass the *same* zone as the following
 * weekAgg() call, otherwise the two can disagree about which calendar day a
 * session belongs to (e.g. when a screen derives everything for UTC in a test).
 */
fun weekStartLocal(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
    coreWeekStart(now, zone)

/** A completed workout session (history record, mirrors sessions). */
data class SessionRecord(
    val id: String,
    val dateMs: Long,
    val name: String,
    val durationSec: Int,
    val totalSets: Int,
    val volumeKg: Double,
    val prs: Int,
)
