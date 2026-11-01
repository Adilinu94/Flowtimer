package com.flowtimer.app.data.db

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import com.flowtimer.app.domain.LEGACY_MUSCLE_LABELS

/**
 * Real schema migrations from v3 onward. Before this file every version bump
 * ran through `fallbackToDestructiveMigration`, which wipes ALL tables — an
 * app update silently deleted the user's whole training history.
 *
 * v1 and v2 stay destructive on purpose: v1 had no exercise model at all
 * (rest timings only) and v2 shipped a seeded exercise library that was
 * reversed by decision (STATE.md, 2026-08-19). Neither carries data worth
 * migrating, and both predate any release.
 */

/**
 * v3 -> v4: the `targets` table loses the deadline model
 * (`startDateMs`, `weeks`) and gains `targetReps` (Bauplan #10 — goals have
 * no deadline). SQLite cannot drop columns portably on old engines, so the
 * table is recreated and the surviving columns are copied over. Existing
 * goals keep their weights; `targetReps` starts at 0, which the UI reads as
 * "reps not set".
 */
val MIGRATION_3_4 = Migration(3, 4) { connection ->
    connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `targets_new` (
            `id` TEXT NOT NULL,
            `exerciseId` TEXT NOT NULL,
            `targetKg` REAL NOT NULL,
            `targetReps` INTEGER NOT NULL,
            `startKg` REAL NOT NULL,
            PRIMARY KEY(`id`)
        )
        """.trimIndent(),
    )
    connection.execSQL(
        """
        INSERT INTO `targets_new` (`id`, `exerciseId`, `targetKg`, `targetReps`, `startKg`)
        SELECT `id`, `exerciseId`, `targetKg`, 0, `startKg` FROM `targets`
        """.trimIndent(),
    )
    connection.execSQL("DROP TABLE `targets`")
    connection.execSQL("ALTER TABLE `targets_new` RENAME TO `targets`")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_targets_exerciseId` ON `targets` (`exerciseId`)")
}

/**
 * v4 -> v5: indices for the two hot query shapes on `sessions`.
 * Every history and dashboard query orders by `dateMs DESC`, and the
 * write-ahead recovery filters `endedAt IS NULL` on app start — both were
 * full table scans.
 */
val MIGRATION_4_5 = Migration(4, 5) { connection ->
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_dateMs` ON `sessions` (`dateMs`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_sessions_endedAt` ON `sessions` (`endedAt`)")
}

/**
 * v5 -> v6: `exercises.muscle` switches from a German label to a stable key
 * ("Brust" -> "CHEST", …). See [LEGACY_MUSCLE_LABELS] for why: while the label
 * *is* the stored value, every later translation is a data migration.
 *
 * The statements are generated from the single Kotlin map the UI fallback also
 * uses, so there is exactly one copy of the mapping. Unknown values are left
 * alone on purpose — a row we cannot classify stays readable rather than being
 * rewritten to a guess.
 */
val MIGRATION_5_6 = Migration(5, 6) { connection ->
    LEGACY_MUSCLE_LABELS.forEach { (legacyLabel, key) ->
        connection.execSQL(
            "UPDATE `exercises` SET `muscle` = '${key}' WHERE `muscle` = '${escape(legacyLabel)}'",
        )
    }
}

/**
 * v6 -> v7: `sessions.note` — the free-text field a lifter writes after a
 * workout ("Bankdrücken fühlte sich schwer an", "Schulter zwickt").
 *
 * Purely additive: `ALTER TABLE ... ADD COLUMN` with a `NOT NULL DEFAULT ''`
 * keeps every existing row valid and needs no table recreation, so the
 * migration cannot lose data by construction. Old sessions simply read as
 * "no note" instead of being back-filled with a guess.
 */
val MIGRATION_6_7 = Migration(6, 7) { connection ->
    connection.execSQL(
        "ALTER TABLE `sessions` ADD COLUMN `note` TEXT NOT NULL DEFAULT ''",
    )
}

/**
 * v7 -> v8: BLE rep counter (B-11, T-5.1/T-5.2). New table `calibration_profiles`
 * plus two additive columns on `session_sets` (`repSource`, `sensorReps`).
 * Both shapes are purely additive (new table, new columns with defaults).
 */
val MIGRATION_7_8 = Migration(7, 8) { connection ->
    connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `calibration_profiles` (
            `rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `exerciseId` TEXT NOT NULL,
            `deviceId` TEXT NOT NULL,
            `revision` INTEGER NOT NULL,
            `parentRevision` INTEGER,
            `status` TEXT NOT NULL,
            `validatedSetCount` INTEGER NOT NULL,
            `schemaVersion` INTEGER NOT NULL,
            `engineVersion` TEXT NOT NULL,
            `signalKind` TEXT NOT NULL,
            `rotationAxis` TEXT NOT NULL,
            `gyroBias` TEXT NOT NULL,
            `repTemplate` TEXT NOT NULL,
            `expectedProminence` REAL NOT NULL,
            `qualityScore` REAL NOT NULL,
            `detectionThreshold` REAL NOT NULL,
            `noiseFloor` REAL NOT NULL,
            `expectedDurationMs` REAL NOT NULL,
            `accelThreshold` REAL NOT NULL,
            `templateThreshold` REAL NOT NULL,
            `minQualityScore` REAL NOT NULL,
            `dtwBand` INTEGER NOT NULL,
            `updatedAtMs` INTEGER NOT NULL
        )
        """.trimIndent(),
    )
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId` ON `calibration_profiles` (`exerciseId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_profiles_deviceId` ON `calibration_profiles` (`deviceId`)")
    connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId_deviceId_revision` ON `calibration_profiles` (`exerciseId`, `deviceId`, `revision`)")
    connection.execSQL("ALTER TABLE `session_sets` ADD COLUMN `repSource` TEXT NOT NULL DEFAULT 'MANUAL'")
    connection.execSQL("ALTER TABLE `session_sets` ADD COLUMN `sensorReps` INTEGER")
}

