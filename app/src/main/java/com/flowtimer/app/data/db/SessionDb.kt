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
 * Flowtimer database — schema v7: the training-tracking model
 * (exercises/set_logs/sessions/session_sets/targets). Exercises are
 * user-created (no seeded library). v6 stores `exercises.muscle` as a stable
 * key instead of a German label (V4 §2.4); v7 adds the optional free-text
 * `sessions.note`.
 *
 * Migrations: v3 onward migrate for real (see Migrations.kt) so an app update
 * never destroys the training history. Only v1/v2 remain destructive — they
 * predate the current data model and carry nothing worth keeping.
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
    version = 7,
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
