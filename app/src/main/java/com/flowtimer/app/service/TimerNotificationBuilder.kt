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

    private const val LIME = 0xFFDFFE24.toInt()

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
            .setContentTitle(state.restLabel ?: context.getString(R.string.set_counter, state.currentSet, state.selectedPreset))
            .setOngoing(false)
            // NotificationCompat constants on a NotificationCompat.Builder: the
            // platform Notification.* values are numerically identical, so this
            // worked, but lint rejects the mismatched annotation domain.
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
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

        addActions(context, builder, state)

        return builder.build()
    }

    private fun addActions(context: Context, builder: NotificationCompat.Builder, state: TimerState) {
        if (state.phase == TimerPhase.Running) {
            builder.addAction(R.drawable.ic_pause, context.getString(R.string.action_pause), actionIntent(context, 0, TimerEngine.ACTION_PAUSE))
        } else {
            builder.addAction(R.drawable.ic_play, context.getString(R.string.action_start), actionIntent(context, 0, TimerEngine.ACTION_RESUME))
        }
        builder.addAction(R.drawable.ic_skip, context.getString(R.string.action_skip), actionIntent(context, 1, TimerEngine.ACTION_SKIP))
        builder.addAction(R.drawable.ic_next, context.getString(R.string.action_next_set), actionIntent(context, 2, TimerEngine.ACTION_NEXT_SET))
    }

    private fun actionIntent(context: Context, requestCode: Int, action: String): PendingIntent {
        val intent = Intent(context, TimerService::class.java).setAction(action)
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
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
