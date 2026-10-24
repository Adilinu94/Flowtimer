package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.ActiveSetController
import com.flowtimer.sensor.domain.ActiveSetPhase
import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.SensorClock
import com.flowtimer.sensor.domain.SensorConnectionState
import com.flowtimer.sensor.domain.SensorProvider
import com.flowtimer.sensor.domain.SensorSample
import com.flowtimer.sensor.domain.SetAbortReason
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * App-scopiger Zähler-Controller — Gegenstück zu Fusion TrainViewModel (B-19).
 *
 * Flowtimer trennt SessionController (Satz-Semantik) und diesen Controller
 * (Sensor-Zählung). Der Zähler lebt im App-Scope und überlebt das Verlassen
 * der Bühne, genau wie der Vordergrunddienst.
 *
 * Einziger Berührungspunkt der beiden Pfade (TF-2): SessionController fragt
 * beim Loggen nach [takeResult] und übernimmt die Zahl als Vorschlag.
 */
class RepCounterController(
    private val sensorProvider: SensorProvider,
    private val profileFor: suspend (exerciseId: String, deviceId: String) -> CalibrationProfile?,
    private val clock: SensorClock,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private var active: ActiveSetController? = null
    private var currentExerciseId: String? = null
    private var currentDeviceId: String? = null

    private val _phase = MutableStateFlow(ActiveSetPhase.IDLE)
    val phase: StateFlow<ActiveSetPhase> = _phase.asStateFlow()

    private val _countedReps = MutableStateFlow(0)
    val countedReps: StateFlow<Int> = _countedReps.asStateFlow()

    // Letztes Ergebnis nach Stop — wird beim nächsten Start gelöscht.
    private var lastCounter: ActiveSetController? = null

    /**
     * Wird beim Beginn eines Satzes (Set-Grenze: Ablegen) aufgerufen.
     * No-op wenn bereits ein Set läuft oder kein Profil vorhanden ist.
     */
    suspend fun onSetStarted(exerciseId: String) {
        if (_phase.value != ActiveSetPhase.IDLE) return
        val deviceId = sensorProvider.connectedDeviceId.value ?: return
        if (sensorProvider.connectionState.value != SensorConnectionState.STREAMING) return
        val profile = profileFor(exerciseId, deviceId) ?: return

        val controller = ActiveSetController(
            scope = scope,
            samples = sensorProvider.samples,
            connectionState = sensorProvider.connectionState,
            health = sensorProvider.health,
            clock = clock,
            workerDispatcher = workerDispatcher,
        )
        active = controller
        currentExerciseId = exerciseId
        currentDeviceId = deviceId
        lastCounter = null

        // Spiegle Zustand nach außen
        scope.launch {
            controller.phase.collect { _phase.value = it }
        }
        scope.launch {
            controller.countedReps.collect { _countedReps.value = it }
        }

        controller.start(exerciseId = exerciseId, deviceId = deviceId, profile = profile)
    }

    /**
     * Wird beim Ende eines Satzes (Aufheben) aufgerufen. Liefert das Ergebnis
     * oder null, wenn kein Satz lief.
     */
    suspend fun onSetFinished(): RepCountResult? {
        val controller = active ?: return null
        active = null
        currentExerciseId = null
        currentDeviceId = null
        val counted = controller.stop()
        val plausibility = controller.lastPlausibility.value
        val recount = controller.lastRecount.value
        val diagnostics = controller.lastDiagnostics.value
        lastCounter = controller
        _phase.value = ActiveSetPhase.IDLE
        // countedReps bleibt auf dem gestoppten Stand bis zum nächsten Start
        return RepCountResult(
            countedReps = counted,
            plausibility = plausibility,
            recount = recount,
            diagnostics = diagnostics,
        )
    }

    fun abort(reason: SetAbortReason) {
        active?.abort(reason)
        active = null
        currentExerciseId = null
        currentDeviceId = null
        lastCounter = null
        _phase.value = ActiveSetPhase.IDLE
        _countedReps.value = 0
    }

    fun close() {
        active?.close()
        active = null
        lastCounter = null
        _phase.value = ActiveSetPhase.IDLE
        _countedReps.value = 0
    }
}

data class RepCountResult(
    val countedReps: Int,
    val plausibility: com.flowtimer.sensor.domain.RepCountPlausibility.Result?,
    val recount: com.flowtimer.sensor.domain.SetRecount.Result?,
    val diagnostics: com.flowtimer.sensor.domain.SetDiagnostics?,
)
