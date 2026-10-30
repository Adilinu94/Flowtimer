package com.flowtimer.app.data.db

import android.content.Context
import androidx.room3.Room
import androidx.room3.withWriteTransaction
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.SQLiteStatement
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * 261026-2A / 22-01: der komplette Migrationsweg über Room selbst, ohne Emulator.
 *
 * [CalibrationMigrationTest] prüft die v8→v9-Migration isoliert auf einer
 * rohen Verbindung und kann deshalb nicht wissen, ob das Ergebnis noch zu den
 * Entities passt. Hier wird stattdessen eine echte Datei-Datenbank mit dem
 * historischen Schema angelegt und über `Room.databaseBuilder` geöffnet. Room
 * führt dann `FLOWTIMER_MIGRATIONS` aus und validiert das Ergebnis gegen das
 * aus den Entities generierte Schema (`onValidateSchema`). Weicht eine
 * Migrationsstufe von den Entities ab, schlägt der Test mit
 * „Migration didn't properly handle …" fehl — genau die Prüfung, die der
 * instrumentierte `MigrationTest` auf einem Gerät macht.
 *
 * Der Treiber ist `AndroidSQLiteDriver`: `sqlite-bundled` ist Android-only und
 * fällt auf einer Host-JVM mit `UnsatisfiedLinkError`.
 */
