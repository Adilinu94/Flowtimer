package com.flowtimer.sensor.domain

import com.flowtimer.sensor.domain.calibration.CalibrationController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.PI
import kotlin.math.sin

/**
 * Geraete-Crash 2026-12-05 (echter M5Stick + Handy): BLE-Samples werden auf
 * dem Collector-Thread in die Controller-Puffer geschrieben, waehrend
 * finishStage() auf dem Main-Thread dieselbe ArrayList iterierte ->
 * ConcurrentModificationException in axisAnalysis beim Tippen auf WEITER.
 *
 * Dieser Test simuliert genau das: ein Hintergrund-Thread fuettert Samples,
 * waehrend der Haupt-Thread wiederholt die Einzel-Rep-Stufe auswertet und
 * die Live-Getter liest. Vor dem Fix loest das reproduzierbar eine CME aus;
 * danach muessen alle Zugriffe ueber Snapshots laufen.
 */
class CalibrationConcurrencyTest {
    private val rnd = Random(7)

    private fun sample(
        ts: Long,
        gx: Double,
    ): SensorSample =
        SensorSample(
            timestampMs = ts,
            ax = 0.004 * rnd.nextGaussian(),
            ay = 0.004 * rnd.nextGaussian(),
            az = 1.0 + 0.004 * rnd.nextGaussian(),
            // Gleicher Bias (1,0,0) + Rauschen wie in CalibrationAxisTest.
            gx = gx + 1.0 + 0.4 * rnd.nextGaussian(),
            gy = 0.4 * rnd.nextGaussian(),
            gz = 0.4 * rnd.nextGaussian(),
        )

    /** 3 s Ruhe (besteht das Ruhe-Gate wie im Axis-Test). */
    private fun restSamples(): List<SensorSample> =
        (0 until 150).map { sample(20L * it, 0.0) }

    /** 1 s Ruhe + eine Zwei-Phasen-Rep auf X + 1 s Ruhe. */
    private fun motionCycle(): List<SensorSample> {
        val out = ArrayList<SensorSample>()
        var ts = 0L
        fun next(gx: Double) {
            ts += 20L
            out += sample(ts, gx)
        }
        repeat(50) { next(0.0) }
        val n1 = 54
        val n2 = 66
        for (k in 0 until n1) next(70.0 * sin(PI * (k + 0.5) / n1))
        for (k in 0 until n2) next(-70.0 * n1 / n2 * sin(PI * (k + 0.5) / n2))
        repeat(50) { next(0.0) }
        return out
    }

    @Test
    fun `finishStage waehrend parallel gefuettert wird wirft nicht und schliesst die Stufe ab`() {
        val controller = CalibrationController(sampleRateHz = 50.0)
        controller.start()
        restSamples().forEach { controller.onSample(it) }
        assertEquals(null, controller.finishStage())
        assertEquals(CalibrationController.Stage.SINGLE_REP, controller.stage)

        val cycle = motionCycle()
        val stop = AtomicBoolean(false)
        val feeder =
            Thread {
                var i = 0
                while (!stop.get()) {
                    controller.onSample(cycle[i])
                    i = (i + 1) % cycle.size
                }
            }
        feeder.start()
        try {
            var successes = 0
            repeat(40) {
                // Feeder sammelt Bewegung in bufA; Haupt-Thread liest live
                // und wertet die Stufe aus — genau die Geraete-Race.
                Thread.sleep(10)
                assertNotNull(controller.liveRepEstimate)
                assertTrue(controller.bufferedSampleCount >= 0)
                controller.liveRestGate
                controller.finishStage()
                if (controller.stage == CalibrationController.Stage.KNOWN_SET) {
                    successes++
                    controller.redoFrom(CalibrationController.Stage.SINGLE_REP)
                }
            }
            assertTrue("mindestens ein erfolgreicher Stufenabschluss", successes > 0)
        } finally {
            stop.set(true)
            feeder.join(5_000)
        }
    }
}
