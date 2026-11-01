package com.flowtimer.app.data.db

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.TargetEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import com.flowtimer.app.sensor.data.CalibrationProfileEntity

/**
 * Flowtimer database — schema v11: the training-tracking model
 * (exercises/set_logs/sessions/session_sets/targets/calibration_profiles)
 * plus rest_tracks for the rest-music library.
 *
 * v8 adds calibration_profiles (BLE rep counter, B-11) and repSource/sensorReps
 * columns on session_sets (T-5.2).
 *
 * v9 rebuilds calibration_profiles with a foreign key on exercises
 * (ON DELETE CASCADE), so deleting an exercise no longer leaves orphan
 * calibration rows behind, and reconciles pre-existing duplicate
 * ACTIVE/CANDIDATE statuses down to the newest revision (261026-2A).
 *
 * v10 adds rest_tracks (Rest-Musik-Bibliothek, Bauplan §6). The table is
 * purely additive: the migration is a plain CREATE TABLE plus the
 * lastPlayedAt index, nothing existing moves.
 *
 * v11 adds the `envelope` blob to rest_tracks (editor zoom waveform). Plain
 * ADD COLUMN with an empty default.
 */
@Database(
    entities = [
        ExerciseEntity::class,
        SetLogEntity::class,
        WorkoutSessionEntity::class,
        SessionSetEntity::class,
        TargetEntity::class,
        CalibrationProfileEntity::class,
        RestTrackEntity::class,
    ],
    version = 11,
    exportSchema = true,
)
abstract class FlowtimerDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun setLogDao(): SetLogDao
    abstract fun sessionDao(): WorkoutSessionDao
    abstract fun targetDao(): TargetDao
    abstract fun calibrationProfileDao(): com.flowtimer.app.sensor.data.CalibrationProfileDao
    abstract fun restTrackDao(): RestTrackDao

    companion object {
        fun build(context: Context): FlowtimerDatabase =
            Room.databaseBuilder(context, FlowtimerDatabase::class.java, "flowtimer.db")
                .addMigrations(*FLOWTIMER_MIGRATIONS)
                // Only the pre-v3 schemas may be wiped; v3+ have real
                // migrations, so a missing path must fail loudly instead of
                // silently deleting the user's history. dropAllTables = true
                // because v1 shipped a `sets` table that no longer exists in
                // the current model — without it that orphan would survive.
                .fallbackToDestructiveMigrationFrom(true, 1, 2)
                .build()
    }
}
