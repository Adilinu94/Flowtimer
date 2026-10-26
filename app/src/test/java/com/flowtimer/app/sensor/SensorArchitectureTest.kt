package com.flowtimer.app.sensor

import java.io.File
import org.junit.Assert.*
import org.junit.Test

/** Production-source boundary check; comments and string literals have no authority. */
class SensorArchitectureTest {
    private fun root(): File = generateSequence(File(requireNotNull(System.getProperty("user.dir")))) { it.parentFile }
        .first { File(it, "app/src/main/java/com/flowtimer/app/sensor").isDirectory }
    private fun code(text: String) = text
        .replace(Regex("""/\*.*?\*/|//[^\n]*|"(?:\\.|[^"\\])*"""", RegexOption.DOT_MATCHES_ALL), "")
    @Test fun `sensor production code has no timer recording or training write authority`() {
        val forbidden = Regex("""TimerEngine|MotionDetector|SetCompleted|emitTrainingEvent|sessionDao\s*\(|setLogDao\s*\(|startRest\s*\(|TimerState""")
        val sources = File(root(), "app/src/main/java/com/flowtimer/app/sensor").walkTopDown().filter { it.extension == "kt" }.toList()
        assertTrue(sources.isNotEmpty())
        sources.forEach { assertFalse("forbidden authority in ${it.name}", forbidden.containsMatchIn(code(it.readText()))) }
    }
    @Test fun `timer state has no repetition fields and app has one event consumer`() {
        val service = File(root(), "app/src/main/java/com/flowtimer/app/service")
        val timerState = service.walkTopDown().first { it.name == "TimerState.kt" }.readText()
        assertFalse(Regex("countedReps|sensorReps|RepCountResult|PendingRepProposal").containsMatchIn(code(timerState)))
        val production = File(root(), "app/src/main/java").walkTopDown().filter { it.extension == "kt" }
            .joinToString("\n") { code(it.readText()) }
        assertEquals(1, Regex("""sessionEvents\.collect""").findAll(production).count())
    }
}
