package com.flowtimer.app.data.db

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.TargetEntity
import com.flowtimer.app.entity.WorkoutSessionEntity

/**
 * Flowtimer database — schema v3 (v2 custom exercises): the
 * training-tracking model (exercises/set_logs/sessions/session_sets/
 * targets). Exercises are user-created (no seeded library); v1 rest-timing
 * and the v2 seeded library are discarded via destructive migration.
 *
 * Room 3 namespace: imports are androidx.room3.* (04-05 convention).
 */
@Database(
    entities = [
        ExerciseEntity::class,
        SetLogEntity::class,
        WorkoutSessionEntity::class,
        SessionSetEntity::class,
        TargetEntity::class,
    ],
    version = 4,
    exportSchema = true,
)
abstract class FlowtimerDatabase : RoomDatabase() {
    abstract fun exerciseDao(): ExerciseDao
    abstract fun setLogDao(): SetLogDao
    abstract fun sessionDao(): WorkoutSessionDao
    abstract fun targetDao(): TargetDao

    companion object {
        fun build(context: Context): FlowtimerDatabase =
            Room.databaseBuilder(context, FlowtimerDatabase::class.java, "flowtimer.db")
                .fallbackToDestructiveMigration(true)
                .build()
    }
}
