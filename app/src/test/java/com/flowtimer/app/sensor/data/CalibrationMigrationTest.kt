package com.flowtimer.app.sensor.data

import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import com.flowtimer.app.data.db.MIGRATION_8_9
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 261026-2A: v8 -> v9 ohne Emulator.
 *
 * Der Test baut das v8-Schema mit den *exakten* DDL-Strings aus `8.json` auf,
 * füllt es mit Fixtures und lässt dann [MIGRATION_8_9] auf einer echten
 * SQLite-Verbindung laufen. Damit ist die Migration selbst der Prüfgegenstand
 * und nicht ein Nachbau davon — der instrumentierte `MigrationTest` bleibt
 * zusätzlich als Geräte-Gate bestehen.
 *
 * Kein `sqlite-bundled`: dessen JNI ist Android-only und fällt auf einer
 * Host-JVM mit `UnsatisfiedLinkError`. Robolectric bringt den Framework-Treiber
 * von sich aus mit.
 */
@RunWith(RobolectricTestRunner::class)
class CalibrationMigrationTest {

    private lateinit var connection: SQLiteConnection

    @Before
    fun setUp() {
        connection = AndroidSQLiteDriver().open(":memory:")
        connection.execSQL("PRAGMA foreign_keys = ON")
        connection.execSQL(V8_EXERCISES)
        connection.execSQL(V8_EXERCISES_INDEX)
        connection.execSQL(V8_CALIBRATION)
        connection.execSQL(V8_INDEX_EXERCISE)
        connection.execSQL(V8_INDEX_DEVICE)
        connection.execSQL(V8_INDEX_REVISION)
    }

    @After
    fun tearDown() {
        connection.close()
    }

    // --- Erhalt von Daten und Herkunft --------------------------------------

    @Test
    fun `migration preserves rowId revision and parent chain`() = runTest {
        insertExercise("e1")
        insertProfile(rowId = 7, exerciseId = "e1", revision = 3, parentRevision = 2, status = "ACTIVE")
        insertProfile(rowId = 9, exerciseId = "e1", revision = 2, parentRevision = 1, status = "RETIRED")
        insertProfile(rowId = 8, exerciseId = "e1", revision = 1, parentRevision = null, status = "RETIRED")

        MIGRATION_8_9.migrate(connection)

        val rows = read("SELECT rowId, revision, parentRevision, status FROM calibration_profiles ORDER BY revision") { st ->
            Quad(st.getLong(0), st.getLong(1), if (st.isNull(2)) null else st.getLong(2), st.getText(3))
        }
        assertEquals(3, rows.size)
        assertEquals(Quad(8L, 1L, null, "RETIRED"), rows[0])
        assertEquals(Quad(9L, 2L, 1L, "RETIRED"), rows[1])
        assertEquals(Quad(7L, 3L, 2L, "ACTIVE"), rows[2])
    }

    @Test
    fun `migration keeps every column value intact`() = runTest {
        insertExercise("e1")
        insertProfile(rowId = 1, exerciseId = "e1", revision = 1, parentRevision = null, status = "ACTIVE")

        MIGRATION_8_9.migrate(connection)

        val row = read(
            "SELECT deviceId, schemaVersion, engineVersion, signalKind, rotationAxis, repTemplate, " +
                "detectionThreshold, dtwBand, validatedSetCount, updatedAtMs FROM calibration_profiles",
        ) { st ->
            listOf(
                st.getText(0), st.getLong(1).toString(), st.getText(2), st.getText(3), st.getText(4),
                st.getText(5), st.getDouble(6).toString(), st.getLong(7).toString(),
                st.getLong(8).toString(), st.getLong(9).toString(),
            )
        }.single()
        assertEquals(DEVICE, row[0])
        assertEquals("6", row[1])
        assertEquals("V2_RELIABLE", row[2])
        assertEquals("SIGNED_GYRO_PROJECTION", row[3])
        assertEquals(AXIS, row[4])
        assertEquals("18.5", row[6])
        assertEquals("8", row[7])
        assertEquals("0", row[8])
        assertEquals("1700000000000", row[9])
    }

    @Test
    fun `migration drops profiles whose exercise no longer exists`() = runTest {
        insertExercise("e1")
        insertProfile(rowId = 1, exerciseId = "e1", revision = 1, parentRevision = null, status = "ACTIVE")
        insertProfile(rowId = 2, exerciseId = "geloescht", revision = 1, parentRevision = null, status = "ACTIVE")

        MIGRATION_8_9.migrate(connection)

        val exerciseIds = read("SELECT exerciseId FROM calibration_profiles") { it.getText(0) }
        assertEquals(listOf("e1"), exerciseIds)
    }

    // --- Duplikate ----------------------------------------------------------

