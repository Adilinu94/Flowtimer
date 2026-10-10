package com.flowtimer.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `TimerPreferences` is where every setting lands and where the app's
 * user-visible defaults live. It was completely untested (V4 §2.8): a key that
 * is written but never read — or read under a different name — fails silently
 * as "the setting does not stick".
 *
 * Robolectric, so DataStore really writes and reads; no mock of the storage
 * layer can prove that the keys actually line up.
 *
 * The defaults live in their own class on purpose: DataStore is a per-file
 * singleton whose in-memory state survives across test *methods* of one class,
 * so a test that reads unset defaults must not share a class with tests that
 * write values.
 */
@RunWith(RobolectricTestRunner::class)
class TimerPreferencesDefaultsTest {

    private val prefs = TimerPreferences(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun defaultsMatchTheDocumentedProductDecisions() = runTest {
        // v3 is dark-first: the light flash on every cold start is the bug this
        // default exists to prevent.
        assertTrue(prefs.darkMode.first())
        assertTrue(prefs.autoMode.first())
        assertTrue(prefs.soundEnabled.first())
        assertEquals(90, prefs.selectedPreset.first())
        assertEquals(0, prefs.sensitivity.first())
        assertEquals(0, prefs.minSetDurationSec.first())
        assertEquals(3, prefs.weeklyGoal.first())
        assertEquals(RestTrigger.PICK_UP, prefs.restTrigger.first())
        assertEquals(1f, prefs.soundVolume.first())
        assertEquals(1000, prefs.vibrationDurationMs.first())
        assertFalse(prefs.onboardingDone.first())
        assertEquals("", prefs.soundUri.first())
        assertEquals(emptyMap<String, Int>(), prefs.restPerExercise.first())
        assertEquals("", prefs.planDraft.first())
        assertEquals("", prefs.planName.first())
    }
}

/** Round-trips and range clamping; every assertion reads a value it wrote. */
@RunWith(RobolectricTestRunner::class)
class TimerPreferencesTest {

    private val prefs = TimerPreferences(ApplicationProvider.getApplicationContext<Context>())

    @Test
    fun everyWriterIsReadBackByItsOwnReader() = runTest {
        prefs.saveDarkMode(false)
        prefs.saveAutoMode(false)
        prefs.saveSoundEnabled(false)
        prefs.saveSelectedPreset(120)
        prefs.saveSensitivity(2)
        prefs.saveMinSetDurationSec(4)
        prefs.saveWeeklyGoal(5)
        prefs.saveRestTrigger(RestTrigger.PUT_DOWN)
        prefs.saveSoundVolume(0.4f)
        prefs.saveVibrationDuration(250)
        prefs.saveOnboardingDone()
        prefs.saveSoundUri("content://tone")
        prefs.savePlanDraft("a:3;b:4", "Push")

        assertFalse(prefs.darkMode.first())
        assertFalse(prefs.autoMode.first())
        assertFalse(prefs.soundEnabled.first())
        assertEquals(120, prefs.selectedPreset.first())
        assertEquals(2, prefs.sensitivity.first())
        assertEquals(4, prefs.minSetDurationSec.first())
        assertEquals(5, prefs.weeklyGoal.first())
        assertEquals(RestTrigger.PUT_DOWN, prefs.restTrigger.first())
        assertEquals(0.4f, prefs.soundVolume.first())
        assertEquals(250, prefs.vibrationDurationMs.first())
        assertTrue(prefs.onboardingDone.first())
        assertEquals("content://tone", prefs.soundUri.first())
        assertEquals("a:3;b:4", prefs.planDraft.first())
        assertEquals("Push", prefs.planName.first())
    }

    @Test
    fun restIsRememberedPerExerciseAndAccumulates() = runTest {
        prefs.saveRestForExercise("accumulate-1", 120)
        prefs.saveRestForExercise("accumulate-2", 45)

        val rest = prefs.restPerExercise.first()
        assertEquals(120, rest["accumulate-1"])
        assertEquals(45, rest["accumulate-2"])
    }

    @Test
    fun valuesAreClampedToTheirDocumentedRanges() = runTest {
        prefs.saveSensitivity(9)
        assertEquals(2, prefs.sensitivity.first())

        prefs.saveWeeklyGoal(0)
        assertEquals(1, prefs.weeklyGoal.first())

        prefs.saveWeeklyGoal(99)
        assertEquals(7, prefs.weeklyGoal.first())

        prefs.saveSoundVolume(3f)
        assertEquals(1f, prefs.soundVolume.first())

        prefs.saveVibrationDuration(5)
        assertEquals(100, prefs.vibrationDurationMs.first())

        prefs.saveMinSetDurationSec(10_000)
        assertEquals(600, prefs.minSetDurationSec.first())

        // A rest below the 5 s floor would be an accidental tap, not a rest.
        prefs.saveRestForExercise("clamp-1", 1)
        assertEquals(5, prefs.restPerExercise.first()["clamp-1"])
    }

    /**
     * `id=seconds;id=seconds` with UUID ids; the decoder is all that stands
     * between a hand-edited pref file and a crash. Pure functions, so they are
     * checked without touching the store.
     */
    @Test
    fun restMapDecodingSurvivesGarbage() {
        assertEquals(emptyMap<String, Int>(), decodeRestMap(null))
        assertEquals(emptyMap<String, Int>(), decodeRestMap(""))
        assertEquals(emptyMap<String, Int>(), decodeRestMap("   "))
        assertEquals(emptyMap<String, Int>(), decodeRestMap("no-equals-sign"))
        assertEquals(emptyMap<String, Int>(), decodeRestMap("=90"))
        assertEquals(emptyMap<String, Int>(), decodeRestMap("id=abc"))
        assertEquals(mapOf("id" to 90), decodeRestMap("id=90;broken;=5;x=y"))
    }

    @Test
    fun restMapEncodingRoundTrips() {
        val map = mapOf("a" to 1, "b" to 2)
        assertEquals(map, decodeRestMap(encodeRestMap(map)))
    }
}

/**
 * One-way migration from the legacy `rest_starts_on_put_down` boolean into
 * the [RestTrigger] enum. Own class (own store): the writer classes above
 * already persist the new key, which would shadow the legacy one.
 */
@RunWith(RobolectricTestRunner::class)
class TimerPreferencesMigrationTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val prefs = TimerPreferences(context)

    @Test
    fun legacyBooleanMigratesAndNewKeyWins() = runTest {
        // Untouched store: the pick-up default, exactly as before the enum.
        assertEquals(RestTrigger.PICK_UP, prefs.restTrigger.first())

        // Legacy `true` (put-down) survives the update untouched.
        context.dataStore.edit { it[TimerPreferences.REST_STARTS_ON_PUT_DOWN_KEY] = true }
        assertEquals(RestTrigger.PUT_DOWN, prefs.restTrigger.first())

        // Once the user picks a trigger, the enum wins and the legacy key
        // is gone — the two can never disagree again.
        prefs.saveRestTrigger(RestTrigger.MANUAL)
        assertEquals(RestTrigger.MANUAL, prefs.restTrigger.first())
        context.dataStore.edit { stored ->
            assertFalse(stored.contains(TimerPreferences.REST_STARTS_ON_PUT_DOWN_KEY))
        }

        // A hand-edited (or future-unknown) value falls back to the default
        // instead of crashing valueOf.
        context.dataStore.edit { it[TimerPreferences.REST_TRIGGER_KEY] = "NOPE" }
        assertEquals(RestTrigger.PICK_UP, prefs.restTrigger.first())
    }
}
