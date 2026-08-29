package com.flowtimer.app.domain

/**
 * The muscle groups the app knows, in the order they appear everywhere (the
 * exercise filter chips, the create-exercise picker, the home categories).
 *
 * Single source of truth: this list used to exist twice — once in HomeScreen
 * and once in ExercisesViewModel — so the two could drift apart.
 */
val MUSCLE_GROUPS = listOf("Brust", "Rücken", "Beine", "Schultern", "Arme", "Core", "Gesäß")

/** Weekday abbreviations, Monday-first (matches [weekStartLocal]). */
val WEEKDAY_LABELS = listOf("Mo", "Di", "Mi", "Do", "Fr", "Sa", "So")
