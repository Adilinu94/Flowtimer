package com.flowtimer.sensor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * Plan §7.5 (Raten-Invarianz): dieselbe synthetische Rep bei 30/50/100 Hz
 * muss gleich zählen und gegen dasselbe Template matchen. Schlägt dieser
 * Test fehl, wäre die Fenstergewinnung zeitbasiert zu korrigieren — die
 * gespeicherten 64 Template-Bins bleiben in jedem Fall unverändert.
 */
class RateInvariantTemplateTest {
    /** 6 Reps à 2.4 s (Sinus-Lappen ±70) plus Ruhe an beiden Enden. */
    private fun samplesAt(rateHz: Double): List<SensorSample> {
        val out = ArrayList<SensorSample>()
        var ts = 0L
        val dt = (1_000.0 / rateHz).toLong()
        fun push(gx: Double) {
            out += SensorSample(ts, 0.0, 0.0, 1.0, gx + 1.0, 0.0, 0.0)
            ts += dt
        }
        repeat((1.5 * rateHz).toInt()) { push(0.0) }
        repeat(6) {
            val n1 = (1.08 * rateHz).toInt()
            val n2 = (1.32 * rateHz).toInt()
            for (k in 0 until n1) push(70.0 * sin(PI * (k + 0.5) / n1))
            for (k in 0 until n2) push(-70.0 * n1 / n2 * sin(PI * (k + 0.5) / n2))
        }
        repeat((2.0 * rateHz).toInt()) { push(0.0) }
        return out
    }

    /** Template: eine positive Sinushalbwelle (Form der Peak-Fenster). */
    private fun template(): List<Double> = (0 until 54).map { 70.0 * sin(PI * (it + 0.5) / 54.0) }

    @Test
    fun `gleiche rep bei 30 50 und 100 hz zaehlt gleich und matcht das template`() {
        for (rate in listOf(30.0, 50.0, 100.0)) {
            val pipeline =
                ExerciseEnginePipeline(
                    ExerciseEngineConfig(
                        sampleRateHz = rate,
                        rotationAxis = listOf(1.0, 0.0, 0.0),
                        gyroBias = listOf(1.0, 0.0, 0.0),
                        detectionThreshold = 32.0,
                        expectedDurationMs = 2_400.0,
                        expectedProminence = 110.0,
                        hasValidCalibration = true,
                    ),
                )
            pipeline.setTemplate(template())
            for (s in samplesAt(rate)) {
                pipeline.processSample(s.timestampMs, s.gx, s.gy, s.gz, s.ax, s.ay, s.az)
            }
            assertEquals("Rate $rate Hz", 6, pipeline.repCount.value)
            assertTrue(
                "Rate $rate Hz: keine Template-Ablehnung erwartet, war ${pipeline.rejectionCountsSnapshot}",
                (pipeline.rejectionCountsSnapshot[RepRejectionReason.TEMPLATE_MATCH] ?: 0) == 0,
            )
        }
    }
}
