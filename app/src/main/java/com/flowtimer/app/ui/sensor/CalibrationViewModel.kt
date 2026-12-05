package com.flowtimer.app.ui.sensor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.ProfileStatus
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.RepSignalKind
import com.flowtimer.sensor.domain.SampleRateEstimator
import com.flowtimer.sensor.domain.SensorConnectionState
import com.flowtimer.sensor.domain.SensorFailure
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.SensorSample
import com.flowtimer.sensor.domain.calibration.CalibrationController
import com.flowtimer.sensor.domain.calibration.CalibrationFailure
import com.flowtimer.sensor.domain.calibration.ChosenSignal
import com.flowtimer.sensor.domain.calibration.GuidedCalibrationResult
import com.flowtimer.sensor.domain.calibration.RestGateSnapshot
import com.flowtimer.sensor.domain.getOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.math.sqrt

enum class CalibrationSaveError { STALE, FAILED }

data class CalibrationUiState(
    val stage: CalibrationController.Stage = CalibrationController.Stage.REST,
    val streaming: Boolean = false,
    val deviceId: String? = null,
    val restGate: RestGateSnapshot? = null,
    val liveRepEstimate: Int? = null,
    val bufferedCount: Int = 0,
    val failure: CalibrationFailure? = null,
    val review: GuidedCalibrationResult? = null,
    val saveError: CalibrationSaveError? = null,
    val saved: Boolean = false,
    val exerciseGone: Boolean = false,
    val waveform: List<Float> = emptyList(),
) {
    /** Samples exist that [CalibrationController.finishStage] would judge. */
    val isDirty: Boolean
        get() = bufferedCount > 0 || stage != CalibrationController.Stage.REST
}

/**
 * Guided-calibration driver (plan §4.8/§7.4): serialized commands, measured
 * sample rate, worker-side stage evaluation, save through the repository's
 * optimistic revision lock. The wizard UI renders [uiState] only — it never
 * touches the controller or the provider directly.
 */
