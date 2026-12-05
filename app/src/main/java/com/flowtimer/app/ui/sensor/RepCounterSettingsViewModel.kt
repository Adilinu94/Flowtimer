package com.flowtimer.app.ui.sensor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.sensor.domain.SensorErrorReason
import com.flowtimer.sensor.domain.SensorFailure
import com.flowtimer.sensor.domain.SensorResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Settings + connection state for the rep counter (plan §4.1/§4.10).
 *
 * The ViewModel only READS the app-scoped singletons and issues explicit
 * user actions (connect/disconnect/toggle). It never writes training data
 * and never starts counting — that stays with `SessionController`.
 */
class RepCounterSettingsViewModel(private val app: FlowtimerApp) : ViewModel() {
    val enabled: StateFlow<Boolean> =
        app.timerPreferences.repCounterEnabled
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)
    /** Raw flow: the section distinguishes "not loaded yet" (null) from seen. */
    val introSeen = app.timerPreferences.repCounterIntroSeen

    val connectionState = app.sensorProvider.connectionState
    val connectedDeviceId = app.sensorProvider.connectedDeviceId
    val counterView = app.repCounterController
    val calibratedExerciseCount: StateFlow<Int> =
        app.calibrationRepository.observeCalibratedExerciseCount()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    private val _connectError = MutableStateFlow<SensorErrorReason?>(null)
    val connectError: StateFlow<SensorErrorReason?> = _connectError

    /** True while a connect attempt is in flight (scan or GATT). */
    val connecting: StateFlow<Boolean> =
        combine(connectionState, _connectError) { state, _ ->
            state == com.flowtimer.sensor.domain.SensorConnectionState.CONNECTING
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setEnabled(value: Boolean) {
        viewModelScope.launch {
            app.timerPreferences.saveRepCounterEnabled(value)
            // Switching off mid-set is handled centrally in FlowtimerApp
            // (abort collector) and by the controller's own gate.
        }
    }

    /** The one-time explainer was shown; never nag again this install. */
    fun markIntroSeen() {
        viewModelScope.launch { app.timerPreferences.saveRepCounterIntroSeen() }
    }

    /**
     * Explicit user connect: direct connection with the last known device,
     * scan only for a genuinely new counter (plan §5.3).
     */
    fun connect() {
        if (connecting.value) return
        _connectError.value = null
        viewModelScope.launch {
            val knownDeviceId = app.calibrationRepository.lastDeviceId()
            val result =
                if (knownDeviceId != null) {
                    app.sensorProvider.connect(knownDeviceId)
                } else {
                    app.sensorProvider.connect(null)
                }
            if (result is SensorResult.Failure) {
                val error = result.error
                _connectError.value =
                    if (error is SensorFailure.Reason) {
                        error.reason
                    } else {
                        SensorErrorReason.fromFailure(error)
                    }
                // A known chip that no longer answers falls back to a scan
                // only via a second explicit tap (no scan loops).
            }
        }
    }

    fun disconnect() {
        _connectError.value = null
        viewModelScope.launch { app.sensorProvider.disconnect() }
    }

    fun clearError() {
        _connectError.value = null
    }

    /** Initial permission evaluation for the section (revoke-aware). */
    suspend fun permissionsGrantedNow(): Boolean =
        com.flowtimer.app.sensor.BlePermissionPolicy.hasAll(
            app,
            com.flowtimer.app.sensor.BlePermissionPolicy.requiredRuntimePermissions(
                android.os.Build.VERSION.SDK_INT,
            ),
        )
}
