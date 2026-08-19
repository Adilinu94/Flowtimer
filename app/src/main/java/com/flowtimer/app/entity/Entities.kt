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

/** Exercise library row — seeded from assets/exercises.json (~991). */
@Entity(
    tableName = "exercises",
    indices = [Index("muscle")],
)
data class ExerciseEntity(
    @PrimaryKey val id: String,
    val name: String,          // English exercise name
    val muscle: String,        // Chest/Back/Legs/Shoulders/Arms/Core/Glutes
    val equipment: String,
    val level: String,         // Beginner/Intermediate/Advanced
    val target: String,        // target muscle (display)
    val secondaryMuscles: String,
    val reps: String,          // default rep target ("8", "10", "12")
    val mediaId: String?,
    val cues: String,          // English form cues, "||"-joined
    val hasGif: Boolean = false,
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
@Entity(tableName = "sessions")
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
)

/** Weight goal for one exercise (kept from GetFitPro, lower priority). */
@Entity(tableName = "targets", indices = [Index("exerciseId")])
data class TargetEntity(
    @PrimaryKey val id: String,
    val exerciseId: String,
    val targetKg: Double,
    val startKg: Double,
    val startDateMs: Long,
    val weeks: Int,
)
