package com.flowtimer.app.data.db

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.room3.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Guards the migration chain. Before real migrations existed the database used
 * `fallbackToDestructiveMigration`, so every schema bump silently deleted the
 * user's whole training history — these tests exist to keep that from coming
 * back unnoticed.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = InstrumentationRegistry.getInstrumentation(),
        file = InstrumentationRegistry.getInstrumentation().targetContext
            .getDatabasePath("migration-test.db"),
        driver = BundledSQLiteDriver(),
        databaseClass = FlowtimerDatabase::class,
    )

    /** v3 -> v4: goals survive the deadline-model removal, targetReps defaults to 0. */
    @Test
    fun migrate3To4_keepsGoals() = runTest {
        helper.createDatabase(3).use { db ->
            db.execSQL(
                """
                INSERT INTO targets (id, exerciseId, targetKg, startKg, startDateMs, weeks)
                VALUES ('t1', 'ex1', 120.0, 80.0, 1700000000000, 12)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(4, listOf(MIGRATION_3_4)).use { db ->
            val row = db.prepare("SELECT id, exerciseId, targetKg, targetReps, startKg FROM targets")
            assertThat(row.step()).isTrue()
            assertThat(row.getText(0)).isEqualTo("t1")
            assertThat(row.getText(1)).isEqualTo("ex1")
            assertThat(row.getDouble(2)).isEqualTo(120.0)
            assertThat(row.getInt(3)).isEqualTo(0)
            assertThat(row.getDouble(4)).isEqualTo(80.0)
            assertThat(row.step()).isFalse()
            row.close()
        }
    }

    /** v4 -> v5: the two session indices exist and no session data is lost. */
    @Test
    fun migrate4To5_addsSessionIndices() = runTest {
        helper.createDatabase(4).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions (id, dateMs, endedAt, status, name, durationSec, totalSets, volumeKg, prs)
                VALUES ('s1', 1700000000000, 1700000600000, 'COMPLETED', 'Push', 600, 5, 2400.0, 1)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(5, listOf(MIGRATION_4_5)).use { db ->
            assertThat(db.indexNames("sessions"))
                .containsAtLeast("index_sessions_dateMs", "index_sessions_endedAt")

            val row = db.prepare("SELECT id, name FROM sessions")
            assertThat(row.step()).isTrue()
            assertThat(row.getText(0)).isEqualTo("s1")
            assertThat(row.getText(1)).isEqualTo("Push")
            row.close()
        }
    }

    /**
     * The full chain v3 -> v5 in one run. This is the case that breaks when a
     * migration is missing from FLOWTIMER_MIGRATIONS, which is exactly how the
     * destructive fallback used to get re-triggered.
     */
    @Test
    fun migrate3To5_wholeChain() = runTest {
        helper.createDatabase(3).use { db ->
            db.execSQL(
                """
                INSERT INTO targets (id, exerciseId, targetKg, startKg, startDateMs, weeks)
                VALUES ('t1', 'ex1', 100.0, 60.0, 1700000000000, 8)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO sessions (id, dateMs, endedAt, status, name, durationSec, totalSets, volumeKg, prs)
                VALUES ('s1', 1700000000000, 1700000600000, 'COMPLETED', 'Pull', 600, 4, 1800.0, 0)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(5, FLOWTIMER_MIGRATIONS.toList()).use { db ->
            val target = db.prepare("SELECT targetKg, targetReps FROM targets WHERE id = 't1'")
            assertThat(target.step()).isTrue()
            assertThat(target.getDouble(0)).isEqualTo(100.0)
            assertThat(target.getInt(1)).isEqualTo(0)
            target.close()

            val session = db.prepare("SELECT name FROM sessions WHERE id = 's1'")
            assertThat(session.step()).isTrue()
            assertThat(session.getText(0)).isEqualTo("Pull")
            session.close()

            assertThat(db.indexNames("sessions"))
                .containsAtLeast("index_sessions_dateMs", "index_sessions_endedAt")
        }
    }

    private fun SQLiteConnection.indexNames(table: String): List<String> {
        val names = mutableListOf<String>()
        prepare("PRAGMA index_list('$table')").use { stmt ->
            val nameColumn = stmt.getColumnNames().indexOf("name")
            while (stmt.step()) {
                names += stmt.getText(if (nameColumn >= 0) nameColumn else 1)
            }
        }
        return names
    }
}