/**
 * v8 -> v9: `calibration_profiles` bekommt einen Fremdschlüssel auf `exercises`
 * mit `ON DELETE CASCADE` (261026-2A). Ohne ihn überlebten Kalibrierungszeilen
 * das Löschen ihrer Übung als Waisen.
 *
 * Ein Fremdschlüssel lässt sich nicht per `ALTER TABLE` an eine bestehende
 * Tabelle anhängen, also wird *nur* diese Tabelle neu gebaut — das
 * Trainingstagebuch (`set_logs`, `sessions`, `session_sets`, `targets`) wird
 * nicht angerührt und kann daher auch nichts verlieren.
 *
 * Drei Regeln beim Umkopieren:
 * - Zeilen ohne existierende Übung werden nicht übernommen; der Fremdschlüssel
 *   würde sie ohnehin ablehnen.
 * - `rowId`, `revision` und `parentRevision` bleiben erhalten. Eine lückenhafte
 *   Elternkette wird *nicht* erfunden — sie bleibt als Lücke stehen und wird
 *   über `RoomCalibrationProfileRepository.chainIntegrity` gemeldet.
 * - Gab es pro Übung/Gerät mehr als ein ACTIVE oder mehr als ein CANDIDATE,
 *   gewinnt deterministisch die höchste Revision; der Rest wird RETIRED.
 *
 * Keine Fensterfunktionen: minSdk 26 bringt SQLite 3.18 mit, und `OVER` gibt es
 * erst ab 3.25. Das korrelierte `MAX` erfüllt denselben Zweck.
 */
