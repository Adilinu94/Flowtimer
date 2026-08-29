package com.flowtimer.app.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import com.flowtimer.app.FlowtimerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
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

    private val engine: TimerEngine
        get() = (application as FlowtimerApp).timerEngine

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        TimerNotificationBuilder.createChannel(this)
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Flowtimer::TimerService")
        scope.launch {
            engine.state.collect { state ->
                updateNotification(state)
                handleIdleTimeout(state)
                handleWakeLock(state)
                // 06-03: the overtime feedback moved to the app-scope
                // collector (FlowtimerApp) — it must also fire while the
                // app is foreground and no service exists.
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

    private fun ensureForeground() {
        if (isForeground) return
        try {
            startForeground(
                TimerNotificationBuilder.NOTIFICATION_ID,
                TimerNotificationBuilder.build(this, engine.state.value),
            )
            isForeground = true
        } catch (_: Exception) {
            // Promotion refused (OEM policy / background start restrictions):
            // the engine keeps running in-process, only the anchor is missing.
        }
    }

    private fun updateNotification(state: TimerState) {
        try {
            NotificationManagerCompat.from(this)
                .notify(
                    TimerNotificationBuilder.NOTIFICATION_ID,
                    TimerNotificationBuilder.build(this, state),
                )
        } catch (_: SecurityException) {
            // D-25: POST_NOTIFICATIONS verweigert — Timer läuft trotzdem weiter, nur ohne Notification
        }
    }

    private fun handleWakeLock(state: TimerState) {
        val lock = wakeLock ?: return
        // The lock is needed whenever time or sensors must keep flowing with
        // the screen off: the rest countdown (Running), the growing overtime,
        // and a running set inside an active session — that last case is when
        // the phone lies on the bench and the pick-up must still be detected.
        val needsLock = state.phase == TimerPhase.Running ||
            state.phase == TimerPhase.Overtime ||
            state.sessionActive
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
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}
