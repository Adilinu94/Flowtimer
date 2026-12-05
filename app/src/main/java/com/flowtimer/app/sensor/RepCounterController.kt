package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** App-owned counting only. Phone/session semantics never flow back from BLE. */
class RepCounterController(
    private val sensorProvider: SensorProvider,
    private val profileFor: suspend (exerciseId: String, deviceId: String) -> CalibrationProfile?,
    private val clock: SensorClock,
    scope: CoroutineScope,
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val profiles: (String, String) -> Flow<CalibrationProfile?> = { _, _ -> emptyFlow() },
    /** Bounded learner hand-off (plan §8.5); share the app-scoped instance. */
    val traceStore: TraceStore = TraceStore(),
    /** Durable user opt-in (plan §4.10); default keeps unit tests chip-only. */
    private val counterEnabled: suspend () -> Boolean = { true },
    /** Debug-only raw-trace recorder (plan §10.2); release is a no-op. */
    private val traceRecorder: com.flowtimer.app.sensor.diag.SensorTraceRecorder? = null,
) : RepCounterCommands {
    private val owner = SupervisorJob(scope.coroutineContext[Job])
    private val scope = CoroutineScope(scope.coroutineContext + owner)
    private val coreOwner = SupervisorJob(owner)
    private val coreScope = CoroutineScope(scope.coroutineContext + coreOwner)
    private val mutex = Mutex()
    private val guard = Any()
    private var generation = 0L
    @Volatile private var bound: CounterSetKey? = null
    @Volatile private var activeKey: RepResultKey? = null
    private var loading: Deferred<CalibrationProfile?>? = null
    private var validating: Deferred<CalibrationProfile?>? = null
    private var bridges: Job? = null
    private var expiry: Job? = null
    private var buttons: Job? = null
    @Volatile private var workOpen = false
    private val buttonSequences = LinkedHashSet<Int>()
    private var closed = false

    private val core = ActiveSetController(
        scope = coreScope, samples = flow {
            sensorProvider.samples.collect { sample ->
                emit(sample)
                publishWaveform(sample)
            }
        },
        connectionState = sensorProvider.connectionState, health = sensorProvider.health,
        clock = clock, countdownSeconds = 0, workerDispatcher = workerDispatcher,
    )
    private val _phase = MutableStateFlow(RepCounterPhase.IDLE)
    override val phase = _phase.asStateFlow()
    private val _countedReps = MutableStateFlow(0)
    override val countedReps = _countedReps.asStateFlow()
    private val _signalQuality = MutableStateFlow(SignalQuality.UNRELIABLE)
    override val signalQuality = _signalQuality.asStateFlow()
    private val _lastResult = MutableStateFlow<RepCountResult?>(null)
    override val lastResult = _lastResult.asStateFlow()
    private val _waveform = MutableStateFlow<List<Float>>(emptyList())
    override val waveform = _waveform.asStateFlow()
    private val wave = FloatArray(200)
    private var waveSize = 0
    private var waveNext = 0
    private var lastWaveAt = Long.MIN_VALUE
    private val _availability = MutableStateFlow(CounterAvailability.NO_CHIP)
    override val availability = _availability.asStateFlow()
    private val _lastDiagnostics = MutableStateFlow<SetDiagnostics?>(null)
    override val lastDiagnostics = _lastDiagnostics.asStateFlow()

    override suspend fun start(key: CounterSetKey): Boolean = mutex.withLock {
        // Plan §4.10: feature switch off = completely absent (no panel, no
        // start, no BLE traffic). The UI gates rendering on the same pref.
        if (!counterEnabled()) {
            _availability.value = CounterAvailability.NO_CHIP
            return@withLock false
        }
        val gen = synchronized(guard) {
            if (closed || activeKey != null ||
                (bound == key && (!workOpen || _phase.value == RepCounterPhase.COUNTING))) return@withLock false
            if (bound != key) buttonSequences.clear()
            bound = key
            workOpen = true
            generation++
            expiry?.cancel()
            _lastResult.value = null
            _lastDiagnostics.value = null
            _countedReps.value = 0
            clearWaveform()
            generation
        }
        bridges?.cancelAndJoin()
        bridges = null
        // Join cancelled core workers before reusing its buffers/period seed.
        core.abort(SetAbortReason.CLEARED)
        coreOwner.children.toList().forEach { it.cancelAndJoin() }
        val device = sensorProvider.connectedDeviceId.value
        if (device == null) { _availability.value = CounterAvailability.NO_CHIP; return@withLock false }
        if (sensorProvider.connectionState.value != SensorConnectionState.STREAMING) {
            _availability.value = CounterAvailability.NOT_STREAMING
            return@withLock false
        }
        val lookup = synchronized(guard) {
            if (gen != generation || !workOpen || closed) return@withLock false
            scope.async(workerDispatcher) { profileFor(key.exerciseId, device) }.also { loading = it }
        }
        val profile = try { lookup.await() } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            return@withLock false
        } catch (e: Exception) {
            _availability.value = CounterAvailability.NO_PROFILE
            return@withLock false
        } finally {
            lookup.cancel()
            synchronized(guard) { if (loading === lookup) loading = null }
        }
        synchronized(guard) {
            if (gen != generation || closed || !workOpen || bound != key || sensorProvider.connectedDeviceId.value != device ||
                sensorProvider.connectionState.value != SensorConnectionState.STREAMING) return@withLock false
            if (profile == null || profile.exerciseId != key.exerciseId || profile.deviceId != device) {
                _availability.value = CounterAvailability.NO_PROFILE
                return@withLock false
            }
            val resultKey = RepResultKey(key, device, profile.revision, gen)
            activeKey = resultKey
            if (!core.start(key.exerciseId, device, profile)) {
                activeKey = null
                _availability.value = CounterAvailability.ABORTED
                return@withLock false
            }
            _availability.value = CounterAvailability.ACTIVE
            _phase.value = RepCounterPhase.COUNTING
            bridges = scope.launch {
                launch { core.phase.collect { p ->
                    if (p == ActiveSetPhase.IDLE && core.lastAbortReason != null) {
                        invalidate(resultKey, core.lastAbortReason!!)
                    }
                } }
                launch { core.countedReps.collect { count -> synchronized(guard) {
                    if (activeKey == resultKey && _phase.value == RepCounterPhase.COUNTING) _countedReps.value = count
                } } }
                launch { core.currentSignalQuality.collect { quality -> synchronized(guard) {
                    if (activeKey == resultKey && _phase.value == RepCounterPhase.COUNTING) _signalQuality.value = quality
                } } }
                launch { sensorProvider.connectedDeviceId.collect {
                    if (it != device) invalidate(resultKey, SetAbortReason.DISCONNECT)
                } }
                launch { profiles(key.exerciseId, device).catch {
                    invalidate(resultKey, SetAbortReason.CALIBRATION_CHANGED)
                }.collect {
                    if (it == null || it.revision != profile.revision || it.deviceId != device ||
                        it.exerciseId != key.exerciseId) invalidate(resultKey, SetAbortReason.CALIBRATION_CHANGED)
                } }
                launch {
                    delay(ActiveSetController.MAX_SET_DURATION_MS)
                    invalidate(resultKey, SetAbortReason.CLEARED)
                }
            }
            buttons?.cancel()
            buttons = scope.launch { sensorProvider.deviceEvents.collect { event ->
                val fresh = synchronized(guard) {
                    if (bound != key || !workOpen || event.id != DeviceEventId.COUNT_PRIMARY ||
                        !buttonSequences.add(event.seq)) false else {
                        if (buttonSequences.size > 32) buttonSequences.remove(buttonSequences.first())
                        true
                    }
                }
                if (fresh) scope.launch {
                    if (bound == key && workOpen) {
                        if (activeKey != null) stopCounting(key) else start(key)
                    }
                }
            } }
            true
        }
    }

    override suspend fun finish(key: CounterSetKey): RepCountResult? {
        synchronized(guard) {
            if (bound == key) {
                workOpen = false
                buttons?.cancel(); buttons = null
                if (activeKey == null) { generation++; loading?.cancel() }
            }
        }
        return stopCounting(key)
    }

    override suspend fun stopCounting(key: CounterSetKey): RepCountResult? {
        synchronized(guard) {
            // End a pending lookup NOW; a late profile must never start counting
            // after the phone already completed physical work.
            if (bound == key && activeKey == null && loading != null) {
                generation++
                loading?.cancel()
            }
        }
        return mutex.withLock {
        _lastResult.value?.takeIf { it.key.set == key }?.let { retained ->
            if (retained.abortReason != null) return@withLock retained
            val validation = synchronized(guard) {
                if (_lastResult.value !== retained) return@withLock null
                scope.async(workerDispatcher) { profileFor(key.exerciseId, retained.key.deviceId) }.also { validating = it }
            }
            val profile = try { validation.await() } catch (e: CancellationException) {
                currentCoroutineContext().ensureActive()
                return@withLock _lastResult.value?.takeIf { it.key.set == key }
            } catch (e: Exception) { null } finally {
                validation.cancel()
                synchronized(guard) { if (validating === validation) validating = null }
            }
            synchronized(guard) {
                if (_lastResult.value !== retained) return@withLock _lastResult.value?.takeIf { it.key.set == key }
                val reason = when {
                    profile?.revision != retained.key.profileRevision || profile.exerciseId != key.exerciseId ||
                        profile.deviceId != retained.key.deviceId -> SetAbortReason.CALIBRATION_CHANGED
                    sensorProvider.connectedDeviceId.value != retained.key.deviceId ||
                        sensorProvider.connectionState.value != SensorConnectionState.STREAMING -> SetAbortReason.DISCONNECT
                    else -> null
                }
                if (reason != null) {
                    _lastResult.value = RepCountResult(retained.key, 0, SignalQuality.UNRELIABLE, abortReason = reason)
                    _countedReps.value = 0
                    _availability.value = CounterAvailability.ABORTED
                }
                return@withLock _lastResult.value
            }
        }
        val identity = synchronized(guard) { activeKey?.takeIf { it.set == key } } ?: return@withLock null
        synchronized(guard) {
            if (activeKey == identity) _phase.value = RepCounterPhase.STOPPED
        }
        bridges?.cancelAndJoin()
        bridges = null
        clearWaveform()
        try {
            val count = core.stop()
            core.lastAbortReason?.let {
                invalidate(identity, it)
                return@withLock _lastResult.value?.takeIf { result -> result.key.set == key }
            }
            // finishAndTakeTrace clears the core: copy ALL result fields first.
            val result = RepCountResult(identity, count, core.currentSignalQuality.value,
                core.lastPlausibility.value, core.lastRecount.value, core.lastDiagnostics.value)
            val trace = core.finishAndTakeTrace()
            val validation = synchronized(guard) {
                if (activeKey != identity) return@withLock null
                scope.async(workerDispatcher) { profileFor(key.exerciseId, identity.deviceId) }.also { validating = it }
            }
            val currentProfile = try { validation.await() } catch (e: CancellationException) {
                currentCoroutineContext().ensureActive()
                return@withLock _lastResult.value?.takeIf { it.key.set == key }
            } finally {
                validation.cancel()
                synchronized(guard) { if (validating === validation) validating = null }
            }
            synchronized(guard) {
                if (activeKey != identity || generation != identity.generation) return@withLock _lastResult.value?.takeIf { it.key.set == key }
                // Recheck device/profile after asynchronous recount, not just before it.
                if (currentProfile?.revision != identity.profileRevision ||
                    currentProfile.exerciseId != key.exerciseId || currentProfile.deviceId != identity.deviceId) {
                    invalidate(identity, SetAbortReason.CALIBRATION_CHANGED)
                    return@withLock _lastResult.value
                }
                if (sensorProvider.connectedDeviceId.value != identity.deviceId ||
                    sensorProvider.connectionState.value != SensorConnectionState.STREAMING) {
                    invalidate(identity, SetAbortReason.DISCONNECT)
                    return@withLock _lastResult.value
                }
                activeKey = null
                _lastResult.value = result.copy(trace = trace)
                _lastDiagnostics.value = result.diagnostics
                // Learner hand-off (plan §8.5): the trace lives in the store
                // until the learner takes it — consume() must not clear it.
                trace?.let {
                    traceStore.put(identity, it)
                    traceRecorder?.recordSet(result.copy(trace = it))
                }
                _countedReps.value = count
                _phase.value = RepCounterPhase.STOPPED
                _availability.value = CounterAvailability.STOPPED
                expireResult(identity)
                _lastResult.value
            }
        } catch (e: CancellationException) {
            invalidate(identity, SetAbortReason.CLEARED)
            throw e
        } catch (e: Exception) {
            invalidate(identity, SetAbortReason.CLEARED)
            _lastResult.value?.takeIf { it.key.set == key }
        }
        }
    }

    private fun expireResult(key: RepResultKey) {
        expiry?.cancel()
        expiry = scope.launch {
            delay(RESULT_RETENTION_MS)
            synchronized(guard) {
                traceStore.remove(key)
                if (_lastResult.value?.key == key) {
                    // Retain only a trace-free unusable identity for an awaiting
                    // session; never let an expired trace feed learning.
                    _lastResult.value = RepCountResult(key, 0, SignalQuality.UNRELIABLE,
                        abortReason = SetAbortReason.CLEARED)
                }
            }
        }
    }

    private fun publishWaveform(sample: SensorSample) = synchronized(guard) {
        if (activeKey == null || _phase.value != RepCounterPhase.COUNTING) return@synchronized
        val magnitude = kotlin.math.sqrt(sample.ax * sample.ax + sample.ay * sample.ay + sample.az * sample.az).toFloat()
        if (!magnitude.isFinite()) return@synchronized
        wave[waveNext] = magnitude
        waveNext = (waveNext + 1) % wave.size
        waveSize = (waveSize + 1).coerceAtMost(wave.size)
        val now = clock.elapsedRealtimeMs()
        if (lastWaveAt == Long.MIN_VALUE || now - lastWaveAt >= 33) {
            _waveform.value = List(waveSize) { i -> wave[(waveNext - waveSize + i + wave.size) % wave.size] }
            lastWaveAt = now
        }
    }

    private fun clearWaveform() = synchronized(guard) {
        waveSize = 0; waveNext = 0; lastWaveAt = Long.MIN_VALUE
        _waveform.value = emptyList()
    }

    private fun invalidate(key: RepResultKey, reason: SetAbortReason) = synchronized(guard) {
        if (activeKey != key) return@synchronized
        generation++
        validating?.cancel()
        activeKey = null
        core.abort(reason)
        bridges?.cancel()
        buttons?.cancel()
        clearWaveform()
        traceStore.remove(key)
        _lastResult.value = RepCountResult(key, 0, SignalQuality.UNRELIABLE, abortReason = reason)
        _countedReps.value = 0
        _phase.value = RepCounterPhase.STOPPED
        _availability.value = CounterAvailability.ABORTED
        expireResult(key)
    }

    override fun abort(reason: SetAbortReason) = synchronized(guard) {
        generation++
        loading?.cancel()
        validating?.cancel()
        expiry?.cancel()
        buttons?.cancel()
        bridges?.cancel()
        core.abort(reason)
        activeKey = null
        bound = null
        workOpen = false
        clearWaveform()
        traceStore.clear()
        _lastResult.value = null
        _lastDiagnostics.value = null
        _countedReps.value = 0
        _signalQuality.value = SignalQuality.UNRELIABLE
        _phase.value = RepCounterPhase.IDLE
        _availability.value = CounterAvailability.ABORTED
    }

    override fun consume(key: RepResultKey): RepCountResult? = synchronized(guard) {
        val result = _lastResult.value?.takeIf { it.key == key } ?: return@synchronized null
        _lastResult.value = null
        expiry?.cancel()
        bound = null
        workOpen = false
        buttons?.cancel()
        _phase.value = RepCounterPhase.IDLE
        result
    }

    override fun abortSet(key: CounterSetKey, reason: SetAbortReason) = synchronized(guard) {
        if (bound == key) abort(reason)
    }

    override fun forgetTrace(key: RepResultKey) {
        traceStore.remove(key)
    }

    override fun close() {
        synchronized(guard) { closed = true }
        abort(SetAbortReason.CLEARED)
        owner.cancel() // never cancel the injected application scope
    }

    companion object { const val RESULT_RETENTION_MS = 15 * 60 * 1_000L }
}
