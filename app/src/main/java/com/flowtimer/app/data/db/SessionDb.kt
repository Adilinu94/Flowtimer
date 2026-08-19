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
 * Flowtimer database — schema v2 (Phase 11): the training-tracking model
 * (exercises/set_logs/sessions/session_sets/targets). v1 rest-timing data
 * is discarded via destructive migration (Bauplan §2, decision 4).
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
    version = 2,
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
