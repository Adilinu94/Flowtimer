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
     * v5 -> v6: the German muscle labels become stable keys, and — the part
     * that actually matters — **no exercise row is lost or left half-migrated**.
     */
    @Test
    fun migrate5To6_translatesMuscleLabels() = runTest {
        helper.createDatabase(5).use { db ->
            db.execSQL(
                "INSERT INTO exercises (id, name, muscle) VALUES ('e1', 'Bankdrücken', 'Brust')",
            )
            db.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e2', 'Kreuzheben', 'Rücken')",
            )
            db.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e3', 'Kniebeuge', 'Beine')",
            )
            // A value the mapping does not know must survive verbatim — it is
            // better to show an unclassified muscle than to guess or blank it.
            db.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e4', 'Curl', 'Unbekannt')",
            )
        }

        helper.runMigrationsAndValidate(6, listOf(MIGRATION_5_6)).use { db ->
            val expected = mapOf(
                "e1" to "CHEST",
                "e2" to "BACK",
                "e3" to "LEGS",
                "e4" to "Unbekannt",
            )
            expected.forEach { (id, muscle) ->
                val stmt = db.prepare("SELECT muscle FROM exercises WHERE id = '$id'")
                assertThat(stmt.step()).isTrue()
                assertThat(stmt.getText(0)).isEqualTo(muscle)
                stmt.close()
            }

            // The index on the migrated column still exists and is still valid.
            assertThat(db.indexNames("exercises")).contains("index_exercises_muscle")
        }
    }

    /**
     * v6 -> v7: the additive note column. Two things have to hold — an existing
     * session keeps its aggregates and reads as "no note", and a session that
     * was written with a note keeps it. An `ADD COLUMN` that forgot the
     * `NOT NULL DEFAULT ''` would make every pre-v7 row unreadable.
     */
    @Test
    fun migrate6To7_addsNoteWithoutTouchingHistory() = runTest {
        helper.createDatabase(6).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions (id, dateMs, endedAt, status, name, durationSec, totalSets, volumeKg, prs)
                VALUES ('s1', 1700000000000, 1700000600000, 'COMPLETED', 'Push', 720, 6, 2400.0, 2)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(7, listOf(MIGRATION_6_7)).use { db ->
            val row = db.prepare("SELECT note, totalSets, volumeKg, prs FROM sessions WHERE id = 's1'")
            assertThat(row.step()).isTrue()
            assertThat(row.getText(0)).isEqualTo("")
            assertThat(row.getInt(1)).isEqualTo(6)
            assertThat(row.getDouble(2)).isEqualTo(2400.0)
            assertThat(row.getInt(3)).isEqualTo(2)
            row.close()
        }
    }

    /**
     * v7 -> v8: the BLE rep counter table appears and `session_sets` gains
     * `repSource` / `sensorReps`. Both columns are additive with defaults, so a
     * pre-v8 set must keep its numbers and read as a manually counted set
     * instead of disappearing or landing on `NULL` reps.
     */
    @Test
    fun migrate7To8_keepsSetsAndBackfillsRepColumns() = runTest {
        helper.createDatabase(7).use { db ->
            db.execSQL(
                """
                INSERT INTO sessions (id, dateMs, endedAt, status, name, durationSec, totalSets, volumeKg, prs, note)
                VALUES ('s1', 1700000000000, 1700000600000, 'COMPLETED', 'Push', 600, 1, 800.0, 0, '')
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO session_sets (
                    sessionId, exerciseId, name, setIndex, weightKg, reps, dateMs,
                    restTargetSeconds, restActualSeconds, overtimeSeconds, trigger, isPr
                ) VALUES ('s1', 'ex1', 'Bankdrücken', 0, 80.0, 10, 1700000000000, 120, 120, 0, 'COUNTDOWN', 0)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(8, listOf(MIGRATION_7_8)).use { db ->
            val row = db.prepare(
                "SELECT name, weightKg, reps, repSource, sensorReps IS NULL FROM session_sets",
            )
            assertThat(row.step()).isTrue()
            assertThat(row.getText(0)).isEqualTo("Bankdrücken")
            assertThat(row.getDouble(1)).isEqualTo(80.0)
            assertThat(row.getInt(2)).isEqualTo(10)
            assertThat(row.getText(3)).isEqualTo("MANUAL")
            assertThat(row.getInt(4)).isEqualTo(1)
            row.close()

            db.prepare("SELECT COUNT(*) FROM calibration_profiles").use { stmt ->
                assertThat(stmt.step()).isTrue()
                assertThat(stmt.getInt(0)).isEqualTo(0)
            }
        }
    }

    /**
     * v8 -> v9: `calibration_profiles` is rebuilt with a cascading foreign key
     * on `exercises`. Three things have to survive the rebuild:
     *
     * - provenance — `rowId`, `revision` and `parentRevision` stay as they were,
     *   a gap in the parent chain is not silently repaired;
     * - integrity — a profile whose exercise no longer exists cannot satisfy
     *   the new key and must be dropped rather than abort the migration;
     * - determinism — the old schema allowed several ACTIVE rows per
     *   exercise/device; the newest revision keeps the status, the rest become
     *   RETIRED so the append-only history stays readable.
     *
     * The training journal is not part of this rebuild and must be untouched.
     */
    @Test
    fun migrate8To9_addsExerciseForeignKeyAndReconcilesDuplicates() = runTest {
        helper.createDatabase(8).use { db ->
            db.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e1', 'Bankdrücken', 'CHEST')")

            // rev2 and rev3 are both ACTIVE — the duplicate the old schema tolerated.
            db.insertProfile(rowId = 11, exerciseId = "e1", revision = 1, status = "RETIRED")
            db.insertProfile(rowId = 12, exerciseId = "e1", revision = 2, status = "ACTIVE", parentRevision = 1)
            db.insertProfile(rowId = 13, exerciseId = "e1", revision = 3, status = "ACTIVE", parentRevision = 2)
            // A second device carries its own duplicate CANDIDATE pair and must be
            // reconciled independently of dev1.
            db.insertProfile(rowId = 14, exerciseId = "e1", deviceId = "dev2", revision = 1, status = "CANDIDATE")
            db.insertProfile(rowId = 15, exerciseId = "e1", deviceId = "dev2", revision = 2, status = "CANDIDATE", parentRevision = 1)
            // Orphan from a pre-v9 exercise deletion.
            db.insertProfile(rowId = 16, exerciseId = "ghost", revision = 1, status = "ACTIVE")

            db.execSQL(
                """
                INSERT INTO sessions (id, dateMs, endedAt, status, name, durationSec, totalSets, volumeKg, prs, note)
                VALUES ('s1', 1700000000000, 1700000600000, 'COMPLETED', 'Push', 600, 1, 800.0, 1, 'leicht')
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO session_sets (
                    sessionId, exerciseId, name, setIndex, weightKg, reps, dateMs,
                    restTargetSeconds, restActualSeconds, overtimeSeconds, trigger, isPr,
                    repSource, sensorReps
                ) VALUES ('s1', 'e1', 'Bankdrücken', 0, 80.0, 10, 1700000000000, 120, 120, 0, 'COUNTDOWN', 1, 'SENSOR', 10)
                """.trimIndent(),
            )
            db.execSQL(
                """
                INSERT INTO set_logs (exerciseId, weightKg, reps, dateMs, isPr)
                VALUES ('e1', 80.0, 10, 1700000000000, 1)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(9, listOf(MIGRATION_8_9)).use { db ->
            val profiles = mutableListOf<String>()
            db.prepare(
                "SELECT rowId, exerciseId, revision, status FROM calibration_profiles ORDER BY rowId",
            ).use { stmt ->
                while (stmt.step()) {
                    profiles += "${stmt.getLong(0)}:${stmt.getText(1)}:${stmt.getInt(2)}:${stmt.getText(3)}"
                }
            }
            assertThat(profiles).containsExactly(
                "11:e1:1:RETIRED",
                "12:e1:2:RETIRED",
                "13:e1:3:ACTIVE",
                "14:e1:1:RETIRED",
                "15:e1:2:CANDIDATE",
            ).inOrder()

            // The parent chain is copied verbatim, gaps and all.
            val chain = db.prepare("SELECT parentRevision IS NULL, parentRevision FROM calibration_profiles WHERE rowId = 13")
            assertThat(chain.step()).isTrue()
            assertThat(chain.getInt(0)).isEqualTo(0)
            assertThat(chain.getInt(1)).isEqualTo(2)
            chain.close()

            val fk = db.foreignKeys("calibration_profiles").single()
            assertThat(fk.table).isEqualTo("exercises")
            assertThat(fk.from).isEqualTo("exerciseId")
            assertThat(fk.to).isEqualTo("id")
            assertThat(fk.onDelete).isEqualTo("CASCADE")

            assertThat(db.indexNames("calibration_profiles")).containsAtLeast(
                "index_calibration_profiles_exerciseId",
                "index_calibration_profiles_deviceId",
                "index_calibration_profiles_exerciseId_deviceId_revision",
            )

            val set = db.prepare("SELECT reps, repSource, sensorReps FROM session_sets WHERE sessionId = 's1'")
            assertThat(set.step()).isTrue()
            assertThat(set.getInt(0)).isEqualTo(10)
            assertThat(set.getText(1)).isEqualTo("SENSOR")
            assertThat(set.getInt(2)).isEqualTo(10)
            set.close()

            val session = db.prepare("SELECT name, note, prs FROM sessions WHERE id = 's1'")
            assertThat(session.step()).isTrue()
            assertThat(session.getText(0)).isEqualTo("Push")
            assertThat(session.getText(1)).isEqualTo("leicht")
            assertThat(session.getInt(2)).isEqualTo(1)
            session.close()

            db.prepare("SELECT COUNT(*) FROM set_logs").use { stmt ->
                assertThat(stmt.step()).isTrue()
                assertThat(stmt.getInt(0)).isEqualTo(1)
            }
        }
    }

    /**
     * v9 -> v10: the rest-music library appears additively. No calibration row
     * may move or change, and the new table starts empty because nothing has
     * been imported yet.
     */
    @Test
    fun migrate9To10_addsEmptyRestTrackLibrary() = runTest {
        helper.createDatabase(9).use { db ->
            db.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e1', 'Bankdrücken', 'CHEST')")
            db.insertProfile(rowId = 1, exerciseId = "e1", revision = 4, status = "ACTIVE", parentRevision = 3)
        }

        helper.runMigrationsAndValidate(10, listOf(MIGRATION_9_10)).use { db ->
            assertThat(db.indexNames("rest_tracks")).contains("index_rest_tracks_lastPlayedAt")

            db.prepare("SELECT COUNT(*) FROM rest_tracks").use { stmt ->
                assertThat(stmt.step()).isTrue()
                assertThat(stmt.getInt(0)).isEqualTo(0)
            }

            val profile = db.prepare("SELECT rowId, exerciseId, revision, status FROM calibration_profiles")
            assertThat(profile.step()).isTrue()
            assertThat(profile.getLong(0)).isEqualTo(1)
            assertThat(profile.getText(1)).isEqualTo("e1")
            assertThat(profile.getInt(2)).isEqualTo(4)
            assertThat(profile.getText(3)).isEqualTo("ACTIVE")
            assertThat(profile.step()).isFalse()
            profile.close()
        }
    }

    /**
     * v10 -> v11: an analysed row keeps every value and gains an empty
     * envelope; the app re-analyses it because its version is outdated.
     */
    @Test
    fun migrate10To11_addsEmptyEnvelope() = runTest {
        helper.createDatabase(10).use { db ->
            db.execSQL(
                """
                INSERT INTO rest_tracks (
                    id, title, fileName, durationMs, waveform, dropsMsCsv, primaryDropMs,
                    gain, analysisVersion, createdAt, lastPlayedAt
                ) VALUES (1, 'Song', '1.mp3', 200000, x'0100', '45200,118300', 118300, 1.2, 2, 5, 0)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(11, listOf(MIGRATION_10_11)).use { db ->
            val row = db.prepare(
                "SELECT dropsMsCsv, primaryDropMs, analysisVersion, length(envelope) FROM rest_tracks",
            )
            assertThat(row.step()).isTrue()
            assertThat(row.getText(0)).isEqualTo("45200,118300")
            assertThat(row.getLong(1)).isEqualTo(118300)
            assertThat(row.getInt(2)).isEqualTo(2)
            assertThat(row.getInt(3)).isEqualTo(0)
            assertThat(row.step()).isFalse()
            row.close()
        }
    }

    /**
     * The full chain v3 -> v11 in one run. This is the case that breaks when a
     * migration is missing from FLOWTIMER_MIGRATIONS, which is exactly how the
     * destructive fallback used to get re-triggered.
     */
    @Test
    fun migrate3To11_wholeChain() = runTest {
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
            db.execSQL(
                """
                INSERT INTO session_sets (
                    sessionId, exerciseId, name, setIndex, weightKg, reps, dateMs,
                    restTargetSeconds, restActualSeconds, overtimeSeconds, trigger, isPr
                ) VALUES ('s1', 'ex1', 'Klimmzug', 0, 20.0, 8, 1700000000000, 180, 185, 5, 'COUNTDOWN', 0)
                """.trimIndent(),
            )
        }

        helper.runMigrationsAndValidate(11, FLOWTIMER_MIGRATIONS.toList()).use { db ->
            val target = db.prepare("SELECT targetKg, targetReps FROM targets WHERE id = 't1'")
            assertThat(target.step()).isTrue()
            assertThat(target.getDouble(0)).isEqualTo(100.0)
            assertThat(target.getInt(1)).isEqualTo(0)
            target.close()

            val session = db.prepare("SELECT name, note FROM sessions WHERE id = 's1'")
            assertThat(session.step()).isTrue()
            assertThat(session.getText(0)).isEqualTo("Pull")
            assertThat(session.getText(1)).isEqualTo("")
            session.close()

            // A set that predates three schema bumps still reads correctly and
            // acquired its rep-source defaults on the way.
            val set = db.prepare("SELECT name, reps, repSource, sensorReps IS NULL FROM session_sets")
            assertThat(set.step()).isTrue()
            assertThat(set.getText(0)).isEqualTo("Klimmzug")
            assertThat(set.getInt(1)).isEqualTo(8)
            assertThat(set.getText(2)).isEqualTo("MANUAL")
            assertThat(set.getInt(3)).isEqualTo(1)
            set.close()

            assertThat(db.indexNames("sessions"))
                .containsAtLeast("index_sessions_dateMs", "index_sessions_endedAt")

            db.foreignKeys("calibration_profiles").single().let { fk ->
                assertThat(fk.table).isEqualTo("exercises")
                assertThat(fk.onDelete).isEqualTo("CASCADE")
            }

            assertThat(db.indexNames("rest_tracks")).contains("index_rest_tracks_lastPlayedAt")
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

    private fun SQLiteConnection.foreignKeys(table: String): List<ForeignKey> {
        val keys = mutableListOf<ForeignKey>()
        prepare("PRAGMA foreign_key_list('$table')").use { stmt ->
            val names = stmt.getColumnNames()
            fun column(name: String, fallback: Int) =
                names.indexOf(name).takeIf { it >= 0 } ?: fallback
            while (stmt.step()) {
                keys += ForeignKey(
                    table = stmt.getText(column("table", 2)),
                    from = stmt.getText(column("from", 3)),
                    to = stmt.getText(column("to", 4)),
                    onDelete = stmt.getText(column("on_delete", 6)),
                )
            }
        }
        return keys
    }

    /**
     * Writes a v8-shaped calibration row straight to SQL. The columns are
     * literals on purpose: this test must not depend on the entity or the
     * repository, only on the schema the migration is supposed to copy.
     */
    private fun SQLiteConnection.insertProfile(
        rowId: Long,
        exerciseId: String,
        revision: Int,
        status: String,
        parentRevision: Int? = null,
        deviceId: String = "dev1",
    ) {
        val template = (0 until 64).joinToString(",") { (it / 64.0).toString() }
        execSQL(
            """
            INSERT INTO calibration_profiles (
                rowId, exerciseId, deviceId, revision, parentRevision, status,
                validatedSetCount, schemaVersion, engineVersion, signalKind,
                rotationAxis, gyroBias, repTemplate, expectedProminence, qualityScore,
                detectionThreshold, noiseFloor, expectedDurationMs, accelThreshold,
                templateThreshold, minQualityScore, dtwBand, updatedAtMs
            ) VALUES (
                $rowId, '$exerciseId', '$deviceId', $revision, ${parentRevision?.toString() ?: "NULL"}, '$status',
                0, 1, 'v1', 'GYRO_MAGNITUDE',
                '0.0,0.0,1.0', '0.0,0.0,0.0', '$template',
                1.0, 0.9, 0.5, 0.1, 900.0, 0.2, 0.85, 0.6, 8, 1700000000000
            )
            """.trimIndent(),
        )
    }

    private data class ForeignKey(
        val table: String,
        val from: String,
        val to: String,
        val onDelete: String,
    )
}
