package com.flowtimer.app.sensor

/**
 * How trustworthy a confirmed rep count is as LEARNING truth (plan §8.2).
 * In-process metadata of the learning payload only — never persisted as
 * training truth (the persisted column stays [RepSource]).
 *
 * The decisive question is timing, not numerical equality: was the number
 * entered before the user could see a machine value (blind), or after?
 * Because the WORK panel shows the live count, edits during a counted set
 * are assisted by definition in V1.
 */
enum class TruthQuality {
    /** Entered without seeing a machine value (wizard truth, blind manual). */
    BLIND_MANUAL,

    /** Adjusted after seeing the live count or a machine proposal. */
    ASSISTED_CORRECTION,

    /** Machine proposal accepted unchanged — provenance, never truth. */
    MACHINE_ACCEPTED,

    /** Planned reps used because the counter was unusable — never truth. */
    PLANNED_FALLBACK,
}

/** Derives truth quality for legacy payloads that were built without a tracker. */
fun deriveTruthQuality(
    source: RepSource,
    origin: RepConfirmationOrigin,
    independentlyConfirmed: Boolean,
): TruthQuality =
    when (origin) {
        RepConfirmationOrigin.PLANNED_FALLBACK -> TruthQuality.PLANNED_FALLBACK
        RepConfirmationOrigin.LIVE_ACCEPTED,
        RepConfirmationOrigin.RECOUNT_ACCEPTED,
        -> TruthQuality.MACHINE_ACCEPTED

        RepConfirmationOrigin.MANUAL_ENTRY ->
            if (independentlyConfirmed) TruthQuality.BLIND_MANUAL else TruthQuality.ASSISTED_CORRECTION
    }
