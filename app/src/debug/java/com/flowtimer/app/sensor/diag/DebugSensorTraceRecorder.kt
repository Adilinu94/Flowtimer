package com.flowtimer.app.sensor.diag

import android.content.Context
import com.flowtimer.app.sensor.RepCountResult
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Debug-only JSONL trace writer (plan §10.2).
 *
 * Armed exclusively via the `sensor_trace_debug` SharedPreferences flag
 * (`enabled=true`) — debug builds are debuggable, so the flag can be set
 * with `run-as` without shipping any release-visible switch. Files live
 * app-privately in `filesDir/sensor-traces/`, are size-capped per set and
 * rotated to the newest [MAX_FILES]. The full BLE address never appears:
 * only the last-four-hex short label is written.
 */
class DebugSensorTraceRecorder(private val context: Context) : SensorTraceRecorder {
    private val prefs
        get() = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val enabled: Boolean
        get() = prefs.getBoolean(KEY_ENABLED, false)

    override fun setEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    override fun recordSet(result: RepCountResult) {
        if (!enabled) return
        val trace = result.trace ?: return
        synchronized(lock) {
            runCatching {
                val dir = traceDir()
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
                val tokenHash = Integer.toHexString(result.key.set.setToken.hashCode())
                val file = File(dir, "set-$stamp-$tokenHash.jsonl")
                val first = trace.samples.firstOrNull()
                file.bufferedWriter().use { writer ->
                    writer.write(
                        buildString {
                            append("{\"formatVersion\":1")
                            append(",\"receivedAtEpochMs\":").append(System.currentTimeMillis())
                            append(",\"firstDeviceTimeMs\":").append(first?.timestampMs ?: 0L)
                            append(",\"protocolVersion\":").append(first?.protocolVersion ?: 0)
                            append(",\"deviceLabel\":\"")
                                .append(trace.deviceId.filter { it.isLetterOrDigit() }.takeLast(4).uppercase())
                                .append('"')
                            append(",\"profileRevision\":").append(result.key.profileRevision)
                            append(",\"setTokenHash\":\"").append(tokenHash).append('"')
                            append("}\n")
                        },
                    )
                    var bytes = file.length()
                    for (sample in trace.samples) {
                        if (bytes > MAX_FILE_BYTES) break
                        val line =
                            buildString {
                                append("{\"t\":").append(sample.timestampMs)
                                append(",\"ax\":").append(sample.ax)
                                append(",\"ay\":").append(sample.ay)
                                append(",\"az\":").append(sample.az)
                                append(",\"gx\":").append(sample.gx)
                                append(",\"gy\":").append(sample.gy)
                                append(",\"gz\":").append(sample.gz)
                                append(",\"q\":\"").append(sample.timingQuality.name).append("\"}\n")
                            }
                        writer.write(line)
                        bytes += line.length
                    }
                    val diagnostics = result.diagnostics
                    writer.write(
                        buildString {
                            append("{\"summary\":true")
                            append(",\"counted\":").append(result.countedReps)
                            append(",\"quality\":\"").append(result.signalQuality.name).append('"')
                            append(",\"abortReason\":")
                                .append(result.abortReason?.name?.let { "\"$it\"" } ?: "null")
                            append(",\"rateHz\":").append(diagnostics?.measuredSampleRateHz ?: 0.0)
                            append(",\"gaps\":").append(diagnostics?.largeGapCount ?: 0)
                            append(",\"rejections\":").append(diagnostics?.totalRejections ?: 0)
                            append(",\"unknownTemplateReps\":").append(diagnostics?.unknownTemplateReps ?: 0)
                            append("}\n")
                        },
                    )
                }
                rotate(dir)
            }
        }
    }

    override fun clearTraces() {
        synchronized(lock) {
            traceDir().listFiles()?.forEach { it.delete() }
        }
    }

    private fun traceDir(): File = File(context.filesDir, "sensor-traces").apply { mkdirs() }

    private fun rotate(dir: File) {
        val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
        files.take((files.size - MAX_FILES).coerceAtLeast(0)).forEach { it.delete() }
    }

    companion object {
        private const val PREFS_NAME = "sensor_trace_debug"
        private const val KEY_ENABLED = "enabled"
        private const val MAX_FILE_BYTES = 5L * 1024 * 1024
        private const val MAX_FILES = 10
        private val lock = Any()
    }
}

/** Debug factory (release source set provides the no-op twin). */
object SensorTraceRecorders {
    fun create(context: Context): SensorTraceRecorder = DebugSensorTraceRecorder(context)
}