    @Test
    fun `migration keeps only the newest of duplicate ACTIVE rows`() = runTest {
        insertExercise("e1")
        insertProfile(rowId = 1, exerciseId = "e1", revision = 1, parentRevision = null, status = "ACTIVE")
        insertProfile(rowId = 2, exerciseId = "e1", revision = 5, parentRevision = 1, status = "ACTIVE")
        insertProfile(rowId = 3, exerciseId = "e1", revision = 3, parentRevision = 1, status = "ACTIVE")

        MIGRATION_8_9.migrate(connection)

        val active = read("SELECT revision FROM calibration_profiles WHERE status = 'ACTIVE'") { it.getLong(0) }
        assertEquals(listOf(5L), active)
        // Die Verlierer bleiben als Historie erhalten, sie verschwinden nicht.
        assertEquals(3, count("SELECT COUNT(*) FROM calibration_profiles"))
    }

    @Test
    fun `migration is per exercise and device when reconciling duplicates`() = runTest {
        insertExercise("e1")
        insertExercise("e2")
        insertProfile(rowId = 1, exerciseId = "e1", revision = 1, parentRevision = null, status = "ACTIVE")
        insertProfile(rowId = 2, exerciseId = "e1", revision = 2, parentRevision = 1, status = "ACTIVE")
        // Anderes Gerät, gleiche Übung — darf nicht mit weggeräumt werden.
        insertProfile(rowId = 3, exerciseId = "e1", deviceId = OTHER_DEVICE, revision = 1, parentRevision = null, status = "ACTIVE")
        // Andere Übung, gleiche Revisionsnummer.
        insertProfile(rowId = 4, exerciseId = "e2", revision = 1, parentRevision = null, status = "ACTIVE")

        MIGRATION_8_9.migrate(connection)

        val active = read("SELECT exerciseId, deviceId, revision FROM calibration_profiles WHERE status = 'ACTIVE'") {
            Triple(it.getText(0), it.getText(1), it.getLong(2))
        }
        assertEquals(
            setOf(
                Triple("e1", DEVICE, 2L),
                Triple("e1", OTHER_DEVICE, 1L),
                Triple("e2", DEVICE, 1L),
            ),
            active.toSet(),
        )
    }

    @Test
    fun `migration reconciles duplicate candidates without touching the active one`() = runTest {
        insertExercise("e1")
        insertProfile(rowId = 1, exerciseId = "e1", revision = 1, parentRevision = null, status = "ACTIVE")
        insertProfile(rowId = 2, exerciseId = "e1", revision = 2, parentRevision = 1, status = "CANDIDATE")
        insertProfile(rowId = 3, exerciseId = "e1", revision = 4, parentRevision = 1, status = "CANDIDATE")

        MIGRATION_8_9.migrate(connection)

        assertEquals(listOf(1L), read("SELECT revision FROM calibration_profiles WHERE status = 'ACTIVE'") { it.getLong(0) })
        assertEquals(listOf(4L), read("SELECT revision FROM calibration_profiles WHERE status = 'CANDIDATE'") { it.getLong(0) })
    }

    @Test
    fun `migration keeps a dangling parent instead of inventing one`() = runTest {
        insertExercise("e1")
        // Revision 4 behauptet, von 3 abzustammen; 3 gibt es nicht.
        insertProfile(rowId = 1, exerciseId = "e1", revision = 4, parentRevision = 3, status = "ACTIVE")

        MIGRATION_8_9.migrate(connection)

        val parent = read("SELECT parentRevision FROM calibration_profiles WHERE revision = 4") {
            if (it.isNull(0)) null else it.getLong(0)
        }.single()
        assertEquals(3L, parent)
    }

    // --- Fremdschlüssel -----------------------------------------------------

    @Test
    fun `migration installs the cascade foreign key to exercises`() = runTest {
        insertExercise("e1")
        insertProfile(rowId = 1, exerciseId = "e1", revision = 1, parentRevision = null, status = "ACTIVE")

        MIGRATION_8_9.migrate(connection)

        val fk = read(
            "SELECT \"table\", \"from\", \"to\", on_delete FROM pragma_foreign_key_list('calibration_profiles')",
        ) { st -> listOf(st.getText(0), st.getText(1), st.getText(2), st.getText(3)) }.single()
        assertEquals("exercises", fk[0])
        assertEquals("exerciseId", fk[1])
        assertEquals("id", fk[2])
        assertEquals("CASCADE", fk[3])
    }

    @Test
    fun `after migration deleting an exercise cascades its profiles`() = runTest {
        insertExercise("e1")
        insertExercise("e2")
        insertProfile(rowId = 1, exerciseId = "e1", revision = 1, parentRevision = null, status = "ACTIVE")
        insertProfile(rowId = 2, exerciseId = "e2", revision = 1, parentRevision = null, status = "ACTIVE")

        MIGRATION_8_9.migrate(connection)
        connection.execSQL("DELETE FROM exercises WHERE id = 'e1'")

        assertEquals(listOf("e2"), read("SELECT exerciseId FROM calibration_profiles") { it.getText(0) })
    }

