package com.flowtimer.app.sensor

import com.flowtimer.sensor.domain.SetTrace

/**
 * App-scoped, bounded hand-off of set traces from the counter to the
 * (shadow) learner (plan §8.5).
 *
 * The recorder's learning payload deliberately carries NO raw trace: the
 * queue stays tiny and the recorder loop never waits for replay work. The
 * trace itself lives here, keyed by [RepResultKey], from the moment the
 * counter stops until exactly one of: the learner takes it, the result
 * expires, the pending proposal is discarded, or everything is wiped.
 *
 * NOTE on consume(): `RepCounterController.consume()` does NOT clear the
 * store. Consumption happens at commit time, i.e. BEFORE the learner can
 * read — clearing there would make every trace vanish before learning.
 * Ownership instead passes through the store until take/expiry/discard.
 */
class TraceStore(private val maxEntries: Int = DEFAULT_MAX_ENTRIES) {
    private val lock = Any()
    private val traces = LinkedHashMap<RepResultKey, SetTrace>()

    fun put(key: RepResultKey, trace: SetTrace) =
        synchronized(lock) {
            traces.remove(key)
            traces[key] = trace
            while (traces.size > maxEntries) {
                traces.remove(traces.keys.first())
            }
        }

    /** Removes and returns the trace (learner take), or null when absent/expired. */
    fun take(key: RepResultKey): SetTrace? = synchronized(lock) { traces.remove(key) }

    fun peek(key: RepResultKey): SetTrace? = synchronized(lock) { traces[key] }

    fun remove(key: RepResultKey) {
        synchronized(lock) { traces.remove(key) }
    }

    fun clear() =
        synchronized(lock) {
            traces.clear()
        }

    fun removeForExercise(exerciseId: String) =
        synchronized(lock) {
            traces.keys.removeAll { it.set.exerciseId == exerciseId }
        }

    fun removeForDevice(deviceId: String) =
        synchronized(lock) {
            traces.keys.removeAll { it.deviceId == deviceId }
        }

    val size: Int
        get() = synchronized(lock) { traces.size }

    companion object {
        const val DEFAULT_MAX_ENTRIES = 8
    }
}
