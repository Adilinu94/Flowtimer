package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.RepCountPlausibility
import com.flowtimer.sensor.domain.SetAbortReason
import com.flowtimer.sensor.domain.SetDiagnostics
import com.flowtimer.sensor.domain.SetRecount
import com.flowtimer.sensor.domain.SetTrace
import com.flowtimer.sensor.domain.SignalQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class RepCounterPhase { IDLE, ARMED, COUNTING, STOPPED }
enum class CounterAvailability { NO_CHIP, NOT_STREAMING, NO_PROFILE, READY, ACTIVE, STOPPED, ABORTED }

data class CounterSetKey(val sessionToken: String, val setToken: String, val exerciseId: String)
data class RepResultKey(
    val set: CounterSetKey,
    val deviceId: String,
    val profileRevision: Int,
    val generation: Long,
)

data class RepCountResult(
    val key: RepResultKey,
    val countedReps: Int,
    val signalQuality: SignalQuality,
    val plausibility: RepCountPlausibility.Result? = null,
    val recount: SetRecount.Result? = null,
    val diagnostics: SetDiagnostics? = null,
    val trace: SetTrace? = null,
    val abortReason: SetAbortReason? = null,
) {
    val usable: Boolean get() = abortReason == null && countedReps > 0 &&
        signalQuality != SignalQuality.UNRELIABLE
}

/** Read-only BLE data; deliberately contains no timer controls. */
interface RepCounterView {
    val phase: StateFlow<RepCounterPhase>
    val countedReps: StateFlow<Int>
    val signalQuality: StateFlow<SignalQuality>
    val lastResult: StateFlow<RepCountResult?>
    val waveform: StateFlow<List<Float>>
    val availability: StateFlow<CounterAvailability>

    /**
     * Trace-free diagnostics of the last stopped set (plan §10.1). Survives
     * `consume()` so Settings can show it after the set was saved.
     */
    val lastDiagnostics: StateFlow<SetDiagnostics?>
}

/** All commands are bound to a phone-owned WORK set, including counter buttons. */
interface RepCounterCommands : RepCounterView {
    suspend fun start(key: CounterSetKey): Boolean
    suspend fun finish(key: CounterSetKey): RepCountResult?
    /** Stops only the counter; the phone-owned WORK boundary remains open. */
    suspend fun stopCounting(key: CounterSetKey): RepCountResult? = finish(key)
    fun abort(reason: SetAbortReason)
    fun abortSet(key: CounterSetKey, reason: SetAbortReason) = abort(reason)
    fun consume(key: RepResultKey): RepCountResult?

    /** Drops a stored trace without touching the retained result (discard path). */
    fun forgetTrace(key: RepResultKey) = Unit

    fun close()
}

object NoRepCounterView : RepCounterView {
    override val phase = MutableStateFlow(RepCounterPhase.IDLE).asStateFlow()
    override val countedReps = MutableStateFlow(0).asStateFlow()
    override val signalQuality = MutableStateFlow(SignalQuality.UNRELIABLE).asStateFlow()
    override val lastResult = MutableStateFlow<RepCountResult?>(null).asStateFlow()
    override val waveform = MutableStateFlow<List<Float>>(emptyList()).asStateFlow()
    override val availability = MutableStateFlow(CounterAvailability.NO_CHIP).asStateFlow()
    override val lastDiagnostics = MutableStateFlow<SetDiagnostics?>(null).asStateFlow()
}

enum class RepConfirmationOrigin { MANUAL_ENTRY, LIVE_ACCEPTED, RECOUNT_ACCEPTED, PLANNED_FALLBACK }
