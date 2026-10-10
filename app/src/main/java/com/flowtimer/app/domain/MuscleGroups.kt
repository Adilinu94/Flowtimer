package com.flowtimer.app.domain

/**
 * The muscle groups the app knows, as **stable, locale-independent keys**.
 *
 * Up to schema v5 `ExerciseEntity.muscle` stored the German label itself
 * ("Brust", "Rücken", …). That made the label the primary key of the data
 * model: translating the app, or shipping it outside the German market, would
 * have meant rewriting user rows and rebuilding the `muscle` index. Keys cost
 * nothing today and are expensive to introduce later (V4 §2.4), so the schema
 * bumped to v6 and the labels moved to `strings.xml` (see [LEGACY_MUSCLE_LABELS]
 * for the one-way mapping).
 *
 * The order is the order they appear in everywhere: the exercise filter chips,
 * the create-exercise picker and the home categories.
 */
val MUSCLE_KEYS = listOf("CHEST", "BACK", "LEGS", "SHOULDERS", "ARMS", "CORE", "GLUTES")

/**
 * What v5 and earlier wrote into `exercises.muscle`. The v5 → v6 migration is
 * generated from this map (data/db/Migrations.kt) so the mapping exists exactly
 * once, and so a value that is *not* in here (an unknown legacy label) survives
 * untranslated instead of being rewritten to something wrong.
 *
 * The UI keeps the same defensive fallback: an unknown value is displayed as-is.
 */
val LEGACY_MUSCLE_LABELS: Map<String, String> = mapOf(
    "Brust" to "CHEST",
    "Rücken" to "BACK",
    "Beine" to "LEGS",
    "Schultern" to "SHOULDERS",
    "Arme" to "ARMS",
    "Core" to "CORE",
    "Gesäß" to "GLUTES",
)
