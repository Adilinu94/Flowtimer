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

/** SQL string literal escaping for the fixed, developer-authored labels above. */
private fun escape(value: String): String = value.replace("'", "''")

/** Every migration the database ships with, in ascending order. */
val FLOWTIMER_MIGRATIONS = arrayOf(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