    @Test
    fun `the migration leaves the training tables alone`() = runTest {
        // Die Migration fasst ausschließlich calibration_profiles an. Ein
        // vorhandener Bestand in exercises muss unverändert bleiben.
        insertExercise("e1")
        insertExercise("e2")

        MIGRATION_8_9.migrate(connection)

        assertEquals(2, count("SELECT COUNT(*) FROM exercises"))
        assertEquals(listOf("e1", "e2"), read("SELECT id FROM exercises ORDER BY id") { it.getText(0) })
    }

    // --- Fixtures -----------------------------------------------------------

    private fun insertExercise(id: String) {
        connection.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('$id', 'Name $id', 'CHEST')")
    }

    private fun insertProfile(
        rowId: Long,
        exerciseId: String,
        revision: Int,
        parentRevision: Int?,
        status: String,
        deviceId: String = DEVICE,
    ) {
        val parent = parentRevision?.toString() ?: "NULL"
        connection.execSQL(
            """
            INSERT INTO calibration_profiles (
                rowId, exerciseId, deviceId, revision, parentRevision, status,
                validatedSetCount, schemaVersion, engineVersion, signalKind,
                rotationAxis, gyroBias, repTemplate, expectedProminence, qualityScore,
                detectionThreshold, noiseFloor, expectedDurationMs, accelThreshold,
                templateThreshold, minQualityScore, dtwBand, updatedAtMs
            ) VALUES (
                $rowId, '$exerciseId', '$deviceId', $revision, $parent, '$status',
                0, 6, 'V2_RELIABLE', 'SIGNED_GYRO_PROJECTION',
                '$AXIS', '0.01,-0.02,0.0', '$TEMPLATE', 42.0, 0.9,
                18.5, 1.25, 2600.0, 0.16,
                0.7, 0.55, 8, 1700000000000
            )
            """.trimIndent(),
        )
    }

    private fun count(sql: String): Int = read(sql) { it.getLong(0) }.single().toInt()

    private fun <T> read(sql: String, mapper: (SQLiteStatement) -> T): List<T> {
        val statement = connection.prepare(sql)
        try {
            val out = mutableListOf<T>()
            while (statement.step()) {
                out.add(mapper(statement))
            }
            return out
        } finally {
            statement.close()
        }
    }

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

    private companion object {
        const val DEVICE = "AA:BB:CC:DD:EE:FF"
        const val OTHER_DEVICE = "11:22:33:44:55:66"
        const val AXIS = "1.0,0.0,0.0"

        /** 64 Werte, nicht konstant — dieselbe Form, die das Profil erwartet. */
        val TEMPLATE: String = (0 until 64).joinToString(",") { (it * 0.37).toString() }

        const val V8_EXERCISES =
            "CREATE TABLE IF NOT EXISTS `exercises` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`muscle` TEXT NOT NULL, PRIMARY KEY(`id`))"

        const val V8_EXERCISES_INDEX =
            "CREATE INDEX IF NOT EXISTS `index_exercises_muscle` ON `exercises` (`muscle`)"

        const val V8_CALIBRATION =
            "CREATE TABLE IF NOT EXISTS `calibration_profiles` (" +
                "`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `exerciseId` TEXT NOT NULL, " +
                "`deviceId` TEXT NOT NULL, `revision` INTEGER NOT NULL, `parentRevision` INTEGER, " +
                "`status` TEXT NOT NULL, `validatedSetCount` INTEGER NOT NULL, " +
                "`schemaVersion` INTEGER NOT NULL, `engineVersion` TEXT NOT NULL, " +
                "`signalKind` TEXT NOT NULL, `rotationAxis` TEXT NOT NULL, `gyroBias` TEXT NOT NULL, " +
                "`repTemplate` TEXT NOT NULL, `expectedProminence` REAL NOT NULL, " +
                "`qualityScore` REAL NOT NULL, `detectionThreshold` REAL NOT NULL, " +
                "`noiseFloor` REAL NOT NULL, `expectedDurationMs` REAL NOT NULL, " +
                "`accelThreshold` REAL NOT NULL, `templateThreshold` REAL NOT NULL, " +
                "`minQualityScore` REAL NOT NULL, `dtwBand` INTEGER NOT NULL, " +
                "`updatedAtMs` INTEGER NOT NULL)"

        const val V8_INDEX_EXERCISE =
            "CREATE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId` ON `calibration_profiles` (`exerciseId`)"

        const val V8_INDEX_DEVICE =
            "CREATE INDEX IF NOT EXISTS `index_calibration_profiles_deviceId` ON `calibration_profiles` (`deviceId`)"

        const val V8_INDEX_REVISION =
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId_deviceId_revision` " +
                "ON `calibration_profiles` (`exerciseId`, `deviceId`, `revision`)"
    }
}
