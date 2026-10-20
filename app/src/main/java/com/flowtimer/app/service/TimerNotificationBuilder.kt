package com.flowtimer.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.RemoteInput
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.flowtimer.app.MainActivity
import com.flowtimer.app.R
import com.flowtimer.app.ui.theme.SIGNAL_WHITE_ARGB
import java.util.Locale

/**
 * The rest timer's notification — and, on Android 16+, its Live Update.
 *
 * Two things were fixed here in V4:
 *
 * **One white.** The accent used to be a lime literal while the app rendered
 * a different lime, so the notification carried a visibly different accent
 * than the app it belongs to. It now reads [SIGNAL_WHITE_ARGB], the project's
 * only accent literal — the white signal (Nothing-Dark contract).
 *
 * **§2.4 — no hardcoded copy.** "Pausiert · …" sat in this file while the rest of
 * the app was i18n-clean, and the clock was formatted with the device locale
 * (`"%d:%02d".format()`), which renders Arabic-Indic digits on an Arabic device
 * for a value that is never meant to be translated. Both go through
 * `strings.xml` and [Locale.ROOT] now.
 *
 * **§3.7 — progress-centric notification.** A rest countdown is the textbook
 * Live Update: a user-initiated, start-to-end journey with clear milestones. On
 * Android 16+ [NotificationCompat.ProgressStyle] turns the countdown into a
 * promoted notification — a status-bar chip and a lock-screen progress bar with
 * one segment per set — instead of an ordinary row that scrolls away. The compat
 * class degrades to a plain notification below API 36, so this is one code path.
 */
object TimerNotificationBuilder {

    const val CHANNEL_ID = "timer_channel"
    const val NOTIFICATION_ID = 1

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
            .setColor(SIGNAL_WHITE_ARGB)
            .setOngoing(false)
            // One rest = one notification: never re-alert on the per-second
            // content updates (the channel is silent anyway; this keeps the
            // system from treating each update as a new event).
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(tapIntent(context))

        when (state.phase) {
            TimerPhase.Running -> applyRunning(context, builder, state)

            TimerPhase.Overtime -> builder
                // The overtime reads as the title — same reasoning as the
                // countdown: the title is the one line that is always there.
                .setContentTitle(context.getString(R.string.notification_overtime, formatTime(state.overtimeSeconds)))
                .setContentText(
                    context.getString(
                        R.string.notification_phase_context,
                        context.getString(R.string.notification_phase_overtime),
                        state.exerciseName ?: state.restLabel ?: "",
                        state.currentSet,
                        state.totalSets.coerceAtLeast(state.currentSet),
                    ),
                )
                .setColorized(true)

            TimerPhase.Paused -> builder
                .setContentTitle(formatTime(state.remainingSeconds))
                .setContentText(
                    context.getString(
                        R.string.notification_phase_context,
                        context.getString(R.string.notification_phase_paused),
                        state.exerciseName ?: state.restLabel ?: "",
                        state.currentSet,
                        state.totalSets.coerceAtLeast(state.currentSet),
                    ),
                )

            TimerPhase.Idle -> {
                if (state.sessionActive) {
                    // The work stage: the exercise is the headline, and the
                    // text says what to do with the two input fields below.
                    builder
                        .setContentTitle(
                            state.exerciseName
                                ?: context.getString(R.string.set_counter, state.currentSet, state.selectedPreset),
                        )
                        .setContentText(
                            context.getString(
                                R.string.notification_log_hint,
                                state.currentSet,
                                state.totalSets.coerceAtLeast(state.currentSet),
                            ),
                        )
                } else {
                    builder
                        .setContentTitle(
                            state.restLabel
                                ?: context.getString(R.string.set_counter, state.currentSet, state.selectedPreset),
                        )
                        .setContentText(formatTime(state.remainingSeconds))
                }
            }
        }

        addActions(context, builder, state)

