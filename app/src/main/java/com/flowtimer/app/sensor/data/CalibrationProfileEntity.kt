package com.flowtimer.app.sensor.data

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import com.flowtimer.app.entity.ExerciseEntity

/**
 * Persistierte Kalibrierungsrevision pro Übung + Gerät (B-11).
 *
 * `revision` ist append-only Identität: eine neue Revision bekommt immer eine
 * Nummer über dem Maximum der *gesamten* Historie inklusive RETIRED, damit ein
 * Rollback keine Nummer wiederverwendet. Der Fremdschlüssel auf [ExerciseEntity]
 * räumt Profile weg, sobald ihre Übung gelöscht wird — vorher blieben sie als
 * Waisen liegen.
 */
@Entity(
    tableName = "calibration_profiles",
    foreignKeys = [
        ForeignKey(
            entity = ExerciseEntity::class,
            parentColumns = ["id"],
            childColumns = ["exerciseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("exerciseId"),
        Index("deviceId"),
        Index(value = ["exerciseId", "deviceId", "revision"], unique = true),
    ],
)
data class CalibrationProfileEntity(
    @androidx.room3.PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val exerciseId: String,
    val deviceId: String,
    val revision: Int,
    val parentRevision: Int?,
    val status: String, // ACTIVE | CANDIDATE | RETIRED
    val validatedSetCount: Int,
    val schemaVersion: Int,
    val engineVersion: String, // V1_CURRENT | V2_RELIABLE
    val signalKind: String, // SIGNED_GYRO_PROJECTION | ...
    val rotationAxis: String, // "x,y,z"
    val gyroBias: String, // "x,y,z"
    val repTemplate: String, // "v,v,v,..." (64 Werte)
    val expectedProminence: Double,
    val qualityScore: Double,
    val detectionThreshold: Double, // theta in deg/s
    val noiseFloor: Double,
    val expectedDurationMs: Double,
    val accelThreshold: Double, // 0.0 = nicht kalibriert
    val templateThreshold: Double,
    val minQualityScore: Double,
    val dtwBand: Int,
    val updatedAtMs: Long,
)
