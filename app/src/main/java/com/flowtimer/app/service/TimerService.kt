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
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var idleJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private val engine: TimerEngine
        get() = (application as FlowtimerApp).timerEngine

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        TimerNotificationBuilder.createChannel(this)
        val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = powerManager.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Flowtimer::TimerService")
        scope.launch {
            var previousPhase: TimerPhase? = null
            engine.state.collect { state ->
                updateNotification(state)
                handleIdleTimeout(state)
                handleWakeLock(state.phase)
                if (previousPhase == TimerPhase.Running && state.phase == TimerPhase.Overtime) {
                    RestFeedback.play(this@TimerService, engine.soundUri.value)
                }
                previousPhase = state.phase
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            TimerEngine.ACTION_START -> startForeground(
                TimerNotificationBuilder.NOTIFICATION_ID,
                TimerNotificationBuilder.build(this, engine.state.value),
            )

            TimerEngine.ACTION_PAUSE -> engine.pause()
            TimerEngine.ACTION_RESUME -> engine.resume()
            TimerEngine.ACTION_RESET -> engine.reset()
            TimerEngine.ACTION_SKIP -> engine.skip()
            TimerEngine.ACTION_NEXT_SET -> engine.nextSet()

            TimerEngine.ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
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

    private fun handleWakeLock(phase: TimerPhase) {
        val lock = wakeLock ?: return
        if (phase == TimerPhase.Running) {
            if (!lock.isHeld) lock.acquire()
        } else {
            if (lock.isHeld) lock.release()
        }
    }

    private fun handleIdleTimeout(state: TimerState) {
        if (state.phase == TimerPhase.Idle) {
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
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}
