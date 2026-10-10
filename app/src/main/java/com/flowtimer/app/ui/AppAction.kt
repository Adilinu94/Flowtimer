package com.flowtimer.app.ui

/**
 * The intent action strings shared by `shortcuts.xml`, the activity and the
 * quick-settings tile. Top-level (not in the companion) because enum entry
 * constructors are evaluated before the companion is initialised.
 */
const val ACTION_START_FREE_TRAINING = "com.flowtimer.app.action.START_FREE_TRAINING"
const val ACTION_OPEN_SETTINGS = "com.flowtimer.app.action.OPEN_SETTINGS"

/**
 * Entry points that arrive from outside the app — the static launcher
 * shortcuts and the quick-settings tile (V4 §3.6).
 *
 * Kept as a tiny enum instead of raw intent actions so the activity does the
 * parsing once and `AppRoot` only has to answer "what was asked for". The
 * alternative — composables reading `Intent` extras — would put Android intent
 * plumbing in the middle of the navigation state.
 */
enum class AppAction(val action: String) {
    /**
     * Start a free training. If a previous session exists, it is resumed with
     * the last-logged exercise so the tap actually starts something; with no
     * history there is nothing sensible to start, so the app just opens on the
     * exercise picker.
     */
    StartFreeTraining(ACTION_START_FREE_TRAINING),

    /** Open the settings overlay directly. */
    OpenSettings(ACTION_OPEN_SETTINGS),
    ;

    companion object {
        /** Maps the action strings from `shortcuts.xml` to the enum. */
        fun fromAction(action: String?): AppAction? =
            entries.firstOrNull { it.action == action }
    }
}