@RunWith(RobolectricTestRunner::class)
class RoomMigrationChainTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val databases = mutableListOf<String>()

    @After
    fun tearDown() {
        databases.forEach { context.deleteDatabase(it) }
    }

    /**
     * v3 → v10 in einem Rutsch: Zielmodell, Muskel-Keys, Notizspalte,
     * Rep-Quelle und die Rest-Musik-Bibliothek entstehen unterwegs, ohne dass
     * eine Zeile verloren geht.
     */
    @Test
    fun `a v3 database reaches v10 and keeps its data`() = runTest {
        val name = seedV3()

        openThroughRoom(name).close()

        withConnection(name) { connection ->
            val exercise = connection.rows("SELECT id, name, muscle FROM exercises") { st ->
                Triple(st.getText(0), st.getText(1), st.getText(2))
            }
            assertEquals(listOf(Triple("e1", "Bankdrücken", "CHEST")), exercise)

            val session = connection.rows("SELECT name, note FROM sessions WHERE id = 's1'") { st ->
                st.getText(0) to st.getText(1)
            }
            assertEquals(listOf("Pull" to ""), session)

            val set = connection.rows(
                "SELECT name, reps, repSource, sensorReps IS NULL FROM session_sets",
            ) { st -> listOf(st.getText(0), st.getInt(1).toString(), st.getText(2), st.getInt(3).toString()) }
            assertEquals(listOf(listOf("Klimmzug", "8", "MANUAL", "1")), set)

            val target = connection.rows("SELECT targetKg, targetReps FROM targets WHERE id = 't1'") { st ->
                st.getDouble(0) to st.getInt(1)
            }
            assertEquals(listOf(100.0 to 0), target)

            assertEquals(
                1,
                connection.rows("SELECT COUNT(*) FROM set_logs") { it.getInt(0) }.single(),
            )
            assertEquals(
                0,
                connection.rows("SELECT COUNT(*) FROM calibration_profiles") { it.getInt(0) }.single(),
            )
            assertTrue(
                connection.rows("SELECT name FROM pragma_index_list('sessions')") { it.getText(0) }
                    .containsAll(listOf("index_sessions_dateMs", "index_sessions_endedAt")),
            )
            assertEquals(
                0,
                connection.rows("SELECT COUNT(*) FROM rest_tracks") { it.getInt(0) }.single(),
            )
            assertTrue(
                connection.rows("SELECT name FROM pragma_index_list('rest_tracks')") { it.getText(0) }
                    .contains("index_rest_tracks_lastPlayedAt"),
            )
        }
    }

    /**
     * v8 → v10 unter Room-Validierung: Duplikate werden aufgelöst, Waisen
     * fallen weg, und das Ergebnis muss exakt dem Entity-Schema entsprechen —
     * inklusive des neuen Fremdschlüssels auf `exercises`.
     */
    @Test
    fun `a v8 database with duplicates and orphans reaches v10`() = runTest {
        val name = seedV8()

        openThroughRoom(name).close()

        withConnection(name) { connection ->
            val profiles = connection.rows(
                "SELECT rowId, exerciseId, revision, status FROM calibration_profiles ORDER BY rowId",
            ) { st -> "${st.getLong(0)}:${st.getText(1)}:${st.getInt(2)}:${st.getText(3)}" }
            assertEquals(
                listOf(
                    "8:e1:1:RETIRED",
                    "9:e1:2:RETIRED",
                    "10:e1:3:ACTIVE",
                    "11:e1:1:REST",
                ),
                profiles,
            )

            val fk = connection.rows(
                "SELECT \"table\", \"from\", \"to\", on_delete FROM pragma_foreign_key_list('calibration_profiles')",
            ) { st -> listOf(st.getText(0), st.getText(1), st.getText(2), st.getText(3)) }.single()
            assertEquals(listOf("exercises", "exerciseId", "id", "CASCADE"), fk)
        }
    }

    /**
     * v9 → v10: die Bibliothek entsteht additiv. Ein bestehendes Profil darf
     * weder verschoben noch umgeschrieben werden, und die neue Tabelle ist
     * leer, weil es noch keine Importe gibt.
     */
    @Test
    fun `a v9 database gains an empty rest track library`() = runTest {
        val name = seedV9()

        openThroughRoom(name).close()

        withConnection(name) { connection ->
            val profile = connection.rows(
                "SELECT rowId, exerciseId, deviceId, revision, status, repTemplate FROM calibration_profiles",
            ) { st ->
                listOf(
                    st.getLong(0).toString(),
                    st.getText(1),
                    st.getText(2),
                    st.getInt(3).toString(),
                    st.getText(4),
                    st.getText(5),
                )
            }
            assertEquals(listOf(listOf("1", "e1", "AA:BB", "4", "ACTIVE", "0.5;1.0;0.5")), profile)

            assertEquals(
                1,
                connection.rows("SELECT COUNT(*) FROM exercises") { it.getInt(0) }.single(),
            )
            assertEquals(
                0,
                connection.rows("SELECT COUNT(*) FROM rest_tracks") { it.getInt(0) }.single(),
            )
            assertTrue(
                connection.rows("SELECT name FROM pragma_index_list('rest_tracks')") { it.getText(0) }
                    .contains("index_rest_tracks_lastPlayedAt"),
            )
            assertEquals(
                V9_CALIBRATION_COLUMNS,
                connection.rows("SELECT name FROM pragma_table_info('calibration_profiles')") { it.getText(0) },
            )
        }
    }

    // --- Hilfen -------------------------------------------------------------

    private suspend fun openThroughRoom(name: String): FlowtimerDatabase {
        val database = Room.databaseBuilder(context, FlowtimerDatabase::class.java, name)
            .addMigrations(*FLOWTIMER_MIGRATIONS)
            .build()
        // Erst ein Schreibvorgang öffnet die Datei; dabei laufen alle
        // Migrationen und die Schema-Validierung von Room.
        database.withWriteTransaction { }
        return database
    }

    private fun seedV3(): String {
        val name = newDatabaseName("v3")
        withConnection(name) { connection ->
            V3_TABLES.forEach(connection::execSQL)
            connection.execSQL("PRAGMA user_version = 3")
            connection.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e1', 'Bankdrücken', 'Brust')")
            connection.execSQL(
                """
                INSERT INTO sessions (id, dateMs, endedAt, status, name, durationSec, totalSets, volumeKg, prs)
                VALUES ('s1', 1700000000000, 1700000600000, 'COMPLETED', 'Pull', 600, 1, 1800.0, 0)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO session_sets (
                    sessionId, exerciseId, name, setIndex, weightKg, reps, dateMs,
                    restTargetSeconds, restActualSeconds, overtimeSeconds, trigger, isPr
                ) VALUES ('s1', 'e1', 'Klimmzug', 0, 20.0, 8, 1700000000000, 180, 185, 5, 'COUNTDOWN', 0)
                """.trimIndent(),
            )
            connection.execSQL(
                "INSERT INTO set_logs (exerciseId, weightKg, reps, dateMs, isPr) VALUES ('e1', 20.0, 8, 1700000000000, 0)",
            )
            connection.execSQL(
                """
                INSERT INTO targets (id, exerciseId, targetKg, startKg, startDateMs, weeks)
                VALUES ('t1', 'e1', 100.0, 60.0, 1700000000000, 8)
                """.trimIndent(),
            )
        }
        return name
    }

    private fun seedV8(): String {
        val name = newDatabaseName("v8")
        withConnection(name) { connection ->
            V8_TABLES.forEach(connection::execSQL)
            connection.execSQL("PRAGMA user_version = 8")
            connection.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e1', 'Bankdrücken', 'CHEST')")
            insertV8Profile(connection, rowId = 8, revision = 1, status = "RETIRED", parentRevision = null)
            insertV8Profile(connection, rowId = 9, revision = 2, status = "ACTIVE", parentRevision = 1)
            insertV8Profile(connection, rowId = 10, revision = 3, status = "ACTIVE", parentRevision = 2)
            // Übung existiert nicht mehr — kann den neuen Fremdschlüssel nicht erfüllen.
            insertV8Profile(connection, rowId = 12, revision = 1, status = "ACTIVE", parentRevision = null, exerciseId = "geloescht")
            // Unbekannter Status auf einem zweiten Gerät: weder Duplikat noch
            // Waisenkind, muss also unangetastet überleben.
            insertV8Profile(
                connection,
                rowId = 11,
                revision = 1,
                status = "REST",
                parentRevision = null,
                deviceId = "CC:DD",
            )
        }
        return name
    }

    private fun seedV9(): String {
        val name = newDatabaseName("v9")
        withConnection(name) { connection ->
            V9_TABLES.forEach(connection::execSQL)
            connection.execSQL("PRAGMA user_version = 9")
            connection.execSQL("INSERT INTO exercises (id, name, muscle) VALUES ('e1', 'Bankdrücken', 'CHEST')")
            connection.execSQL(
                """
                INSERT INTO calibration_profiles (
                    rowId, exerciseId, deviceId, revision, parentRevision, status,
                    validatedSetCount, schemaVersion, engineVersion, signalKind,
                    rotationAxis, gyroBias, repTemplate, expectedProminence, qualityScore,
                    detectionThreshold, noiseFloor, expectedDurationMs, accelThreshold,
                    templateThreshold, minQualityScore, dtwBand, updatedAtMs
                ) VALUES (
                    1, 'e1', 'AA:BB', 4, 3, 'ACTIVE',
                    3, 6, 'V2_RELIABLE', 'SIGNED_GYRO_PROJECTION',
                    '1.0,0.0,0.0', '0.01,-0.02,0.0', '0.5;1.0;0.5', 42.0, 0.9,
                    18.5, 1.25, 2600.0, 0.16, 0.7, 0.55, 8, 1700000000000
                )
                """.trimIndent(),
            )
        }
        return name
    }

    private fun insertV8Profile(
        connection: SQLiteConnection,
        rowId: Long,
        revision: Int,
        status: String,
        parentRevision: Int?,
        exerciseId: String = "e1",
        deviceId: String = "AA:BB",
    ) {
        val template = (0 until 64).joinToString(",") { (it * 0.37).toString() }
        connection.execSQL(
            """
            INSERT INTO calibration_profiles (
                rowId, exerciseId, deviceId, revision, parentRevision, status,
                validatedSetCount, schemaVersion, engineVersion, signalKind,
                rotationAxis, gyroBias, repTemplate, expectedProminence, qualityScore,
                detectionThreshold, noiseFloor, expectedDurationMs, accelThreshold,
                templateThreshold, minQualityScore, dtwBand, updatedAtMs
            ) VALUES (
                $rowId, '$exerciseId', '$deviceId', $revision, ${parentRevision?.toString() ?: "NULL"}, '$status',
                0, 6, 'V2_RELIABLE', 'SIGNED_GYRO_PROJECTION',
                '1.0,0.0,0.0', '0.01,-0.02,0.0', '$template', 42.0, 0.9,
                18.5, 1.25, 2600.0, 0.16, 0.7, 0.55, 8, 1700000000000
            )
            """.trimIndent(),
        )
    }

    private fun newDatabaseName(version: String): String =
        "chain-$version-${System.nanoTime()}.db".also { databases += it }

    private inline fun withConnection(name: String, block: (SQLiteConnection) -> Unit) {
        val file = context.getDatabasePath(name).apply { parentFile?.mkdirs() }
        val connection = AndroidSQLiteDriver().open(file.absolutePath)
        try {
            block(connection)
        } finally {
            connection.close()
        }
    }

    private fun <T> SQLiteConnection.rows(sql: String, mapper: (SQLiteStatement) -> T): List<T> {
        val statement = prepare(sql)
        try {
            val out = mutableListOf<T>()
            while (statement.step()) {
                out += mapper(statement)
            }
            return out
        } finally {
            statement.close()
        }
    }

    private companion object {
        val V3_TABLES = listOf(
            "CREATE TABLE IF NOT EXISTS `exercises` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`muscle` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_exercises_muscle` ON `exercises` (`muscle`)",
            "CREATE TABLE IF NOT EXISTS `set_logs` (`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exerciseId` TEXT NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, " +
                "`dateMs` INTEGER NOT NULL, `isPr` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_set_logs_exerciseId` ON `set_logs` (`exerciseId`)",
            "CREATE INDEX IF NOT EXISTS `index_set_logs_dateMs` ON `set_logs` (`dateMs`)",
            "CREATE TABLE IF NOT EXISTS `sessions` (`id` TEXT NOT NULL, `dateMs` INTEGER NOT NULL, " +
                "`endedAt` INTEGER, `status` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`durationSec` INTEGER NOT NULL, `totalSets` INTEGER NOT NULL, `volumeKg` REAL NOT NULL, " +
                "`prs` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE TABLE IF NOT EXISTS `session_sets` (`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`sessionId` TEXT NOT NULL, `exerciseId` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`setIndex` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, " +
                "`dateMs` INTEGER NOT NULL, `restTargetSeconds` INTEGER NOT NULL, " +
                "`restActualSeconds` INTEGER NOT NULL, `overtimeSeconds` INTEGER NOT NULL, " +
                "`trigger` TEXT NOT NULL, `isPr` INTEGER NOT NULL, " +
                "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_session_sets_sessionId` ON `session_sets` (`sessionId`)",
            "CREATE INDEX IF NOT EXISTS `index_session_sets_exerciseId` ON `session_sets` (`exerciseId`)",
            "CREATE TABLE IF NOT EXISTS `targets` (`id` TEXT NOT NULL, `exerciseId` TEXT NOT NULL, " +
                "`targetKg` REAL NOT NULL, `startKg` REAL NOT NULL, `startDateMs` INTEGER NOT NULL, " +
                "`weeks` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_targets_exerciseId` ON `targets` (`exerciseId`)",
        )

        val V8_TABLES = listOf(
            "CREATE TABLE IF NOT EXISTS `exercises` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`muscle` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_exercises_muscle` ON `exercises` (`muscle`)",
            "CREATE TABLE IF NOT EXISTS `set_logs` (`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`exerciseId` TEXT NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, " +
                "`dateMs` INTEGER NOT NULL, `isPr` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_set_logs_exerciseId` ON `set_logs` (`exerciseId`)",
            "CREATE INDEX IF NOT EXISTS `index_set_logs_dateMs` ON `set_logs` (`dateMs`)",
            "CREATE TABLE IF NOT EXISTS `sessions` (`id` TEXT NOT NULL, `dateMs` INTEGER NOT NULL, " +
                "`endedAt` INTEGER, `status` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`durationSec` INTEGER NOT NULL, `totalSets` INTEGER NOT NULL, `volumeKg` REAL NOT NULL, " +
                "`prs` INTEGER NOT NULL, `note` TEXT NOT NULL, PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_sessions_dateMs` ON `sessions` (`dateMs`)",
            "CREATE INDEX IF NOT EXISTS `index_sessions_endedAt` ON `sessions` (`endedAt`)",
            "CREATE TABLE IF NOT EXISTS `session_sets` (`rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`sessionId` TEXT NOT NULL, `exerciseId` TEXT NOT NULL, `name` TEXT NOT NULL, " +
                "`setIndex` INTEGER NOT NULL, `weightKg` REAL NOT NULL, `reps` INTEGER NOT NULL, " +
                "`dateMs` INTEGER NOT NULL, `restTargetSeconds` INTEGER NOT NULL, " +
                "`restActualSeconds` INTEGER NOT NULL, `overtimeSeconds` INTEGER NOT NULL, " +
                "`trigger` TEXT NOT NULL, `isPr` INTEGER NOT NULL, `repSource` TEXT NOT NULL, " +
                "`sensorReps` INTEGER, " +
                "FOREIGN KEY(`sessionId`) REFERENCES `sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_session_sets_sessionId` ON `session_sets` (`sessionId`)",
            "CREATE INDEX IF NOT EXISTS `index_session_sets_exerciseId` ON `session_sets` (`exerciseId`)",
            "CREATE TABLE IF NOT EXISTS `targets` (`id` TEXT NOT NULL, `exerciseId` TEXT NOT NULL, " +
                "`targetKg` REAL NOT NULL, `targetReps` INTEGER NOT NULL, `startKg` REAL NOT NULL, " +
                "PRIMARY KEY(`id`))",
            "CREATE INDEX IF NOT EXISTS `index_targets_exerciseId` ON `targets` (`exerciseId`)",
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
                "`updatedAtMs` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId` ON `calibration_profiles` (`exerciseId`)",
            "CREATE INDEX IF NOT EXISTS `index_calibration_profiles_deviceId` ON `calibration_profiles` (`deviceId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId_deviceId_revision` " +
                "ON `calibration_profiles` (`exerciseId`, `deviceId`, `revision`)",
        )

        /**
         * Ab v9 traegt die Tabelle den Fremdschluessel auf `exercises`
         * (261026-2A). Alles andere entspricht noch dem v8-Stand.
         */
        val V9_CALIBRATION = listOf(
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
                "`updatedAtMs` INTEGER NOT NULL, " +
                "FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId` ON `calibration_profiles` (`exerciseId`)",
            "CREATE INDEX IF NOT EXISTS `index_calibration_profiles_deviceId` ON `calibration_profiles` (`deviceId`)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId_deviceId_revision` " +
                "ON `calibration_profiles` (`exerciseId`, `deviceId`, `revision`)",
        )

        val V9_TABLES = V8_TABLES.filterNot { "calibration_profiles" in it } + V9_CALIBRATION

        val V9_CALIBRATION_COLUMNS = listOf(
            "rowId", "exerciseId", "deviceId", "revision", "parentRevision", "status",
            "validatedSetCount", "schemaVersion", "engineVersion", "signalKind",
            "rotationAxis", "gyroBias", "repTemplate", "expectedProminence", "qualityScore",
            "detectionThreshold", "noiseFloor", "expectedDurationMs", "accelThreshold",
            "templateThreshold", "minQualityScore", "dtwBand", "updatedAtMs",
        )
    }
}
