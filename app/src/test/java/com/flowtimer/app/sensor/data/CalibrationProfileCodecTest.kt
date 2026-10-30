package com.flowtimer.app.sensor.data

import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.ProfileStatus
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.RepSignalKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 261026-2A: das Export-/Import-Format für Kalibrierprofile.
 *
 * Der Codec ist die Grenze zwischen einem Blob, der von außen kommt, und einem
 * Profil, das die Zählpipeline treibt. Deshalb prüfen die Tests nicht nur den
 * Schönwetterfall, sondern vor allem, dass nichts halb gelesen wird: ein
 * einzelnes kaputtes Token muss den ganzen Blob ablehnen.
 */
class CalibrationProfileCodecTest {

    @Test
    fun `encode writes the documented v6 field order`() {
        val tokens = CalibrationProfileCodec.encode(validProfile()).split(";")

        assertEquals(
            listOf(
                "6", "V2_RELIABLE", "SIGNED_GYRO_PROJECTION",
                "1.0,0.0,0.0", "0.01,-0.02,0.0", TEMPLATE_CSV,
                "42.0", "0.9", "18.5", "1.25", "2600.0",
                "3", "2", "ACTIVE", "1",
                "0.16", "0.7", "0.55", "8",
            ),
            tokens,
        )
    }

    @Test
    fun `a v6 profile survives an encode decode round trip`() {
        val profile = validProfile()

        val result = CalibrationProfileCodec.decode(
            CalibrationProfileCodec.encode(profile),
            profile.exerciseId,
            profile.deviceId,
        )

        assertEquals(profile, decoded(result))
    }

    @Test
    fun `a v6 fixture in the Fusion layout decodes`() {
        val profile = decoded(CalibrationProfileCodec.decode(v6Fields().joinToString(";"), EXERCISE, DEVICE))

        assertEquals(RepEngineVersion.V2_RELIABLE, profile.engineVersion)
        assertEquals(RepSignalKind.SIGNED_GYRO_PROJECTION, profile.signalKind)
        assertEquals(listOf(1.0, 0.0, 0.0), profile.rotationAxis)
        assertEquals(42.0, profile.expectedProminence, 0.0)
        assertEquals(18.5, profile.detectionThreshold, 0.0)
        assertEquals(3, profile.revision)
        assertEquals(2, profile.parentRevision)
        assertEquals(ProfileStatus.ACTIVE, profile.status)
        assertEquals(0.16, profile.accelThreshold, 0.0)
        assertEquals(0.7, profile.templateThreshold, 0.0)
        assertEquals(0.55, profile.minQualityScore, 0.0)
        assertEquals(8, profile.dtwBand)
        assertEquals(CalibrationProfile.PROFILE_SCHEMA_VERSION, profile.schemaVersion)
    }

    @Test
    fun `a v5 blob keeps its accel threshold and gets the previous B3 defaults`() {
        val fields = v6Fields().take(CalibrationProfileCodec.V5_FIELD_COUNT).toMutableList()
        fields[0] = "5"

        val profile = decoded(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertEquals(0.16, profile.accelThreshold, 0.0)
        assertEquals(CalibrationProfileCodec.LEGACY_TEMPLATE_THRESHOLD, profile.templateThreshold, 0.0)
        assertEquals(CalibrationProfileCodec.LEGACY_MIN_QUALITY_SCORE, profile.minQualityScore, 0.0)
        assertEquals(CalibrationProfileCodec.LEGACY_DTW_BAND, profile.dtwBand)
    }

    @Test
    fun `a v4 blob has no accel threshold and says so`() {
        val fields = v6Fields().take(CalibrationProfileCodec.V4_FIELD_COUNT).toMutableList()
        fields[0] = "4"

        val profile = decoded(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertEquals(CalibrationProfileCodec.LEGACY_ACCEL_THRESHOLD, profile.accelThreshold, 0.0)
        assertTrue("0.0 must read as 'accel not calibrated'", !profile.accelVotingAvailable)
        assertEquals(CalibrationProfileCodec.LEGACY_DTW_BAND, profile.dtwBand)
    }

    @Test
    fun `decode binds the supplied exercise and device instead of inventing ids`() {
        val profile = decoded(
            CalibrationProfileCodec.decode(v6Fields().joinToString(";"), "exercise-uuid", "device-key"),
        )

        assertEquals("exercise-uuid", profile.exerciseId)
        assertEquals("device-key", profile.deviceId)
    }

    // --- Ablehnung ----------------------------------------------------------

    @Test
    fun `an empty blob is rejected`() {
        assertTrue(rejected(CalibrationProfileCodec.decode("", EXERCISE, DEVICE)).contains("empty"))
    }

    @Test
    fun `a schema number that does not match the field count is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[0] = "5"

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("schemaVersion 5"))
        assertTrue(reason, reason.contains("expected 6"))
    }

    @Test
    fun `a field count outside v4 to v6 is rejected rather than truncated`() {
        // 21 Felder wären ein Profil mit den experimentellen Ratio-Feldern. Es
        // darf nicht als v6 durchgehen und die Felder still verlieren.
        val fields = v6Fields().toMutableList()
        fields.add("0.5")
        fields.add("0.35")

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("got 21"))
    }

    @Test
    fun `a malformed axis token rejects the vector instead of shrinking it`() {
        val fields = v6Fields().toMutableList()
        fields[3] = "1.0,abc,0.0"

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("rotationAxis"))
        assertTrue(reason, reason.contains("abc"))
    }

    @Test
    fun `a truncated template is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[5] = (0 until 63).joinToString(",") { it.toDouble().toString() }

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("repTemplate"))
        assertTrue(reason, reason.contains("got 63"))
    }

