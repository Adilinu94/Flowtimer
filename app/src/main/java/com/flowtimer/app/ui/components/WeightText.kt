package com.flowtimer.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.flowtimer.app.R
import com.flowtimer.app.domain.fmtW

/**
 * The app's one rendering of a logged set: `80 kg × 8` (V4 §2.4).
 *
 * The same expression was inlined at six call sites — Home, the exercise list,
 * the exercise detail, both history screens and the session summary — each with
 * the unit spelled out as a literal. That made `kg` untranslatable (a lb market
 * cannot change six strings in Kotlin) and gave the format six chances to drift:
 * one of them had already dropped the unit and the spaces (`80×8`).
 *
 * Composable on purpose: the whole point is that the format, including the unit,
 * comes from `strings.xml`. `fmtW` (number formatting only) stays in the domain
 * layer where it is unit-tested.
 */
@Composable
@ReadOnlyComposable
fun weightRepsText(weightKg: Double, reps: Int): String =
    stringResource(R.string.format_weight_reps, fmtW(weightKg), reps)

/**
 * Compact variant for the tight row badges in the exercise list, which have no
 * space for the unit: `80×8`. Still a resource, so a market that needs a
 * different order or separator can say so.
 */
@Composable
@ReadOnlyComposable
fun weightRepsCompactText(weightKg: Double, reps: Int): String =
    stringResource(R.string.format_weight_reps_compact, fmtW(weightKg), reps)
