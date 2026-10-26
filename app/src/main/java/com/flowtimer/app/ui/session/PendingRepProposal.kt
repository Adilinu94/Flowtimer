package com.flowtimer.app.ui.session

import com.flowtimer.app.data.recording.TriggerSource
import com.flowtimer.app.domain.RestSnapshot
import com.flowtimer.app.sensor.*

/** Physical boundary frozen BEFORE stop/recount. Not a training-core phase or a log. */
data class PendingRepProposal(
    val set: CounterSetKey,
    val exerciseName: String,
    val weightKg: Double,
    val plannedReps: Int,
    val confirmedReps: Int,
    val timing: RestSnapshot,
    val trigger: TriggerSource,
    val completedAt: Long,
    val finalSet: Boolean,
    val result: RepCountResult? = null,
    val ready: Boolean = false,
    val origin: RepConfirmationOrigin = RepConfirmationOrigin.PLANNED_FALLBACK,
    val userEdited: Boolean = false,
    val advanceDeferred: Boolean = false,
)
