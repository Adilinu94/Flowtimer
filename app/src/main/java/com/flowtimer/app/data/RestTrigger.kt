package com.flowtimer.app.data

/**
 * Which event starts the rest countdown.
 *
 * PICK_UP (the zero-tap default): lifting the phone after a set logs the set
 * and starts the rest. PUT_DOWN: setting the phone down starts it instead.
 * MANUAL: motion never drives the cycle — the "Satz loggen" button logs the
 * set and starts the rest, so the sensors stay off entirely (no wake-ups, no
 * wake lock, no battery cost).
 *
 * Persisted by name in DataStore (never by ordinal — reordering the entries
 * must not silently remap a user's choice).
 */
enum class RestTrigger {
    PICK_UP,
    PUT_DOWN,
    MANUAL,
}
