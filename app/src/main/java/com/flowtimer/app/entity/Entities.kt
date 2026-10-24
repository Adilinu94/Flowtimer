package com.flowtimer.app.entity

import androidx.room3.Entity
import androidx.room3.ForeignKey
import androidx.room3.Index
import androidx.room3.PrimaryKey

/**
 * v2 schema (Phase 11). The v1 rest-timing tables (sessions/sets) are
 * replaced by the training-tracking model below; the database bumps to
 * version 2 with a destructive migration — old v1 rest data is discarded
 * by decision (Bauplan §2, migration).
 */

/** User-created exercise — name + muscle group only (v2 custom library). */
@Entity(
    tableName = "exercises",
    indices = [Index("muscle")],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val muscle: String,        // stable muscle key: CHEST/BACK/LEGS/SHOULDERS/ARMS/CORE/GLUTES (v6; was the German label before)
)

/** Canonical per-set log — the source for PRs and progress. */
@Entity(
    tableName = "set_logs",
    indices = [
        Index("exerciseId"),
        Index("dateMs"),
    ],
)
data class SetLogEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val exerciseId: String,
    val weightKg: Double,
    val reps: Int,
    val dateMs: Long,
    val isPr: Boolean = false,
)

/**
 * Workout session (history record) — written ahead at session start
 * (endedAt = null) and finalized with aggregates when it ends, so a
 * killed process never loses the workout (Flowtimer write-ahead pattern
 * carried over from v1; Bauplan §5 risk table).
 */
@Entity(
    tableName = "sessions",
    // dateMs: every history/dashboard query orders by it. endedAt: the
    // write-ahead recovery filters `endedAt IS NULL` on every app start.
    indices = [Index("dateMs"), Index("endedAt")],
)
data class WorkoutSessionEntity(
    @PrimaryKey val id: String,
    val dateMs: Long,          // epoch ms — session start
    val endedAt: Long?,        // null = open (ACTIVE)
    val status: String,        // ACTIVE | COMPLETED | RECOVERED
    val name: String,          // "Freies Training" or workout name
    val durationSec: Int,
    val totalSets: Int,
    val volumeKg: Double,      // weighted sets only (weight × reps)
    val prs: Int,
    // Free-text note (v7). Optional in the model on purpose: a note is
    // written by the user *after* the session ends, so the write-ahead insert
    // and the recovery path must not have to invent one.
    val note: String = "",
)

/**
 * Sets within a session — GetFitPro's weight/reps log unified with the
 * Flowtimer rest-timing heritage (rest target/actual/overtime + trigger).
 */
@Entity(
    tableName = "session_sets",
    foreignKeys = [
        ForeignKey(
            entity = WorkoutSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("exerciseId")],
)
data class SessionSetEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val sessionId: String,
    val exerciseId: String,
    val name: String,          // exercise-name snapshot
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val dateMs: Long,          // epoch ms — when the set was logged (recovery estimate)
    val restTargetSeconds: Int = 0,
    val restActualSeconds: Int = 0,
    val overtimeSeconds: Int = 0,
    val trigger: String = "MANUAL", // SENSOR | MANUAL
    val isPr: Boolean = false,
    val repSource: String = "MANUAL", // MANUAL | SENSOR | SENSOR_CORRECTED | SENSOR_UNUSABLE (T-5.2)
    val sensorReps: Int? = null,
)

/** Weight + reps goal for one exercise (no deadline — Bauplan #10). */
@Entity(tableName = "targets", indices = [Index("exerciseId")])
data class TargetEntity(
    @PrimaryKey val id: String,
    val exerciseId: String,
    val targetKg: Double,
    val targetReps: Int,
    val startKg: Double,
)
