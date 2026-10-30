package com.flowtimer.app.sensor.data

import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.ProfileStatus
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.RepSignalKind
import com.flowtimer.sensor.domain.TemplateMatcher

/**
 * Export-/Import-Format für Kalibrierprofile (261026-2A).
 *
 * Eine Zeile, Semikolon-getrennt, kein JSON — dasselbe Feldlayout, das Fusion
 * in seinem DataStore ablegt (dort `DataStoreCalibrationProfileRepository`).
 * Ein Profil lässt sich damit zwischen den beiden Apps übertragen, ohne dass
 * eine Bibliothek dazwischen muss.
 *
 * Geschrieben wird immer v6 (19 Felder). Gelesen werden v6, v5 (16) und
 * v4 (15): v5 kannte die drei B3-Schwellen noch nicht, v4 zusätzlich kein
 * [CalibrationProfile.accelThreshold]. Fehlende Felder bekommen exakt die
 * Defaults, mit denen die Live-Pipeline vorher lief — niemand muss neu
 * kalibrieren, und das Zählverhalten alter Profile ändert sich nicht still.
 *
 * Der Blob enthält **keine** Übungs- oder Geräte-ID. Wer ihn importiert, bindet
 * ihn explizit an eine existierende Übung und ein Gerät; es gibt keine
 * erfundene Fusion-ID-Zuordnung.
 *
 * Kein Teil-Reparieren: ein einziges unlesbares Token lehnt den ganzen Blob ab.
 * Ein halb gelesenes Profil wäre schlimmer als gar keins, weil es die
 * Wiederholungszählung mit falschen Parametern treiben würde.
 */
object CalibrationProfileCodec {

    /** v6: 19 Felder, aktuelle Flowtimer-Form. */
    const val V6_FIELD_COUNT = 19

    /** v5: 16 Felder, kannte die drei B3-Schwellen noch nicht. */
    const val V5_FIELD_COUNT = 16

    /** v4: 15 Felder, zusätzlich ohne `accelThreshold`. */
    const val V4_FIELD_COUNT = 15

    /** v4/v5 lesen ohne die B3-Felder: die bisherigen Code-Defaults. */
    const val LEGACY_TEMPLATE_THRESHOLD = 0.7
    const val LEGACY_MIN_QUALITY_SCORE = 0.55
    const val LEGACY_DTW_BAND = 8

    /** v4 las ohne `accelThreshold`; 0.0 heißt „Accel-Kanal nicht kalibriert". */
    const val LEGACY_ACCEL_THRESHOLD = 0.0

    /**
     * Serialisiert als v6. Ein Profil, das die gemeinsame Prüfung nicht
     * besteht, wird nicht geschrieben — ein kaputter Blob wäre im Export
     * nicht mehr von einem guten zu unterscheiden.
     */
    fun encode(profile: CalibrationProfile): String {
        validateProfile(profile)
        return buildString {
            append(profile.schemaVersion)
            append(';')
            append(profile.engineVersion.name)
            append(';')
            append(profile.signalKind.name)
            append(';')
            append(profile.rotationAxis.joinToString(","))
            append(';')
            append(profile.gyroBias.joinToString(","))
            append(';')
            append(profile.repTemplate.joinToString(","))
            append(';')
            append(profile.expectedProminence)
            append(';')
            append(profile.qualityScore)
            append(';')
            append(profile.detectionThreshold)
            append(';')
            append(profile.noiseFloor)
            append(';')
            append(profile.expectedDurationMs)
            append(';')
            append(profile.revision)
            append(';')
            append(profile.parentRevision ?: NO_PARENT)
            append(';')
            append(profile.status.name)
            append(';')
            append(profile.validatedSetCount)
            append(';')
            append(profile.accelThreshold)
            append(';')
            append(profile.templateThreshold)
            append(';')
            append(profile.minQualityScore)
            append(';')
            append(profile.dtwBand)
        }
    }

    /**
     * Liest einen Blob und bindet ihn an [exerciseId]/[deviceId]. Ein
     * abgelehnter Blob trägt den Grund, damit „neu kalibrieren" erklärbar ist,
     * statt einfach nichts anzuzeigen.
     */
    fun decode(raw: String, exerciseId: String, deviceId: String): CodecResult =
        try {
            CodecResult.Success(parse(raw, exerciseId, deviceId))
        } catch (e: ProfileValidationException) {
            CodecResult.Rejected(e.message ?: "profile rejected")
        }

