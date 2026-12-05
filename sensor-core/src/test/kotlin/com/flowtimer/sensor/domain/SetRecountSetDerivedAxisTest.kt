package com.flowtimer.sensor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

/**
 * VZ-R (plan §7.3): die Nachzählung projiziert auf die satzeigene dominante
 * Achse (PCA), nicht auf die Profilachse. Eine absichtlich orthogonal
 * falsche Profilachse darf die Zweitmeinung nicht blind machen; eine
 * wechselnde Achse (niedrige Varianz) muss die Confidence deckeln.
 */
class SetRecountSetDerivedAxisTest {
    private val bias = listOf(1.0, 0.0, 0.0)

    @Test
    fun `orthogonale profilachse - nachzaehlung zaehlt trotzdem korrekt`() {
        val t = trace(seed = 3, reps = 10)
        // Profilachse absichtlich orthogonal zur Signalachse (gx):
        val wrongAxis = listOf(0.0, 1.0, 0.0)
        val result = SetRecount.count(t.toSamples(), wrongAxis, bias, liveCount = 0)!!
        assertEquals(t.truth, result.count)
        assertTrue("Einachsig synthetisch: Varianzanteil muss ~1 sein", result.setAxisVarianceShare > 0.9)
    }

    @Test
    fun `wechselnde achse pro rep - niedrige varianz deckelt confidence auf LOW`() {
        // Jede Rep rotiert auf einer anderen Raumachse (x/y/z im Wechsel):
        // die dominante Satzachse trägt nur ~1/3 der Varianz.
        val samples = rotatingAxisSamples()
        val result = SetRecount.count(samples, listOf(1.0, 0.0, 0.0), bias, liveCount = 9)!!
        assertTrue(
            "varianceShare=${result.setAxisVarianceShare} muss klein sein",
            result.setAxisVarianceShare < SetRecount.MIN_SET_AXIS_VARIANCE_SHARE,
        )
        assertEquals(SetRecount.Confidence.LOW, result.confidence)
    }

    @Test
    fun `unvollstaendige endrep zaehlt nicht`() {
        val t = trace(seed = 1, reps = 10)
        // Lead 1.5 s + 9 volle Reps à 2.4 s + halbe Rep (nur konzentrisch).
        val cutMs = 1_500L + 9 * 2_400L + 1_200L
        val truncated = t.toSamples().takeWhile { it.timestampMs < cutMs }
        val result = SetRecount.count(truncated, listOf(1.0, 0.0, 0.0), bias, liveCount = 0)!!
        assertEquals(9, result.count)
    }

    /** 9 Reps à 2.4 s bei 50 Hz, Achse zykliert x → y → z, Sinus-Lappen ±70. */
    private fun rotatingAxisSamples(): List<SensorSample> {
        val out = ArrayList<SensorSample>()
        var ts = 0L
        fun push(gx: Double, gy: Double, gz: Double) {
            out += SensorSample(ts, 0.0, 0.0, 1.0, gx + 1.0, gy, gz)
            ts += 20L
        }
        repeat(75) { push(0.0, 0.0, 0.0) } // 1.5 s Ruhe
        for (rep in 0 until 9) {
            val axis = rep % 3
            val n1 = 54 // 1.08 s konzentrisch
            val n2 = 66 // 1.32 s exzentrisch
            for (k in 0 until n1) {
                val v = 70.0 * sin(PI * (k + 0.5) / n1)
                push(if (axis == 0) v else 0.0, if (axis == 1) v else 0.0, if (axis == 2) v else 0.0)
            }
            for (k in 0 until n2) {
                val v = -70.0 * n1 / n2 * sin(PI * (k + 0.5) / n2)
                push(if (axis == 0) v else 0.0, if (axis == 1) v else 0.0, if (axis == 2) v else 0.0)
            }
        }
        repeat(100) { push(0.0, 0.0, 0.0) }
        return out
    }
}
