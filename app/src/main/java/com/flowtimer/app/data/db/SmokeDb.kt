package com.flowtimer.app.data.db

import android.content.Context
import androidx.room3.Dao
import androidx.room3.Database
import androidx.room3.Entity
import androidx.room3.Insert
import androidx.room3.PrimaryKey
import androidx.room3.Query
import androidx.room3.Room
import androidx.room3.RoomDatabase
import kotlinx.coroutines.flow.Flow

/**
 * Throwaway smoke triple proving Room codegen under AGP 9.3.0 +
 * Kotlin 2.4.0 + KSP (04-05, Pitfall 7). Phase 5 replaces this with
 * the real session schema — Schema v1 restarts there with the real
 * entity.
 */
@Entity(tableName = "smoke_test")
data class SmokeTestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val createdAt: Long,
)

@Dao
interface SmokeTestDao {
    @Insert
    suspend fun insert(entity: SmokeTestEntity): Long

    @Query("SELECT * FROM smoke_test")
    fun observeAll(): Flow<List<SmokeTestEntity>>
}

@Database(entities = [SmokeTestEntity::class], version = 1, exportSchema = true)
abstract class SmokeDatabase : RoomDatabase() {
    abstract fun smokeTestDao(): SmokeTestDao

    companion object {
        fun build(context: Context): SmokeDatabase =
            Room.databaseBuilder(context, SmokeDatabase::class.java, "smoke_test.db").build()
    }
}