val MIGRATION_8_9 = Migration(8, 9) { connection ->
    connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `calibration_profiles_new` (
            `rowId` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `exerciseId` TEXT NOT NULL,
            `deviceId` TEXT NOT NULL,
            `revision` INTEGER NOT NULL,
            `parentRevision` INTEGER,
            `status` TEXT NOT NULL,
            `validatedSetCount` INTEGER NOT NULL,
            `schemaVersion` INTEGER NOT NULL,
            `engineVersion` TEXT NOT NULL,
            `signalKind` TEXT NOT NULL,
            `rotationAxis` TEXT NOT NULL,
            `gyroBias` TEXT NOT NULL,
            `repTemplate` TEXT NOT NULL,
            `expectedProminence` REAL NOT NULL,
            `qualityScore` REAL NOT NULL,
            `detectionThreshold` REAL NOT NULL,
            `noiseFloor` REAL NOT NULL,
            `expectedDurationMs` REAL NOT NULL,
            `accelThreshold` REAL NOT NULL,
            `templateThreshold` REAL NOT NULL,
            `minQualityScore` REAL NOT NULL,
            `dtwBand` INTEGER NOT NULL,
            `updatedAtMs` INTEGER NOT NULL,
            FOREIGN KEY(`exerciseId`) REFERENCES `exercises`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
        )
        """.trimIndent(),
    )
    connection.execSQL(
        """
        INSERT INTO `calibration_profiles_new` (
            `rowId`, `exerciseId`, `deviceId`, `revision`, `parentRevision`, `status`,
            `validatedSetCount`, `schemaVersion`, `engineVersion`, `signalKind`,
            `rotationAxis`, `gyroBias`, `repTemplate`, `expectedProminence`, `qualityScore`,
            `detectionThreshold`, `noiseFloor`, `expectedDurationMs`, `accelThreshold`,
            `templateThreshold`, `minQualityScore`, `dtwBand`, `updatedAtMs`
        )
        SELECT
            `rowId`, `exerciseId`, `deviceId`, `revision`, `parentRevision`, `status`,
            `validatedSetCount`, `schemaVersion`, `engineVersion`, `signalKind`,
            `rotationAxis`, `gyroBias`, `repTemplate`, `expectedProminence`, `qualityScore`,
            `detectionThreshold`, `noiseFloor`, `expectedDurationMs`, `accelThreshold`,
            `templateThreshold`, `minQualityScore`, `dtwBand`, `updatedAtMs`
        FROM `calibration_profiles`
        WHERE `exerciseId` IN (SELECT `id` FROM `exercises`)
        """.trimIndent(),
    )
    connection.execSQL(
        """
        UPDATE `calibration_profiles_new` SET `status` = 'RETIRED'
        WHERE `status` IN ('ACTIVE', 'CANDIDATE')
          AND `revision` < (
              SELECT MAX(p2.`revision`) FROM `calibration_profiles_new` p2
              WHERE p2.`exerciseId` = `calibration_profiles_new`.`exerciseId`
                AND p2.`deviceId` = `calibration_profiles_new`.`deviceId`
                AND p2.`status` = `calibration_profiles_new`.`status`
          )
        """.trimIndent(),
    )
    connection.execSQL("DROP TABLE `calibration_profiles`")
    connection.execSQL("ALTER TABLE `calibration_profiles_new` RENAME TO `calibration_profiles`")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId` ON `calibration_profiles` (`exerciseId`)")
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_calibration_profiles_deviceId` ON `calibration_profiles` (`deviceId`)")
    connection.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_calibration_profiles_exerciseId_deviceId_revision` ON `calibration_profiles` (`exerciseId`, `deviceId`, `revision`)")
    connection.execSQL("PRAGMA foreign_key_check")
}

/**
 * v9 -> v10: the rest-music library (Bauplan §6). Purely additive — one new
 * table plus the index the "least recently played" selection needs. No
 * existing table is touched, so there is nothing to copy and nothing that can
 * be lost.
 *
 * The DDL is byte-for-byte the shape KSP exports in `10.json`; Room validates
 * that on every open, so a drift here fails loudly instead of producing an
 * off-schema table. The Bauplan sketches SQL DEFAULT values for
 * `gain`/`analysisVersion`/`lastPlayedAt`; they are deliberately NOT in the
 * DDL, because the entity's Kotlin defaults are the single source and no
 * writer ever inserts through raw SQL.
 */
val MIGRATION_9_10 = Migration(9, 10) { connection ->
    connection.execSQL(
        """
        CREATE TABLE IF NOT EXISTS `rest_tracks` (
            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            `title` TEXT NOT NULL,
            `fileName` TEXT NOT NULL,
            `durationMs` INTEGER NOT NULL,
            `waveform` BLOB NOT NULL,
            `dropsMsCsv` TEXT NOT NULL,
            `primaryDropMs` INTEGER NOT NULL,
            `gain` REAL NOT NULL,
            `analysisVersion` INTEGER NOT NULL,
            `createdAt` INTEGER NOT NULL,
            `lastPlayedAt` INTEGER NOT NULL
        )
        """.trimIndent(),
    )
    connection.execSQL("CREATE INDEX IF NOT EXISTS `index_rest_tracks_lastPlayedAt` ON `rest_tracks` (`lastPlayedAt`)")
}

/**
 * v10 -> v11: rest_tracks gains the band envelope for the editor's zoomed
 * waveform. Existing rows get an empty blob; their analysisVersion is below
 * the current one, so the app re-analyses them on the next start.
 */
val MIGRATION_10_11 = Migration(10, 11) { connection ->
    connection.execSQL("ALTER TABLE `rest_tracks` ADD COLUMN `envelope` BLOB NOT NULL DEFAULT x''")
}

/** SQL string literal escaping for the fixed, developer-authored labels above. */
private fun escape(value: String): String = value.replace("'", "''")

/** Every migration the database ships with, in ascending order. */
val FLOWTIMER_MIGRATIONS =
    arrayOf(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
