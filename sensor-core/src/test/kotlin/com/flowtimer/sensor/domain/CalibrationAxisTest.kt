package com.flowtimer.sensor.domain

import com.flowtimer.sensor.domain.calibration.CalibrationController
import com.flowtimer.sensor.domain.calibration.axisAnalysis
import com.flowtimer.sensor.domain.calibration.restStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import java.util.Random

/**
 * VZ-A (plan §7.4): die Endachse der Kalibrierung kommt aus dem bekannten
 * Satz (PCA über alle aktiven Vektoren), nicht aus der Einzel-Rep. Die
 * Einzel-Rep in diesem Test läuft absichtlich auf einer ANDEREN Achse als
 * der bekannte Satz — das Ergebnis muss die Satzachse tragen.
 */
class CalibrationAxisTest {
    private val rnd = Random(42)
    private var ts = 0L
    private val buf = ArrayList<SensorSample>()

    private fun s(gx: Double, gy: Double, gz: Double) {
        ts += 20L
        buf +=
            SensorSample(
                timestampMs = ts,
                ax = 0.004 * rnd.nextGaussian(),
                ay = 0.004 * rnd.nextGaussian(),
                az = 1.0 + 0.004 * rnd.nextGaussian(),
                // Bias (1, 0, 0) + kleines deterministisches Rauschen.
                gx = gx + 1.0 + 0.4 * rnd.nextGaussian(),
                gy = gy + 0.4 * rnd.nextGaussian(),
                gz = gz + 0.4 * rnd.nextGaussian(),
            )
    }

    private fun restInto(seconds: Double) {
        repeat((seconds * 50).toInt()) { s(0.0, 0.0, 0.0) }
    }

    /** [count] Zwei-Phasen-Reps entlang [axis] (Einheitsvektor) mit Tempo [tempoS]. */
    private fun repsInto(axis: DoubleArray, count: Int, tempoS: Double = 2.4) {
        val n1 = (tempoS * 0.45 * 50).toInt()
        val n2 = (tempoS * 0.55 * 50).toInt()
        repeat(count) {
            for (k in 0 until n1) {
                val v = 70.0 * sin(PI * (k + 0.5) / n1)
                s(v * axis[0], v * axis[1], v * axis[2])
            }
            for (k in 0 until n2) {
                val v = -70.0 * n1 / n2 * sin(PI * (k + 0.5) / n2)
                s(v * axis[0], v * axis[1], v * axis[2])
            }
            repeat(8) { s(0.0, 0.0, 0.0) }
        }
    }

    /** Sammelt die Samples des Blocks und spielt sie in den Controller. */
    private fun stage(controller: CalibrationController, block: () -> Unit) {
        val from = buf.size
        block()
        buf.subList(from, buf.size).forEach { controller.onSample(it) }
    }

    @Test
    fun `endachse kommt aus dem bekannten satz, nicht aus der einzel-rep`() {
        val controller = CalibrationController(sampleRateHz = 50.0)
        controller.start()

        stage(controller) { restInto(3.0) }
        assertEquals("Ruhe muss durchgehen", null, controller.finishStage())

        // Einzel-Rep auf der X-Achse (nur provisorisch).
        stage(controller) {
            restInto(1.0)
            repsInto(doubleArrayOf(1.0, 0.0, 0.0), 1)
        }
        assertEquals(null, controller.finishStage())

        // Bekannter Satz auf gedrehter Achse B = (0.6, 0.8, 0). Ruhe an den
        // Raendern wie im Wizard (signalMeta liest die Baseline aus 1 s an
        // beiden Pufferenden).
        val axisB = doubleArrayOf(0.6, 0.8, 0.0)
        stage(controller) {
            restInto(1.0)
            repsInto(axisB, 5)
            restInto(1.5)
        }
        assertEquals(null, controller.finishStage())

        // Langsamer Satz auf B.
        stage(controller) {
            restInto(1.0)
            repsInto(axisB, 3, tempoS = 3.6)
            restInto(1.5)
        }
        assertEquals(null, controller.finishStage())

        val result = controller.finalize()
        assertNotNull("Sweep muss mit der Satzachse aufgehen", result)
        result!!
        val dot =
            (result.rotationAxis[0] * axisB[0] + result.rotationAxis[1] * axisB[1] + result.rotationAxis[2] * axisB[2]) /
                sqrt(result.rotationAxis.sumOf { it * it })
        assertTrue(
            "Endachse muss die Satzachse B sein (dot=$dot, axis=${result.rotationAxis})",
            dot > 0.9,
        )
        assertTrue("varianceShare muss hoch sein", result.axisVarianceShare > 0.4)
        assertEquals(result.axisVarianceShare, result.review!!.axisVarianceShare, 1e-9)
    }

    /**
     * Geraete-Befund 2026-12-05: Handling vor/nach der Einzel-Rep (Stick
     * aufnehmen, Tippen) darf t0 nicht auf die Gesamtspanne aufblaehen —
     * sonst findet der Sweep (Refraktor 0,35–0,75 × t0) nie nSoll und die
     * Kalibrierung scheitert auf echter Hardware. t0 muss aus dem
     * Rep-Segment selbst kommen (~2,4 s), nicht aus der Puffer-Spanne (~16 s).
     */
    @Test
    fun `t0 kommt aus dem rep-segment, nicht aus handling davor und danach`() {
        buf.clear()
        ts = 0L
        restInto(2.0)
        val restSamples = buf.toList()

        fun handling(seconds: Double) {
            val n = (seconds * 50).toInt()
            for (k in 0 until n) {
                s(0.0, 0.0, 25.0 * sin(2 * PI * 0.5 * k / 50.0))
            }
        }

        handling(6.0)
        restInto(1.0)
        repsInto(doubleArrayOf(1.0, 0.0, 0.0), 1)
        restInto(1.0)
        handling(6.0)

        val rest = restStats(restSamples, 50.0)
        val res = axisAnalysis(buf, rest, 50.0)
        assertNotNull(res)
        val spanS = buf.size / 50.0
        assertTrue("Fixture muss eine lange Gesamtspanne haben (span=$spanS)", spanS > 12.0)
        assertTrue(
            "t0 muss das Rep-Segment sein, nicht die Spanne (t0=${res!!.t0}, span=$spanS)",
            res.t0 in 1.8..3.4,
        )
    }
}