class CalibrationViewModel(
    private val app: FlowtimerApp,
    val exerciseId: String,
) : ViewModel() {
    private val controller = CalibrationController(sampleRateHz = SampleRateEstimator.NOMINAL_RATE_HZ)
    private val rateEstimator = SampleRateEstimator()
    private val mutex = Mutex()

    private val _uiState = MutableStateFlow(CalibrationUiState())
    val uiState: StateFlow<CalibrationUiState> = _uiState.asStateFlow()

    // Accel-magnitude ring for the single-rep waveform (same shape as the
    // rep-counter controller's publish, kept local to the wizard).
    private val wave = FloatArray(200)
    private var waveSize = 0
    private var waveNext = 0
    private var samplesSincePublish = 0

    init {
        controller.start()
        viewModelScope.launch {
            app.sensorProvider.connectionState.collect { state ->
                val streaming = state == SensorConnectionState.STREAMING
                _uiState.update {
                    it.copy(
                        streaming = streaming,
                        deviceId = app.sensorProvider.connectedDeviceId.value,
                    )
                }
                refreshCollectingFlag()
            }
        }
        viewModelScope.launch {
            app.sensorProvider.connectedDeviceId.collect { id ->
                _uiState.update { it.copy(deviceId = id) }
            }
        }
        viewModelScope.launch {
            app.sensorProvider.samples.collect { sample ->
                onSample(sample)
            }
        }
        viewModelScope.launch {
            app.database.exerciseDao().observeById(exerciseId).collect { exercise ->
                if (exercise == null) {
                    _uiState.update { it.copy(exerciseGone = true) }
                    refreshCollectingFlag()
                }
            }
        }
        refresh()
    }

    private fun refreshCollectingFlag() {
        val state = _uiState.value
        val collectingStage = state.stage in COLLECTING_STAGES
        app.calibrationCollecting.value =
            state.streaming && collectingStage && !state.exerciseGone && !state.saved
    }

    private fun onSample(sample: SensorSample) {
        if (_uiState.value.exerciseGone || _uiState.value.saved) return
        rateEstimator.onSample(sample.timestampMs)
        if (rateEstimator.isConfident) {
            controller.updateSampleRate(rateEstimator.estimatedRateHz)
        }
        controller.onSample(sample)
        publishWaveform(sample)
        refresh()
    }

    private fun publishWaveform(sample: SensorSample) {
        val magnitude = sqrt(sample.ax * sample.ax + sample.ay * sample.ay + sample.az * sample.az).toFloat()
        if (!magnitude.isFinite()) return
        wave[waveNext] = magnitude
        waveNext = (waveNext + 1) % wave.size
        waveSize = (waveSize + 1).coerceAtMost(wave.size)
        samplesSincePublish++
        if (samplesSincePublish >= 3) {
            samplesSincePublish = 0
            _uiState.update { state ->
                state.copy(
                    waveform = List(waveSize) { i -> wave[(waveNext - waveSize + i + wave.size) % wave.size] },
                )
            }
        }
    }

    /** Re-reads controller snapshots into the UI state (cheap; small buffers). */
    private fun refresh() {
        val stage = controller.stage
        _uiState.update { state ->
            state.copy(
                stage = stage,
                restGate = controller.liveRestGate,
                liveRepEstimate = controller.liveRepEstimate,
                bufferedCount = controller.bufferedSampleCount,
                review =
                    if (stage == CalibrationController.Stage.REVIEW || stage == CalibrationController.Stage.DONE) {
                        controller.finalize()
                    } else {
                        state.review
                    },
            )
        }
        refreshCollectingFlag()
    }

    fun next() {
        viewModelScope.launch {
            mutex.withLock {
                val failure = withContext(Dispatchers.Default) { controller.finishStage() }
                _uiState.update { it.copy(failure = failure, saveError = null) }
                refresh()
            }
        }
    }

    fun repeatStage() {
        viewModelScope.launch {
            mutex.withLock {
                controller.repeatStage()
                _uiState.update { it.copy(failure = null, review = null) }
                refresh()
            }
        }
    }

    fun redoFrom(stage: CalibrationController.Stage) {
        viewModelScope.launch {
            mutex.withLock {
                controller.redoFrom(stage)
                _uiState.update { it.copy(failure = null, review = null) }
                refresh()
            }
        }
    }

    fun correctKnownCount(count: Int) =
        correctCount(CalibrationController.Stage.KNOWN_SET, count)

    fun correctSlowCount(count: Int) =
        correctCount(CalibrationController.Stage.SLOW_SET, count)

    private fun correctCount(stage: CalibrationController.Stage, count: Int) {
        viewModelScope.launch {
            mutex.withLock {
                withContext(Dispatchers.Default) { controller.userCorrectCount(stage, count) }
                refresh()
            }
        }
    }

    /** Explicit (re)connect for the wizard's disconnected state. */
    fun reconnect() {
        viewModelScope.launch {
            val deviceId = _uiState.value.deviceId ?: app.calibrationRepository.lastDeviceId()
            app.sensorProvider.connect(deviceId)
        }
    }

    fun save() {
        viewModelScope.launch {
            mutex.withLock {
                val result = controller.finalize()
                val deviceId = _uiState.value.deviceId
                if (result == null || deviceId == null) {
                    _uiState.update { it.copy(saveError = CalibrationSaveError.FAILED) }
                    return@withLock
                }
                val existing =
                    (app.calibrationRepository.load(exerciseId, deviceId) as? SensorResult.Success)?.value
                val profile = result.toProfile(exerciseId, deviceId)
                val outcome =
                    withContext(Dispatchers.Default) {
                        app.calibrationRepository.saveNewRevision(
                            draft = profile,
                            expectedActiveRevision = existing?.revision,
                        )
                    }
                _uiState.update { state ->
                    when (outcome) {
                        is SensorResult.Success -> state.copy(saved = true, saveError = null)
                        is SensorResult.Failure ->
                            state.copy(
                                saveError =
                                    if (outcome.error is SensorFailure.ProfileStale) {
                                        CalibrationSaveError.STALE
                                    } else {
                                        CalibrationSaveError.FAILED
                                    },
                            )
                    }
                }
                refreshCollectingFlag()
            }
        }
    }

    override fun onCleared() {
        app.calibrationCollecting.value = false
        super.onCleared()
    }

    private fun GuidedCalibrationResult.toProfile(exerciseId: String, deviceId: String): CalibrationProfile =
        CalibrationProfile(
            exerciseId = exerciseId,
            deviceId = deviceId,
            rotationAxis = rotationAxis,
            gyroBias = gyroBias,
            repTemplate = repTemplate,
            expectedProminence = expectedProminence,
            qualityScore = qualityScore,
            engineVersion = RepEngineVersion.V2_RELIABLE,
            signalKind =
                when (chosenSignal) {
                    ChosenSignal.GP -> RepSignalKind.SIGNED_GYRO_PROJECTION
                    ChosenSignal.COMBINED -> RepSignalKind.COMBINED_GYRO_ACCEL
                    ChosenSignal.GYRO_MAG -> RepSignalKind.GYRO_MAGNITUDE
                },
            detectionThreshold = theta,
            noiseFloor = noiseFloor,
            expectedDurationMs = expectedDurationMs,
            revision = 1,
            parentRevision = null,
            status = ProfileStatus.ACTIVE,
            accelThreshold = accelThreshold,
            templateThreshold = 0.7,
            minQualityScore = 0.55,
            dtwBand = 8,
        )

    private companion object {
        val COLLECTING_STAGES =
            setOf(
                CalibrationController.Stage.REST,
                CalibrationController.Stage.SINGLE_REP,
                CalibrationController.Stage.KNOWN_SET,
                CalibrationController.Stage.SLOW_SET,
            )
    }
}
