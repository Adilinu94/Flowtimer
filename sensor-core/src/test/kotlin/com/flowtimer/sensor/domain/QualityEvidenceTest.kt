package com.flowtimer.sensor.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * VZ-E (plan §7.2): fehlende Template-Evidenz ist ehrlich UNKNOWN — sie wird
 * weder als perfekte Korrelation gewertet (alter Bug: `correlation = 1.0`)
 * noch in den Template-Pool aufgenommen, und sie bleibt von einer echten
 * Korrelation von 0.0 unterscheidbar.
 */
class QualityEvidenceTest {
    private val scorer = QualityScorer(expectedProminence = 100.0, expectedDurationMs = 1_000.0)

    @Test
    fun `perfekte uebrige evidenz ohne template wird akzeptiert, aber als UNKNOWN markiert`() {
        val result = scorer.score(correlation = null, prominence = 100.0, durationMs = 1_000, durationRatio = 0.5)
        assertTrue(result.accepted)
        assertEquals(TemplateEvidence.UNKNOWN, result.templateEvidence)
        // Neutraler Anzeigewert — niemals die alte Fake-1.0-Korrelation.
        assertEquals(0.5, result.correlationScore, 1e-9)
        assertEquals(1.0, result.score, 1e-9)
    }

    @Test
    fun `schlechte rom-tempo-symmmetrie ohne template wird abgelehnt`() {
        val result = scorer.score(correlation = null, prominence = 10.0, durationMs = 3_000, durationRatio = 0.9)
        assertFalse(result.accepted)
        assertEquals(TemplateEvidence.UNKNOWN, result.templateEvidence)
    }

    @Test
    fun `echte korrelation 0-0 bleibt von unbekannt unterscheidbar`() {
        val unknown = scorer.score(correlation = null, prominence = 100.0, durationMs = 1_000, durationRatio = 0.5)
        val zero = scorer.score(correlation = 0.0, prominence = 100.0, durationMs = 1_000, durationRatio = 0.5)
        assertEquals(TemplateEvidence.UNKNOWN, unknown.templateEvidence)
        assertFalse(zero.templateEvidence == TemplateEvidence.UNKNOWN)
        // Gleiche übrige Evidenz, aber schlechtere Gesamtbewertung als UNKNOWN:
        // die 0.0 ist ein echtes (schlechtes) Messergebnis, kein fehlendes.
        assertTrue(zero.score < unknown.score)
        assertEquals(0.5, zero.correlationScore, 1e-9)
    }

    @Test
    fun `unbekannte rep betritt den template-pool nicht`() {
        val matcher = TemplateMatcher(poolSize = 3)
        val counter =
            RepCounter(
                peakDetector = PeakDetector(threshold = 32.5, expectedDurationMs = 1_400.0),
                templateMatcher = matcher,
                phaseValidator = PhaseValidator(),
                qualityScorer = QualityScorer(expectedProminence = 340.0, expectedDurationMs = 1_400.0),
            )
        // Zwei volle Zyklen (12/12/8, Amplitude 200) wie in RepPipelineTest.
        fun fullCycle(): List<Double> =
            (1..12).map { 200.0 * it / 12.0 } +
                (1..12).map { 200.0 - 400.0 * it / 12.0 } +
                (1..8).map { -200.0 + 200.0 * it / 8.0 }
        val samples = fullCycle() + List(40) { 0.0 } + fullCycle() + List(20) { 0.0 }
        var counted = 0
        samples.forEachIndexed { i, v ->
            val frame =
                ProcessedFrame(
                    timestampMs = i * 20L,
                    rawGp = v,
                    filteredGp = v,
                    smoothedGp = v,
                    envelope = kotlin.math.abs(v),
                    isSettled = true,
                )
            val result = counter.process(frame)
            if (result.repCounted) {
                counted++
                assertEquals(TemplateEvidence.UNKNOWN, result.templateEvidence)
            }
        }
        assertEquals(2, counted)
        assertEquals("UNKNOWN-Reps dürfen den Pool nicht füttern", 0, matcher.poolCount)
    }
}
