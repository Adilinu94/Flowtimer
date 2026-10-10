package com.flowtimer.app.data

import android.content.Context
import androidx.core.content.edit

/**
 * Synchronous mirror of the dark-mode preference, for the launch theme only
 * (design/V4-UMBAU.md §3.5).
 *
 * The real preference lives in DataStore (`TimerPreferences.darkMode`), which is
 * asynchronous by design — but the launch theme must be chosen *before*
 * `super.onCreate()` / `setTheme()` in [com.flowtimer.app.MainActivity], i.e.
 * before any coroutine can have completed. Without a synchronous source the app
 * could only guess, and it guessed "light": every cold start painted a
 * light-blue window and then switched to the dark UI.
 *
 * This is a cache, not a second truth:
 *  * [FlowtimerApp] seeds it from DataStore on every process start
 *    (`LaunchTheme.seed`), so it self-corrects even if it were ever wrong.
 *  * Every write to the preference goes through [setDark] as well.
 *
 * Plain `SharedPreferences` is used on purpose: it is read on the main thread
 * once per process and holds a single boolean.
 */
object LaunchTheme {

    private const val PREFS_NAME = "flowtimer_launch"
    private const val KEY_DARK = "dark_mode"

    /**
     * Whether the launch window should be dark.
     *
     * Defaults to `true` when the mirror is missing: v3 is Dark-First, so this
     * is the same default `TimerPreferences.darkMode` uses, and it means the
     * very first launch after installing cannot flash the wrong scheme.
     */
    fun isDark(context: Context): Boolean =
        prefs(context).getBoolean(KEY_DARK, true)

    /** Mirrors the preference for the next launch. */
    fun setDark(context: Context, dark: Boolean) {
        prefs(context).edit { putBoolean(KEY_DARK, dark) }
    }

    /** Called once per process start with the authoritative DataStore value. */
    fun seed(context: Context, dark: Boolean) = setDark(context, dark)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