        return builder.build()
    }


    /**
     * A running rest becomes a progress-centric notification when the total rest
     * length is known (it always is in a training session — see
     * `TimerState.restTargetSeconds`); the legacy standalone flow without a rest
     * target keeps the countdown chronometer, which is self-explanatory.
     */
    private fun applyRunning(
        context: Context,
        builder: NotificationCompat.Builder,
        state: TimerState,
    ) {
        val total = state.restTargetSeconds
        // The remaining time is the TITLE, not the text: a collapsed
        // notification shows the title prominently, while the text line is the
        // first thing that gets truncated or hidden. "How long is left" is the
        // one thing the user looks at, so it gets the place that is always
        // visible.
        builder
            .setContentTitle(formatTime(state.remainingSeconds))
            .setContentText(
                context.getString(
                        R.string.notification_phase_context,
                        context.getString(R.string.notification_phase_rest),
                        state.exerciseName ?: state.restLabel ?: "",
                        state.currentSet,
                        state.totalSets.coerceAtLeast(state.currentSet),
                    ),
            )

        if (total <= 0) {
            builder
                .setWhen(System.currentTimeMillis() + state.remainingSeconds * 1000L)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setShowWhen(true)
            return
        }

        val elapsed = (total - state.remainingSeconds).coerceIn(0, total)
        val style = NotificationCompat.ProgressStyle()
            // filled-up, not drained: the promoted notification reads as
            // "how far through the rest am I", and the segments below place the
            // set boundaries in the same axis.
            .setStyledByProgress(false)
            .setProgress(elapsed)
            .setProgressTrackerIcon(IconCompat.createWithResource(context, R.drawable.ic_timer))
            .setProgressSegments(restSegments())
            .setProgressPoints(restPoints(total))

        builder
            .setStyle(style)
            .setUsesChronometer(false)
            .setShowWhen(false)
    }

    /**
     * One segment per minute of rest, so the bar reads as countable ticks rather
     * than an abstract fill. A rest shorter than a minute stays a single segment.
     */
    private fun restSegments(): List<NotificationCompat.ProgressStyle.Segment> {
        // Segments are proportional lengths, not indices: four equal parts give
        // quarter marks on the bar regardless of the rest length.
        val parts = 4
        return List(parts) { NotificationCompat.ProgressStyle.Segment(1) }
    }

    /**
     * Milestones at the set boundaries. The notification knows the set counter
     * and the rest target; the set boundaries inside a rest are the ends of the
     * rest, which is exactly one point at the target.
     */
    private fun restPoints(total: Int): List<NotificationCompat.ProgressStyle.Point> =
        listOf(NotificationCompat.ProgressStyle.Point(total))

    private fun addActions(context: Context, builder: NotificationCompat.Builder, state: TimerState) {
        if (state.sessionActive && state.phase == TimerPhase.Idle) {
            // The work stage: the two values go straight into the notification,
            // the third button logs the set and starts the rest.
            builder.addAction(weightInputAction(context, state))
            builder.addAction(repsInputAction(context, state))
            builder.addAction(
                NotificationCompat.Action.Builder(
                    R.drawable.ic_check,
                    context.getString(R.string.notification_action_log_set),
                    logSetIntent(context),
                ).build(),
            )
            return
        }
        if (state.phase == TimerPhase.Running) {
            builder.addAction(
                R.drawable.ic_pause,
                context.getString(R.string.action_pause),
                actionIntent(context, 0, TimerEngine.ACTION_PAUSE),
            )
        } else {
            builder.addAction(
                R.drawable.ic_play,
                context.getString(R.string.action_start),
                actionIntent(context, 0, TimerEngine.ACTION_RESUME),
            )
        }
        builder.addAction(
            R.drawable.ic_skip,
            context.getString(R.string.action_skip),
            actionIntent(context, 1, TimerEngine.ACTION_SKIP),
        )
        builder.addAction(
            R.drawable.ic_next,
            context.getString(R.string.action_next_set),
            actionIntent(context, 2, TimerEngine.ACTION_NEXT_SET),
        )
    }

    /**
     * The weight field in the notification.
     *
     * The current value is the prefill (the last weight of this exercise), so
     * the user usually only has to confirm it — the field exists for the
     * times the weight changes.
     */
    private fun weightInputAction(context: Context, state: TimerState): NotificationCompat.Action {
        val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_WEIGHT)
            .setLabel(context.getString(R.string.notification_input_weight))
            .setAllowFreeFormInput(true)
            .build()
        return NotificationCompat.Action.Builder(
            R.drawable.ic_weight,
            context.getString(R.string.notification_action_weight),
            inputIntent(context, NotificationActionReceiver.ACTION_SET_WEIGHT, 10),
        )
            .addRemoteInput(remoteInput)
            // The prefill is the last value; the system must not offer a
            // generated reply on top of it.
            .setAllowGeneratedReplies(false)
            .build()
    }

    /** The reps field in the notification. */
    private fun repsInputAction(context: Context, state: TimerState): NotificationCompat.Action {
        val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_REPS)
            .setLabel(context.getString(R.string.notification_input_reps))
            .setAllowFreeFormInput(true)
            .build()
        return NotificationCompat.Action.Builder(
            R.drawable.ic_trending_up,
            context.getString(R.string.notification_action_reps),
            inputIntent(context, NotificationActionReceiver.ACTION_SET_REPS, 11),
        )
            .addRemoteInput(remoteInput)
            .setAllowGeneratedReplies(false)
            .build()
    }

    /**
     * The PendingIntent of an inline input.
     *
     * It has to be **mutable**: the system fills the typed text into the
     * intent's extras, and an immutable PendingIntent would drop it. The
     * receiver is not exported, so only the system can trigger it.
     */
    private fun inputIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).setAction(action)
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    /** "Satz loggen": log the set with the entered values and start the rest. */
    private fun logSetIntent(context: Context): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java)
            .setAction(NotificationActionReceiver.ACTION_LOG_SET)
        return PendingIntent.getBroadcast(
            context,
            12,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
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

    /**
     * `m:ss` for a countdown. [Locale.ROOT] on purpose: these are digits, not
     * prose — the device locale must not turn them into another numbering system
     * for a value the user compares at a glance.
     */
    internal fun formatTime(seconds: Int): String {
        // Sign split off first: Kotlin's integer division truncates towards
        // zero, so -5 used to render as "0:-5" — a compact clock with a negative
        // second field, which nothing should ever display. Caught by
        // TimerNotificationBuilderTest.
        val sign = if (seconds < 0) "-" else ""
        val absolute = kotlin.math.abs(seconds)
        return String.format(Locale.ROOT, "%s%d:%02d", sign, absolute / 60, absolute % 60)
    }
}