    private fun parse(raw: String, exerciseId: String, deviceId: String): CalibrationProfile {
        if (raw.isEmpty()) throw ProfileValidationException("blob is empty")
        val parts = raw.split(';')
        val expectedSchema = when (parts.size) {
            V6_FIELD_COUNT -> CalibrationProfile.PROFILE_SCHEMA_VERSION
            V5_FIELD_COUNT -> SCHEMA_V5
            V4_FIELD_COUNT -> SCHEMA_V4
            else -> throw ProfileValidationException(
                "expected $V6_FIELD_COUNT, $V5_FIELD_COUNT or $V4_FIELD_COUNT fields, got ${parts.size}",
            )
        }
        val schema = parts[0].toIntOrReject("schemaVersion")
        if (schema != expectedSchema) {
            throw ProfileValidationException(
                "schemaVersion $schema does not match the ${parts.size}-field layout (expected $expectedSchema)",
            )
        }

        val profile = CalibrationProfile(
            exerciseId = exerciseId,
            deviceId = deviceId,
            rotationAxis = parts[3].toFiniteVector("rotationAxis", AXIS_COMPONENTS),
            gyroBias = parts[4].toFiniteVector("gyroBias", AXIS_COMPONENTS),
            repTemplate = parts[5].toFiniteVector("repTemplate", TemplateMatcher.TEMPLATE_LENGTH),
            expectedProminence = parts[6].toFiniteDoubleOrReject("expectedProminence"),
            qualityScore = parts[7].toFiniteDoubleOrReject("qualityScore"),
            // Der Blob trägt die alte Version; im Speicher ist ein gelesenes
            // Profil immer die aktuelle.
            schemaVersion = CalibrationProfile.PROFILE_SCHEMA_VERSION,
            engineVersion = parts[1].toEnumOrReject<RepEngineVersion>("engineVersion"),
            signalKind = parts[2].toEnumOrReject<RepSignalKind>("signalKind"),
            detectionThreshold = parts[8].toFiniteDoubleOrReject("detectionThreshold"),
            noiseFloor = parts[9].toFiniteDoubleOrReject("noiseFloor"),
            expectedDurationMs = parts[10].toFiniteDoubleOrReject("expectedDurationMs"),
            revision = parts[11].toIntOrReject("revision"),
            parentRevision = parts[12].toIntOrReject("parentRevision").takeIf { it >= 0 },
            status = parts[13].toEnumOrReject<ProfileStatus>("status"),
            validatedSetCount = parts[14].toIntOrReject("validatedSetCount"),
            accelThreshold = if (parts.size >= V5_FIELD_COUNT) {
                parts[15].toFiniteDoubleOrReject("accelThreshold")
            } else {
                LEGACY_ACCEL_THRESHOLD
            },
            templateThreshold = if (parts.size >= V6_FIELD_COUNT) {
                parts[16].toFiniteDoubleOrReject("templateThreshold")
            } else {
                LEGACY_TEMPLATE_THRESHOLD
            },
            minQualityScore = if (parts.size >= V6_FIELD_COUNT) {
                parts[17].toFiniteDoubleOrReject("minQualityScore")
            } else {
                LEGACY_MIN_QUALITY_SCORE
            },
            dtwBand = if (parts.size >= V6_FIELD_COUNT) {
                parts[18].toIntOrReject("dtwBand")
            } else {
                LEGACY_DTW_BAND
            },
        )
        validateProfile(profile)
        return profile
    }

    private const val SCHEMA_V5 = 5
    private const val SCHEMA_V4 = 4
    private const val NO_PARENT = -1
}

sealed interface CodecResult {
    data class Success(val profile: CalibrationProfile) : CodecResult
    data class Rejected(val reason: String) : CodecResult
}

/**
 * Zerlegt einen CSV-Vektor *ohne* Teilreparatur: ein einziges ungültiges Token
 * lehnt den ganzen Vektor ab. Das frühere `mapNotNull { toDoubleOrNull() }`
 * machte aus `"1,abc,3"` eine zweikomponentige Rotationsachse.
 */
internal fun String.toFiniteVector(field: String, expectedSize: Int): List<Double> {
    val parts = split(",")
    if (parts.size != expectedSize) {
        throw ProfileValidationException("$field: expected $expectedSize components, got ${parts.size}")
    }
    return parts.map { raw ->
        val value = raw.trim().toDoubleOrNull()
        if (value == null || !value.isFinite()) {
            throw ProfileValidationException("$field: '$raw' is not a finite double")
        }
        value
    }
}

// Whitespace um ein Token wird ignoriert - genau wie in [toFiniteVector].
// Kotlins toDoubleOrNull akzeptiert fuehrenden Whitespace, toIntOrNull keinen;
// ohne trim haengt das Verhalten also davon ab, welches Feld man liest.
internal fun String.toFiniteDoubleOrReject(field: String): Double {
    val token = trim()
    val value = token.toDoubleOrNull()
    if (value == null || !value.isFinite()) {
        throw ProfileValidationException("$field: '$token' is not a finite double")
    }
    return value
}

internal fun String.toIntOrReject(field: String): Int {
    val token = trim()
    return token.toIntOrNull()
        ?: throw ProfileValidationException("$field: '$token' is not an int")
}

internal inline fun <reified E : Enum<E>> String.toEnumOrReject(field: String): E =
    enumValues<E>().firstOrNull { it.name == this }
        ?: throw ProfileValidationException("$field: unknown value '$this'")

/** Rotationsachse und Gyro-Bias sind Dreiervektoren. */
internal const val AXIS_COMPONENTS = 3
