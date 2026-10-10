package com.flowtimer.app.service

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.TriggerEvent
import android.hardware.TriggerEventListener
import android.os.Build
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Detects putting the phone down (set starts) and picking it up (set ends).
 *
 * Strategy (see 03-RESEARCH.md §1): prefer one-shot trigger sensors —
 * [Sensor.TYPE_STATIONARY_DETECT] (API 34+) for put-down and
 * [Sensor.TYPE_PICK_UP_GESTURE] (API 30+) for pick-up — and fall back to
 * accelerometer magnitude analysis on older devices or when a hardware
 * trigger sensor is missing. Trigger sensors deactivate themselves after
 * firing, so they are re-armed after every event.
 *
 * Sensitivity (D-44) and the minimum set duration (D-40) are read from
 * [TimerEngine] on every event, so setting changes apply immediately
 * without restarting detection.
 */
class MotionDetector(
    private val context: Context,
    private val engine: TimerEngine,
) {

    /** Consumer of motion events. The engine implements this in a later plan (03-02). */
    interface Listener {
        fun onPutDown()
        fun onPickUp()
    }

    var listener: Listener? = null

    /**
     * Which detection path is actually live. Two things depend on this:
     *
     * 1. The wake lock — the hardware trigger sensors fire without waking the
     *    CPU, the accelerometer fallback does not (TimerService).
     * 2. The on-device UAT — without it there is no way to tell which pipeline
     *    a device actually ran, so "detection feels flaky" cannot be attributed
     *    to a sensor or to the tuning thresholds.
     *
     * @property putDownTrigger true = hardware [Sensor.TYPE_STATIONARY_DETECT]
     * @property pickUpTrigger true = hardware pick-up gesture sensor (raw type 25)
     * @property accelerometerFallback true while the accelerometer listener is
     *   registered — i.e. at least one direction has no hardware trigger
     */
    data class SensorPipeline(
        val putDownTrigger: Boolean,
        val pickUpTrigger: Boolean,
        val accelerometerFallback: Boolean,
    ) {
        /** True while a session has any detection registered at all. */
        val active: Boolean get() = putDownTrigger || pickUpTrigger || accelerometerFallback

        companion object {
            /** No session running: nothing is registered. */
            val OFF = SensorPipeline(
                putDownTrigger = false,
                pickUpTrigger = false,
                accelerometerFallback = false,
            )
        }
    }

    private val _pipeline = MutableStateFlow(SensorPipeline.OFF)
    val pipeline: StateFlow<SensorPipeline> = _pipeline.asStateFlow()

    /**
     * Tuning knobs per sensitivity level (D-44). Level 0 (low) is the conservative
     * default to avoid false positives in a gym environment (MOTION-03).
     *
     * @property stillDurationMs how long the accelerometer magnitude must stay near
     *                           gravity before a put-down is detected
     * @property stillTolerance allowed |magnitude - gravity| deviation while "still"
     * @property pickUpDeviation |magnitude - gravity| deviation that counts as pick-up
     * @property gyroTolerance allowed angular rate (rad/s) while "still"
     */
    private data class SensitivityProfile(
        val stillDurationMs: Long,
        val stillTolerance: Float,
        val pickUpDeviation: Float,
        val gyroTolerance: Float,
    )

    companion object {
        private const val TAG = "MotionDetector"

        private val PROFILES = listOf(
            // 0 = low (conservative, default)
            SensitivityProfile(2_000L, 0.3f, 2.5f, gyroTolerance = 0.25f),
            // 1 = medium
            SensitivityProfile(1_500L, 0.4f, 2.0f, gyroTolerance = 0.40f),
            // 2 = high (aggressive)
            SensitivityProfile(800L, 0.5f, 1.5f, gyroTolerance = 0.60f),
        )

        /**
         * The gyroscope is low-pass filtered more heavily than the
         * accelerometer: a single noisy sample must not break a "still" window
         * that the phone has been holding for two seconds.
         */
        private const val GYRO_LOW_PASS_ALPHA = 0.6f

        /** Gyroscope sampling and batching, mirroring the accelerometer. */
        private const val GYRO_SAMPLING_US = 50_000
        private const val GYRO_BATCH_LATENCY_US = 200_000

        private const val GRAVITY = 9.81f
        private const val LOW_PASS_ALPHA = 0.8f

        /**
         * Raw type id of the pick-up gesture trigger sensor. The symbolic constant
         * `Sensor.TYPE_PICK_UP_GESTURE` is a hidden @SystemApi and not part of the
         * public SDK, so its documented value (25) is used directly. getDefaultSensor
         * accepts raw type ids, so this resolves the same sensor on API 30+ devices
         * that expose it (returns null otherwise, which falls back gracefully).
         */
        private const val PICK_UP_GESTURE_SENSOR_TYPE = 25

        /**
         * Accelerometer sampling period. 50 ms is plenty for detecting a phone
         * being set down or lifted (both take >200 ms) while costing a quarter
         * of SENSOR_DELAY_GAME. Passed in microseconds.
         */
        private const val ACCEL_SAMPLING_US = 50_000

        /**
         * Hardware FIFO batching window. The sensor hub buffers events and wakes
         * the CPU once per window instead of ~20x/s, which is where the battery
         * saving actually comes from. 200 ms keeps put-down/pick-up latency
         * imperceptible; devices without a FIFO ignore this and stream directly.
         */
        private const val ACCEL_BATCH_LATENCY_US = 200_000
    }

    private val sensorManager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private var stationarySensor: Sensor? = null
    private var pickUpSensor: Sensor? = null
    private var accelerometer: Sensor? = null
    private var gyroscope: Sensor? = null

    @Volatile
    private var running = false
    private var useTriggerPutDown = false
    private var useTriggerPickUp = false

    // Event state.
    private var putDownActive = false
    private var putDownAtMs: Long = 0L
    private var stillSinceMs: Long = 0L
    private var filteredMagnitude: Float? = null
    private var filteredGyro: Float? = null

    /**
     * Per-session trigger counter for the on-device UAT (V4 §3.11). Without it
     * a report of "detection feels unreliable" cannot be told apart from
     * "the user pressed the button three times", which is the difference
     * between a sensor problem and a threshold problem.
     */
    data class DetectionStats(
        val putDownBySensor: Int = 0,
        val pickUpBySensor: Int = 0,
        val putDownDroppedByMinDuration: Int = 0,
    )

    private val _stats = MutableStateFlow(DetectionStats())
    val stats: StateFlow<DetectionStats> = _stats.asStateFlow()

    private val stationaryTriggerListener = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            handlePutDown()
            rearmStationary()
        }
    }

    private val pickUpTriggerListener = object : TriggerEventListener() {
        override fun onTrigger(event: TriggerEvent?) {
            handlePickUp()
            rearmPickUp()
        }
    }

    private val accelerometerListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (!running || event.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
            val values = event.values
            if (values.size < 3) return

            // Raw magnitude: sqrt(x^2 + y^2 + z^2), low-pass filtered against noise.
            val magnitude = sqrt(
                values[0] * values[0] + values[1] * values[1] + values[2] * values[2],
            )
            filteredMagnitude = filteredMagnitude?.let {
                LOW_PASS_ALPHA * it + (1 - LOW_PASS_ALPHA) * magnitude
            } ?: magnitude
            val deviation = abs(filteredMagnitude!! - GRAVITY)
            val profile = currentProfile()
            // Batched delivery hands over a burst of events at once, so wall
            // time at callback would be identical for all of them. The event's
            // own timestamp (ns since boot) is the only correct clock here.
            val eventMs = event.timestamp / 1_000_000L

            if (putDownActive) {
                // Waiting for a pick-up: a strong deviation from gravity means motion.
                if (!useTriggerPickUp && deviation >= profile.pickUpDeviation) {
                    handlePickUp(eventMs)
                }
            } else if (!useTriggerPutDown) {
                // Waiting for a put-down. Magnitude alone cannot tell "phone on
                // the bench" from "phone in a trouser pocket while standing" —
                // both are magnitude-still (V4 §3.11). The gyroscope separates
                // them physically: a pocket follows the body, a bench does not.
                val still = deviation <= profile.stillTolerance && gyroIsStill(profile)
                if (still) {
                    if (stillSinceMs == 0L) {
                        stillSinceMs = eventMs
                    } else if (eventMs - stillSinceMs >= profile.stillDurationMs) {
                        handlePutDown(eventMs)
                    }
                } else {
                    stillSinceMs = 0L
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /**
     * Angular-rate listener, registered only alongside the accelerometer
     * fallback — the hardware triggers stay untouched and keep their zero-wake
     * cost.
     *
     * Batched like the accelerometer, so it adds no extra CPU wake-ups: both
     * sensors share one FIFO window.
     */
    private val gyroscopeListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (!running || event.sensor?.type != Sensor.TYPE_GYROSCOPE) return
            val values = event.values
            if (values.size < 3) return
            val magnitude = sqrt(
                values[0] * values[0] + values[1] * values[1] + values[2] * values[2],
            )
            filteredGyro = filteredGyro?.let {
                GYRO_LOW_PASS_ALPHA * it + (1 - GYRO_LOW_PASS_ALPHA) * magnitude
            } ?: magnitude
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    /**
     * True when the angular rate is calm enough to count as "lying still".
     *
     * Without a gyroscope on the device this degrades to the previous
     * accelerometer-only behaviour instead of blocking every put-down.
     */
    private fun gyroIsStill(profile: SensitivityProfile): Boolean {
        if (gyroscope == null) return true
        val rate = filteredGyro ?: return false
        return rate <= profile.gyroTolerance
    }

    /** Registers all available sensors. Call when a session starts. */
    fun start() {
        if (running) return
        val manager = sensorManager ?: return // no sensor service on this device — never crash
        running = true
        resetTracking()

        // Put-down: prefer the hardware stationary trigger. TYPE_STATIONARY_DETECT
        // exists since API 24 — gating it on API 34 pushed practically every
        // device in the field into the accelerometer fallback, which is exactly
        // the permanent polling the project set out to avoid.
        val stationary = manager.getDefaultSensor(Sensor.TYPE_STATIONARY_DETECT)
        if (stationary != null && manager.requestTriggerSensor(stationaryTriggerListener, stationary)) {
            stationarySensor = stationary
            useTriggerPutDown = true
        }

        // Pick-up: prefer the hardware pick-up gesture trigger on API 30+.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sensor = manager.getDefaultSensor(PICK_UP_GESTURE_SENSOR_TYPE)
            if (sensor != null && manager.requestTriggerSensor(pickUpTriggerListener, sensor)) {
                pickUpSensor = sensor
                useTriggerPickUp = true
            }
        }

        registerAccelerometerIfNeeded()
        publishPipeline()
        // One line per session start, so a device log answers "which pipeline
        // ran here?" — the raw type id (25) and the OEM sensor names are the
        // two things that can only be verified on real hardware.
        Log.i(
            TAG,
            "detection started · putDown=${if (useTriggerPutDown) "trigger" else "accelerometer"}" +
                " pickUp=${if (useTriggerPickUp) "trigger" else "accelerometer"}" +
                " accelFallback=${accelerometer != null}" +
                " gyroAssist=${gyroscope != null}" +
                " · ${Build.MANUFACTURER} ${Build.MODEL} / API ${Build.VERSION.SDK_INT}" +
                " · stationary=${stationary?.name} pickUp=${pickUpSensor?.name}" +
                " gyro=${gyroscope?.name}",
        )
    }

    /** Deregisters every listener. Call when a session ends. */
    fun stop() {
        running = false
        val manager = sensorManager ?: return
        stationarySensor?.let { manager.cancelTriggerSensor(stationaryTriggerListener, it) }
        pickUpSensor?.let { manager.cancelTriggerSensor(pickUpTriggerListener, it) }
        accelerometer?.let { manager.unregisterListener(accelerometerListener, it) }
        gyroscope?.let { manager.unregisterListener(gyroscopeListener, it) }
        stationarySensor = null
        pickUpSensor = null
        accelerometer = null
        gyroscope = null
        useTriggerPutDown = false
        useTriggerPickUp = false
        _pipeline.value = SensorPipeline.OFF
        resetTracking()
    }

    private fun publishPipeline() {
        _pipeline.value = SensorPipeline(
            putDownTrigger = useTriggerPutDown,
            pickUpTrigger = useTriggerPickUp,
            accelerometerFallback = accelerometer != null,
        )
    }

    /**
     * @param atMs when the motion actually happened (elapsedRealtime ms). With
     *   batched sensor delivery this differs from "now", so callers pass the
     *   event's own timestamp; trigger sensors fire live and pass null.
     */
    private fun handlePutDown(atMs: Long? = null) {
        if (!running || putDownActive) return
        putDownActive = true
        putDownAtMs = atMs ?: SystemClock.elapsedRealtime()
        stillSinceMs = 0L
        _stats.value = _stats.value.copy(putDownBySensor = _stats.value.putDownBySensor + 1)
        listener?.onPutDown()
    }

    private fun handlePickUp(atMs: Long? = null) {
        if (!running || !putDownActive) return
        putDownActive = false
        stillSinceMs = 0L
        val heldMs = (atMs ?: SystemClock.elapsedRealtime()) - putDownAtMs
        // D-40: a pick-up before the minimum set duration is treated as noise
        // and dropped (default 0 forwards every pick-up).
        if (heldMs >= engine.minSetDurationSec.value * 1000L) {
            _stats.value = _stats.value.copy(pickUpBySensor = _stats.value.pickUpBySensor + 1)
            listener?.onPickUp()
        } else {
            // Counted, not logged per event: a device with the minimum set
            // duration set high can drop a lot of these, and the number is what
            // tells the UAT whether the threshold is the problem.
            _stats.value = _stats.value.copy(
                putDownDroppedByMinDuration = _stats.value.putDownDroppedByMinDuration + 1,
            )
        }
    }

    /** One-shot trigger sensors deactivate themselves — re-arm after every fire. */
    private fun rearmStationary() {
        val manager = sensorManager
        val sensor = stationarySensor
        if (!running || manager == null || sensor == null) return
        if (!manager.requestTriggerSensor(stationaryTriggerListener, sensor)) {
            // Re-arming failed — switch put-down to the accelerometer fallback.
            // Worth a log: the pipeline silently degrades from here on, and a
            // resumed wake lock + battery cost rides along with it.
            Log.w(TAG, "stationary trigger re-arm failed — falling back to accelerometer")
            useTriggerPutDown = false
            stationarySensor = null
            registerAccelerometerIfNeeded()
            publishPipeline()
        }
    }

    private fun rearmPickUp() {
        val manager = sensorManager
        val sensor = pickUpSensor
        if (!running || manager == null || sensor == null) return
        if (!manager.requestTriggerSensor(pickUpTriggerListener, sensor)) {
            // Re-arming failed — switch pick-up to the accelerometer fallback.
            Log.w(TAG, "pick-up trigger re-arm failed — falling back to accelerometer")
            useTriggerPickUp = false
            pickUpSensor = null
            registerAccelerometerIfNeeded()
            publishPipeline()
        }
    }

    private fun registerAccelerometerIfNeeded() {
        if (accelerometer != null) return
        if (useTriggerPutDown && useTriggerPickUp) return
        val manager = sensorManager ?: return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) ?: return
        // Batched registration: the sensor hub fills its FIFO and wakes the CPU
        // once per latency window instead of on every sample. Falls back to the
        // unbatched overload if the device rejects batching.
        val registered = manager.registerListener(
            accelerometerListener,
            sensor,
            ACCEL_SAMPLING_US,
            ACCEL_BATCH_LATENCY_US,
        ) || manager.registerListener(accelerometerListener, sensor, ACCEL_SAMPLING_US)
        if (registered) {
            accelerometer = sensor
            registerGyroscopeIfAvailable(manager)
            // The fallback is a permanently registered listener — from here on
            // the CPU has to be kept awake for detection to work at all.
            publishPipeline()
        } else {
            Log.w(TAG, "accelerometer registration failed — no motion detection available")
        }
    }

    /**
     * Registers the gyroscope next to the accelerometer fallback (V4 §3.11).
     *
     * Best effort on purpose: a device without a gyroscope keeps working with
     * the magnitude heuristic alone, which is exactly the behaviour it had
     * before — the added signal only ever removes false put-downs.
     */
    private fun registerGyroscopeIfAvailable(manager: SensorManager) {
        if (gyroscope != null) return
        val sensor = manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) ?: return
        val registered = manager.registerListener(
            gyroscopeListener,
            sensor,
            GYRO_SAMPLING_US,
            GYRO_BATCH_LATENCY_US,
        ) || manager.registerListener(gyroscopeListener, sensor, GYRO_SAMPLING_US)
        if (registered) {
            gyroscope = sensor
        }
    }

    private fun currentProfile(): SensitivityProfile =
        PROFILES[engine.sensitivity.value.coerceIn(0, PROFILES.lastIndex)]

    private fun resetTracking() {
        putDownActive = false
        putDownAtMs = 0L
        stillSinceMs = 0L
        filteredMagnitude = null
        filteredGyro = null
        _stats.value = DetectionStats()
    }
}
