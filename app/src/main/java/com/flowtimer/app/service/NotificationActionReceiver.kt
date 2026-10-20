package com.flowtimer.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.flowtimer.app.FlowtimerApp

/**
 * Receives the notification's inline input and its "Satz loggen" button.
 *
 * The notification cannot log a set itself: the session state (the exercise,
 * the set counter, the PR bookkeeping) lives in the session controller, and
 * the controller is the only place that knows it. So the receiver hands the
 * values to the engine, and the engine forwards them to the controller — the
 * same split as every other set semantic.
 *
 * The receiver is not exported: only the system can trigger it.
 */
class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as? FlowtimerApp ?: return
        val engine = app.timerEngine
        when (intent.action) {
            ACTION_SET_WEIGHT -> {
                val kg = readNumber(intent, KEY_WEIGHT)
                if (kg != null) engine.setPendingWeight(kg)
            }

            ACTION_SET_REPS -> {
                val reps = readNumber(intent, KEY_REPS)?.toInt()
                if (reps != null) engine.setPendingReps(reps)
            }

            ACTION_LOG_SET -> engine.logSetFromNotification()
        }
    }

    /**
     * The typed number.
     *
     * A German keyboard can produce a comma; both are accepted, and a value
     * that is not a number is ignored (the notification keeps its old value
     * instead of logging a broken set).
     */
    private fun readNumber(intent: Intent, key: String): Double? {
        val text = RemoteInput.getResultsFromIntent(intent)
            ?.getCharSequence(key)
            ?.toString()
            ?.trim()
            ?.replace(',', '.')
            ?: return null
        return text.toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    companion object {
        const val ACTION_SET_WEIGHT = "com.flowtimer.app.action.SET_WEIGHT"
        const val ACTION_SET_REPS = "com.flowtimer.app.action.SET_REPS"
        const val ACTION_LOG_SET = "com.flowtimer.app.action.LOG_SET"

        const val KEY_WEIGHT = "weight"
        const val KEY_REPS = "reps"
    }
}
