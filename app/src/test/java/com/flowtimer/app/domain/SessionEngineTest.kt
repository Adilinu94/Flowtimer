package com.flowtimer.app.domain

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class SessionEngineTest {

    private fun items() = listOf(
        SessionItem("bench", "Bench Press", "Chest", sets = 2, reps = "8", suggestW = 60.0),
        SessionItem("curl", "Barbell Curl", "Arms", sets = 1, reps = "12", suggestW = 30.0),
    )

    private fun start() = startSession(items(), restDefault = 60, preBest = mapOf("bench" to (80.0 to 5), "curl" to (25.0 to 10)))

    @Test fun start_sets_first_item_weight_and_reps() {
        val s = start()
        assertThat(s.curW).isEqualTo(60.0)
        assertThat(s.curR).isEqualTo(8)
        assertThat(s.totalSets).isEqualTo(3)
        assertThat(s.phase).isEqualTo(Phase.WORK)
    }

    @Test fun done_nonlast_goes_to_rest_and_logs() {
        val r = doneSet(start())
        assertThat(r.state.phase).isEqualTo(Phase.REST)
        assertThat(r.state.log).hasSize(1)
        assertThat(r.state.completedSets).isEqualTo(1)
        assertThat(r.state.volumeKg).isEqualTo(60.0 * 8)
    }

    @Test fun pr_when_above_prebest() {
        val r = doneSet(start().copy(curW = 90.0)) // > preBest 80
        assertThat(r.pr).isTrue()
        assertThat(r.state.newPRs.map { it.id }).contains("bench")
        // The domain carries the numbers now; the stage formats them (V4 §2.4).
        assertThat(r.state.newPRs.first().weightKg).isEqualTo(90.0)
        assertThat(r.state.newPRs.first().reps).isEqualTo(8)
    }

    @Test fun no_pr_when_below_prebest() {
        val r = doneSet(start().copy(curW = 60.0)) // < 80
        assertThat(r.pr).isFalse()
    }

    @Test fun last_set_of_last_exercise_finishes() {
        var s = doneSet(start()).state          // bench set1 -> rest
        s = advanceFromRest(s)                  // bench set2 (work)
        s = doneSet(s).state                    // bench set2 -> rest
        s = advanceFromRest(s)                  // curl set1 (work)
        assertThat(s.current.id).isEqualTo("curl")
        val r = doneSet(s)
        assertThat(r.state.phase).isEqualTo(Phase.DONE)
        assertThat(r.state.volumeKg).isEqualTo(60.0 * 8 * 2 + 30.0 * 12)
    }

    @Test fun advance_moves_set_then_exercise() {
        val s0 = start()
        val afterSet1 = advanceFromRest(doneSet(s0).state)
        assertThat(afterSet1.setNum).isEqualTo(2)
        val afterSet2 = advanceFromRest(doneSet(afterSet1).state)
        assertThat(afterSet2.idx).isEqualTo(1)
        assertThat(afterSet2.setNum).isEqualTo(1)
        assertThat(afterSet2.curW).isEqualTo(30.0)
        assertThat(afterSet2.curR).isEqualTo(12) // curl initReps
    }

    @Test fun weight_and_rep_steps_are_kg_25() {
        assertThat(adjustW(start(), 1).curW).isEqualTo(62.5)
        assertThat(adjustW(start(), -1).curW).isEqualTo(57.5)
        assertThat(adjustW(start().copy(curW = 1.0), -1).curW).isEqualTo(0.0) // floor
        assertThat(adjustR(start(), -1).curR).isEqualTo(7)
        assertThat(adjustR(start().copy(curR = 1), -1).curR).isEqualTo(1) // floor
    }

    @Test fun set_rest_only_while_resting() {
        val resting = doneSet(start()).state
        assertThat(setRest(resting, 120).restTotal).isEqualTo(120)
        assertThat(setRest(resting, 2).restTotal).isEqualTo(5) // clamp
        assertThat(setRest(start(), 120).restTotal).isEqualTo(60) // WORK ignores
    }

    @Test fun pr_pace_tracks_current_weight() {
        assertThat(prPace(start().copy(curW = 81.0))).isTrue()
        assertThat(prPace(start())).isFalse() // 60 < 80
        assertThat(prPace(start().copy(curW = 0.0))).isFalse()
    }

    // Removed in V4 §2.3 together with `suggestNextWeight`: the function was
    // unreachable from the UI and, as written, could only ever return curW + 2.5
    // after the current exercise's LAST set — so there was nothing to wire up.
    // A real cross-session progression reads the recorded history and belongs in
    // the backlog, not here.

    /** The existing progression behaviour that IS reachable: the prefill. */
    @Test fun start_prefills_weight_and_reps_from_the_last_log() {
        val first = SessionState(items = items(), curW = 60.0, curR = 10)
        assertThat(first.current.id).isEqualTo("bench")
        assertThat(adjustW(first, 1).curW).isEqualTo(62.5)
        assertThat(adjustR(first, -1).curR).isEqualTo(9)
    }

    @Test fun add_set_after_done_resumes_work_on_last_exercise() {
        var s = start()
        s = advanceFromRest(doneSet(s).state)  // bench set2
        s = advanceFromRest(doneSet(s).state)  // curl set1
        s = doneSet(s).state                    // curl set1 done -> DONE
        assertThat(s.phase).isEqualTo(Phase.DONE)

        val s2 = addSet(s)
        assertThat(s2.phase).isEqualTo(Phase.WORK)
        assertThat(s2.current.id).isEqualTo("curl")
        assertThat(s2.current.sets).isEqualTo(2)
        assertThat(s2.setNum).isEqualTo(2)
        assertThat(s2.totalSets).isEqualTo(4)
        assertThat(s2.curW).isEqualTo(30.0) // prefilled from last curl log
        assertThat(s2.curR).isEqualTo(12)
    }

    @Test fun add_set_is_noop_when_not_done() {
        val s = start()
        assertThat(addSet(s)).isSameInstanceAs(s)
    }
}
