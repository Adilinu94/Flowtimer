package com.flowtimer.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import com.flowtimer.app.FlowtimerApp
import com.flowtimer.app.sensor.ForegroundNeeds
import com.flowtimer.app.sensor.SensorForegroundPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class TimerService : Service() {

    companion object {
        private const val IDLE_TIMEOUT_MS = 600_000L // 10 min (D-21)

        /** Upper bound for the partial wake lock — longer than any plausible session. */
        private const val WAKE_LOCK_TIMEOUT_MS = 4 * 60 * 60 * 1000L // 4 h
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var idleJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var isForeground = false

    /**
     * Plan §5.6: typed promotion. [promotedTypes] only ever grows within one
     * service lifetime — a type once granted is never claimed removed; a
     * falling need simply stops *new* promotions.
     */
    private var promotedTypes = 0
    private var currentNeeds = ForegroundNeeds()

    /**
     * Content key of the last posted notification. The engine ticks five times
     * per second while a rest runs, and every single tick re-posted the
     * notification — the system re-rendered the row and re-synced the
     * count-down chronometer five times a second for content that changes once.
     */
    private var lastNotificationKey: List<Any?>? = null

    /** Flipped off after a SecurityException (POST_NOTIFICATIONS denied). */
    private var notificationsAllowed = true

    private val engine: TimerEngine
        get() = (application as FlowtimerApp).timerEngine

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        TimerNotificationBuilder.createChannel(this)
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Flowtimer::TimerService")
        // The wake-lock decision also depends on the live sensor pipeline, so
        // both flows are combined instead of collecting the state alone.
        scope.launch {
            combine(engine.state, engine.sensorPipeline) { state, pipeline ->
                state to pipeline
            }.collect { (state, pipeline) ->
                updateNotification(state)
                handleIdleTimeout(state)
                handleWakeLock(state, pipeline)
                // 06-03: the overtime feedback moved to the app-scope
                // collector (FlowtimerApp) — it must also fire while the
                // app is foreground and no service exists.
            }
        }
        // Plan §5.6: the connectedDevice type joins only on real BLE need.
        // The needs come from the central FlowtimerApp flow — the service
        // never derives its own second truth from screen-local state.
        scope.launch {
            (application as FlowtimerApp).foregroundNeeds.collect { needs ->
                currentNeeds = needs
                val required = SensorForegroundPolicy.requiredTypes(needs)
                val missingConnectedDevice =
                    required and SensorForegroundPolicy.TYPE_CONNECTED_DEVICE != 0 &&
                        promotedTypes and SensorForegroundPolicy.TYPE_CONNECTED_DEVICE == 0
                if (missingConnectedDevice ||
                    (!isForeground && (needs.timerSessionActive || needs.mediaPlaybackActive))
                ) {
                    ensureForeground(required)
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        if (action == TimerEngine.ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            isForeground = false
            stopSelf()
            return START_NOT_STICKY
        }

        // Every other command must run with an active foreground notification.
        // Notification actions can reach a service instance that was created
        // fresh for this intent (or was never promoted), and calling into the
        // engine without startForeground() first crashes on newer Android.
        ensureForeground()

        when (action) {
            TimerEngine.ACTION_START -> Unit // ensureForeground() already did the work
            TimerEngine.ACTION_PAUSE -> engine.pause()
            TimerEngine.ACTION_RESUME -> engine.resume()
            TimerEngine.ACTION_RESET -> engine.reset()
            TimerEngine.ACTION_SKIP -> engine.skip()
            TimerEngine.ACTION_NEXT_SET -> engine.nextSet()
        }
        return START_NOT_STICKY
    }

    private fun ensureForeground(
        types: Int = SensorForegroundPolicy.requiredTypes(currentNeeds),
    ) {
        if (isForeground && promotedTypes and types == types) return
        try {
            val notification = TimerNotificationBuilder.build(this, engine.state.value)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    TimerNotificationBuilder.NOTIFICATION_ID,
                    notification,
                    types,
                )
            } else {
                startForeground(TimerNotificationBuilder.NOTIFICATION_ID, notification)
            }
            promotedTypes = promotedTypes or types
            isForeground = true
            // A foreground notification just went through, so posting is
            // possible again (e.g. the permission was granted in the meantime).
            notificationsAllowed = true
            lastNotificationKey = null
        } catch (_: Exception) {
            // Promotion refused (OEM policy / background start restrictions):
            // the engine keeps running in-process, only the anchor is missing.
        }
    }

    private fun updateNotification(state: TimerState) {
        if (!notificationsAllowed) return
        // Only post when something the notification actually renders changed:
        // phase, label, set counter, preset or the shown seconds. The engine's
        // 200 ms tick no longer causes five identical re-posts per second.
        val key = listOf(
            state.phase,
            state.restLabel,
            state.currentSet,
            state.selectedPreset,
            state.remainingSeconds,
            state.overtimeSeconds,
        )
        if (key == lastNotificationKey) return
        try {
            NotificationManagerCompat.from(this)
                .notify(
                    TimerNotificationBuilder.NOTIFICATION_ID,
                    TimerNotificationBuilder.build(this, state),
                )
            lastNotificationKey = key
        } catch (_: SecurityException) {
            // D-25: POST_NOTIFICATIONS verweigert — Timer läuft trotzdem weiter, nur ohne Notification.
            // Stop retrying on every tick; ensureForeground() re-arms this when
            // the foreground notification is accepted again.
            notificationsAllowed = false
        }
    }

    private fun handleWakeLock(state: TimerState, pipeline: MotionDetector.SensorPipeline) {
        val lock = wakeLock ?: return
        // Time must keep flowing with the screen off (Running/Overtime) — that
        // part always needs the lock. A session additionally needs motion
        // detection to stay reliable while the phone lies on the bench, but
        // that only costs CPU when detection actually polls: the hardware
        // trigger sensors fire without waking the SoC, while the accelerometer
        // fallback is a permanently registered listener. Holding the lock for
        // every active session meant the battery-friendly path (both triggers
        // available) paid the wake lock anyway.
        val needsLock = state.phase == TimerPhase.Running ||
            state.phase == TimerPhase.Overtime ||
            (state.sessionActive && pipeline.accelerometerFallback)
        if (needsLock) {
            // Timeout guard: a lock can never outlive a plausible workout, even
            // if a state update is somehow missed.
            if (!lock.isHeld) lock.acquire(WAKE_LOCK_TIMEOUT_MS)
        } else {
            if (lock.isHeld) lock.release()
        }
    }

    private fun handleIdleTimeout(state: TimerState) {
        // An active session must never lose its foreground anchor — otherwise
        // motion detection silently stops working with the screen off.
        if (state.phase == TimerPhase.Idle && !state.sessionActive) {
            if (idleJob == null) {
                idleJob = scope.launch {
                    delay(IDLE_TIMEOUT_MS)
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        } else {
            idleJob?.cancel()
            idleJob = null
        }
    }

    override fun onDestroy() {
        scope.cancel()
        isForeground = false
        // V4 §1.2: the engine tracks whether it has anchored this service so it
        // can decide whether a start is still needed. Once the service is gone,
        // that belief has to be corrected — otherwise the next rest would skip
        // its own anchor and silently lose the background chime.
        engine.onServiceStopped()
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}
