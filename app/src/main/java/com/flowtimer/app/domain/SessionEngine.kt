package com.flowtimer.app.domain

/**
 * Pure work/rest session state machine, adapted from GetFitPro (proto
 * L836-893) for Flowtimer v2 (Phase 11):
 *
 *  * no bodyweight branch — the library is weighted-only (Bauplan §2.5)
 *  * no own clock — the rest countdown stays Flowtimer's TimerEngine
 *    (wall-exact, overtime, notification); this engine only models
 *    WHICH set/exercise is running, weight/reps and PR detection
 *  * all transitions are pure functions on an immutable SessionState —
 *    no Android, fully unit-tested
 */

/** One exercise inside a guided session. */
data class SessionItem(
    val id: String,
    val name: String,
    val muscle: String,
    val sets: Int,
    val reps: String,
    val suggestW: Double,
)

/** A logged set (session log; the DB row adds rest-timing fields). */
data class LoggedSetFull(val id: String, val name: String, val weightKg: Double, val reps: Int)

data class PrItem(val id: String, val name: String, val value: String)

enum class Phase { WORK, REST, DONE }

data class SessionState(
    val items: List<SessionItem>,
    val idx: Int = 0,
    val setNum: Int = 1,
    val phase: Phase = Phase.WORK,
    val restTotal: Int = 60,
    val completedSets: Int = 0,
    val totalSets: Int = 0,
    val log: List<LoggedSetFull> = emptyList(),
    val newPRs: List<PrItem> = emptyList(),
    val volumeKg: Double = 0.0,
    val preBest: Map<String, Pair<Double, Int>> = emptyMap(),
    val curW: Double = 0.0,
    val curR: Int = 10,
) {
    val current: SessionItem get() = items[idx]
}

/** Initial rep target from a rep string ("8" -> 8, "45" -> 45, else 10). */
fun initReps(reps: String): Int = reps.takeWhile { it.isDigit() }.toIntOrNull() ?: 10

/** Build the initial state. preBest maps exerciseId -> (bestWeightKg, bestReps). */
fun startSession(items: List<SessionItem>, restDefault: Int, preBest: Map<String, Pair<Double, Int>>): SessionState {
    val first = items.first()
    return SessionState(
        items = items,
        restTotal = restDefault,
        totalSets = items.sumOf { it.sets },
        preBest = preBest,
        curW = first.suggestW,
        curR = initReps(first.reps),
    )
}

/** Log the current set, detect PRs, then move to rest (or finish). */
data class DoneResult(val state: SessionState, val pr: Boolean)

fun doneSet(s: SessionState): DoneResult {
    val it = s.items[s.idx]
    val w = s.curW
    val reps = s.curR
    val log = s.log + LoggedSetFull(it.id, it.name, w, reps)
    val completedSets = minOf(s.totalSets, s.completedSets + 1)
    // Volume goes through the core's milli-kg integer arithmetic: `w * reps`
    // in Double accumulated rounding errors across a session, and the same
    // formula existed in three places with three different results.
    val volume = addVolumeKg(s.volumeKg, w, reps)
    val pb = s.preBest[it.id] ?: (0.0 to 0)
    var pr = false
    var preBest = s.preBest
    if (w > pb.first) {
        pr = true
        preBest = preBest + (it.id to (w to reps))
    }
    val newPRs = if (pr) {
        s.newPRs.filterNot { p -> p.id == it.id } +
            PrItem(it.id, it.name, "${fmtW(w)} kg × $reps")
    } else {
        s.newPRs
    }
    val lastSet = s.setNum >= it.sets
    val lastEx = s.idx >= s.items.size - 1
    val next = if (lastSet && lastEx) {
        s.copy(log = log, completedSets = completedSets, volumeKg = volume, preBest = preBest, newPRs = newPRs, phase = Phase.DONE)
    } else {
        s.copy(log = log, completedSets = completedSets, volumeKg = volume, preBest = preBest, newPRs = newPRs, phase = Phase.REST)
    }
    return DoneResult(next, pr)
}

/** After DONE: add one more set to the last exercise and resume WORK (summary "add set"). */
fun addSet(s: SessionState): SessionState {
    if (s.phase != Phase.DONE) return s
    val it = s.items[s.idx]
    val items = s.items.toMutableList().also { list -> list[s.idx] = it.copy(sets = it.sets + 1) }
    val lastLog = s.log.lastOrNull { l -> l.id == it.id }
    return s.copy(
        items = items,
        totalSets = s.totalSets + 1,
        setNum = s.setNum + 1,
        phase = Phase.WORK,
        curW = lastLog?.weightKg ?: s.curW,
        curR = lastLog?.reps ?: s.curR,
    )
}

/** Rest finished (or skipped): advance to the next set/exercise and re-enter work. */
fun advanceFromRest(s: SessionState): SessionState {
    val it = s.items[s.idx]
    var idx = s.idx
    var setNum = s.setNum
    var curW = s.curW
    var curR = s.curR
    if (s.setNum < it.sets) {
        setNum += 1
    } else {
        idx += 1
        setNum = 1
        val ni = s.items[idx]
        curW = ni.suggestW
        curR = initReps(ni.reps)
    }
    return s.copy(idx = idx, setNum = setNum, curW = curW, curR = curR, phase = Phase.WORK)
}

/** Weight stepper — kg only, 2.5 kg increments (Bauplan §2.6, §6.3). */
fun adjustW(s: SessionState, dir: Int): SessionState {
    val v = (s.curW + dir * 2.5).coerceAtLeast(0.0)
    return s.copy(curW = Math.round(v * 100) / 100.0)
}

/** Rep stepper — ±1 (Bauplan §6.3). */
fun adjustR(s: SessionState, dir: Int): SessionState =
    s.copy(curR = (s.curR + dir).coerceAtLeast(1))

/** Rest preset while resting (60/120/180/280 stay in the session screen). */
fun setRest(s: SessionState, seconds: Int): SessionState =
    if (s.phase == Phase.REST) s.copy(restTotal = seconds.coerceAtLeast(5)) else s

/** Live PR-pace indicator for the current set. */
fun prPace(s: SessionState): Boolean {
    val pb = s.preBest[s.items[s.idx].id] ?: (0.0 to 0)
    return s.curW > pb.first && s.curW > 0
}

/**
 * Smart progression (UX-Prinzip 6): all prescribed sets hit at the same
 * weight → suggest +2.5 kg next time; otherwise repeat the last weight.
 */
fun suggestNextWeight(s: SessionState): Double {
    val sets = s.log.filter { it.id == s.current.id }
    if (sets.isEmpty()) return s.curW
    return if (sets.size >= s.current.sets) s.curW + 2.5 else s.curW
}