    @Test
    fun `a non-finite number is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[6] = "NaN"

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("expectedProminence"))
    }

    @Test
    fun `an unknown enum value is rejected`() {
        val engine = v6Fields().toMutableList().also { it[1] = "V3_EXPERIMENTAL" }
        val signal = v6Fields().toMutableList().also { it[2] = "MAGIC" }
        val status = v6Fields().toMutableList().also { it[13] = "AKTIV" }

        assertTrue(rejected(CalibrationProfileCodec.decode(engine.joinToString(";"), EXERCISE, DEVICE)).contains("engineVersion"))
        assertTrue(rejected(CalibrationProfileCodec.decode(signal.joinToString(";"), EXERCISE, DEVICE)).contains("signalKind"))
        assertTrue(rejected(CalibrationProfileCodec.decode(status.joinToString(";"), EXERCISE, DEVICE)).contains("status"))
    }

    @Test
    fun `a blank bound exercise is rejected`() {
        val reason = rejected(CalibrationProfileCodec.decode(v6Fields().joinToString(";"), " ", DEVICE))

        assertTrue(reason, reason.contains("exerciseId is blank"))
    }

    @Test
    fun `a revision below one is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[11] = "0"
        fields[12] = "-1"

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("revision"))
    }

    @Test
    fun `a parent equal to the revision is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[12] = fields[11]

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("parentRevision equals revision"))
    }

    @Test
    fun `a quality score outside the unit interval is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[7] = "1.5"

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("qualityScore"))
    }

    @Test
    fun `a dtw band outside the template length is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[18] = "128"

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("dtwBand"))
    }

    @Test
    fun `a negative accel threshold is rejected`() {
        val fields = v6Fields().toMutableList()
        fields[15] = "-0.1"

        val reason = rejected(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertTrue(reason, reason.contains("accelThreshold"))
    }

    @Test
    fun `whitespace around tokens is ignored including inside vectors`() {
        val fields = v6Fields()
        fields[3] = " 1.0 , 0.0 , 0.0 "
        fields[6] = " 42.0 "
        fields[11] = " 3 "
        fields[14] = " 1 "

        val profile = decoded(CalibrationProfileCodec.decode(fields.joinToString(";"), EXERCISE, DEVICE))

        assertEquals(listOf(1.0, 0.0, 0.0), profile.rotationAxis)
        assertEquals(42.0, profile.expectedProminence, 0.0)
        assertEquals(3, profile.revision)
        assertEquals(1, profile.validatedSetCount)
    }

    @Test
    fun `encode refuses an invalid profile instead of writing a bad blob`() {
        val flat = validProfile().copy(repTemplate = List(64) { 1.0 })

        assertThrows(ProfileValidationException::class.java) {
            CalibrationProfileCodec.encode(flat)
        }
    }

    // --- Fixtures -----------------------------------------------------------

    private fun validProfile() = CalibrationProfile(
        exerciseId = EXERCISE,
        deviceId = DEVICE,
        rotationAxis = listOf(1.0, 0.0, 0.0),
        gyroBias = listOf(0.01, -0.02, 0.0),
        repTemplate = (0 until 64).map { it.toDouble() },
        expectedProminence = 42.0,
        qualityScore = 0.9,
        detectionThreshold = 18.5,
        noiseFloor = 1.25,
        expectedDurationMs = 2600.0,
        revision = 3,
        parentRevision = 2,
        status = ProfileStatus.ACTIVE,
        validatedSetCount = 1,
        accelThreshold = 0.16,
        templateThreshold = 0.7,
        minQualityScore = 0.55,
        dtwBand = 8,
    )

    /** Die v6-Form als veränderbare Tokenliste; ein Test kippt genau ein Feld. */
    private fun v6Fields(): MutableList<String> = mutableListOf(
        "6", "V2_RELIABLE", "SIGNED_GYRO_PROJECTION",
        "1.0,0.0,0.0", "0.01,-0.02,0.0", TEMPLATE_CSV,
        "42.0", "0.9", "18.5", "1.25", "2600.0",
        "3", "2", "ACTIVE", "1",
        "0.16", "0.7", "0.55", "8",
    )

    private fun decoded(result: CodecResult): CalibrationProfile {
        assertTrue("expected success, got $result", result is CodecResult.Success)
        return (result as CodecResult.Success).profile
    }

    private fun rejected(result: CodecResult): String {
        assertTrue("expected rejection, got $result", result is CodecResult.Rejected)
        return (result as CodecResult.Rejected).reason
    }

    private companion object {
        const val EXERCISE = "exercise-1"
        const val DEVICE = "AA:BB:CC:DD:EE:FF"

        /** 64 aufsteigende Werte — nicht konstant und exakt formatierbar. */
        val TEMPLATE_CSV: String = (0 until 64).joinToString(",") { it.toDouble().toString() }
    }
}
