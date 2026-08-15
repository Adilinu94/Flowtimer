package com.flowtimer.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.flowtimer.app.MainActivity
import com.flowtimer.app.R

object TimerNotificationBuilder {

    const val CHANNEL_ID = "timer_channel"
    const val NOTIFICATION_ID = 1

    private const val LIME = 0xFFDFFF2F.toInt()

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.notification_channel_desc)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }
        NotificationManagerCompat.from(context).createNotificationChannel(channel)
    }

    fun build(context: Context, state: TimerState): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setColor(LIME)
            .setContentTitle("Set ${state.currentSet} · ${state.selectedPreset} s")
            .setOngoing(false)
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(tapIntent(context))

        when (state.phase) {
            TimerPhase.Running -> builder
                .setWhen(System.currentTimeMillis() + state.remainingSeconds * 1000L)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)

            TimerPhase.Overtime -> builder
                .setUsesChronometer(false)
                .setContentText("+${formatTime(state.overtimeSeconds)}")
                .setColorized(true)

            TimerPhase.Paused -> builder
                .setUsesChronometer(false)
                .setContentText("Pausiert · ${formatTime(state.remainingSeconds)}")

            TimerPhase.Idle -> builder
                .setUsesChronometer(false)
                .setContentText(formatTime(state.remainingSeconds))
        }

        return builder.build()
    }

    private fun tapIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun formatTime(seconds: Int): String {
        val minutes = seconds / 60
        val secs = seconds % 60
        return "%d:%02d".format(minutes, secs)
    }
}
