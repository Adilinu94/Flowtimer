package com.flowtimer.app.data

/**
 * Where the end-of-rest signal comes from.
 *
 * - [SYSTEM]: one chime at the end of the rest, the sound the user picked
 *   in the system ringtone picker (or the default).
 * - [ANNOUNCEMENT]: the remaining time is spoken during the rest — one
 *   minute, thirty seconds and a countdown from ten. The spoken countdown
 *   replaces the end chime: it *is* the end signal.
 *
 * Stored by name, never by ordinal (a new mode in the middle must not
 * silently remap what a user picked).
 */
enum class SoundMode {
    SYSTEM,
    ANNOUNCEMENT,
}
