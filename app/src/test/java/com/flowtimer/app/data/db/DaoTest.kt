package com.flowtimer.app.data.db

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.app.entity.SessionSetEntity
import com.flowtimer.app.entity.SetLogEntity
import com.flowtimer.app.entity.TargetEntity
import com.flowtimer.app.entity.WorkoutSessionEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * The DAO layer had no tests at all (V4 §2.8) — and it is the layer between the
 * app and the only data the user cannot recreate. These run on the JVM through
 * Robolectric plus the bundled SQLite driver, so they are part of every build
 * instead of needing an emulator.
 *
 * No explicit SQLite driver: Robolectric ships one (its native runtime), and the
 * `sqlite-bundled` JNI is Android-only — wiring it in here fails with
 * `UnsatisfiedLinkError: no sqliteJni` on a host JVM.
 */
@RunWith(RobolectricTestRunner::class)
class DaoTest {

    private lateinit var db: FlowtimerDatabase

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            FlowtimerDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun exerciseRoundTripKeepsTheMuscleKey() = runTest {
        val dao = db.exerciseDao()
        dao.insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))

        val stored = dao.byId("e1")
        assertEquals("Bankdrücken", stored?.name)
        // v6 stores the stable key, not the German label.
        assertEquals("CHEST", stored?.muscle)
        assertEquals(listOf("e1"), dao.byIds(listOf("e1")).map { it.id })
    }

    @Test
    fun exerciseQueriesAreReactiveAndOrdered() = runTest {
        val dao = db.exerciseDao()
        dao.insert(ExerciseEntity(id = "e2", name = "Kreuzheben", muscle = "BACK"))
        dao.insert(ExerciseEntity(id = "e1", name = "Bankdrücken", muscle = "CHEST"))

        val all = dao.observeAll().first()
        assertEquals(listOf("Bankdrücken", "Kreuzheben"), all.map { it.name })

        assertEquals(listOf("e1"), dao.byMuscle("CHEST").first().map { it.id })
        assertEquals(listOf("e1"), dao.search("bank").first().map { it.id })
        assertEquals(listOf("CHEST", "BACK").sorted(), dao.allMuscles())
    }

    @Test
    fun setLogsAreScopedToTheirExercise() = runTest {
        val dao = db.setLogDao()
        dao.insert(SetLogEntity(exerciseId = "e1", weightKg = 80.0, reps = 8, dateMs = 200))
        dao.insert(SetLogEntity(exerciseId = "e1", weightKg = 85.0, reps = 6, dateMs = 100))
        dao.insert(SetLogEntity(exerciseId = "e2", weightKg = 60.0, reps = 10, dateMs = 300))

        assertEquals(2, dao.forExercise("e1").size)
        // The latest entry is what the session prefill suggests.
        assertEquals(80.0, dao.latest("e1")?.weightKg)
        assertEquals(3, dao.observeAll().first().size)

        dao.deleteForExercise("e1")
        assertTrue(dao.forExercise("e1").isEmpty())
        assertEquals(1, dao.observeAll().first().size)
    }

    @Test
    fun deletingASessionCascadesToItsSets() = runTest {
        val sessionDao = db.sessionDao()
        sessionDao.insertSession(
            WorkoutSessionEntity(
                id = "s1",
                dateMs = 1_700_000_000_000,
                endedAt = 1_700_000_600_000,
                status = "COMPLETED",
                name = "Push",
                durationSec = 600,
                totalSets = 1,
                volumeKg = 640.0,
                prs = 1,
            ),
        )
        sessionDao.insertSet(
            SessionSetEntity(
                sessionId = "s1",
                exerciseId = "e1",
                name = "Bankdrücken",
                setIndex = 1,
                weightKg = 80.0,
                reps = 8,
                dateMs = 1_700_000_100_000,
            ),
        )

        assertEquals(1, sessionDao.observeSessionWithSets("s1").first()?.sets?.size)

        // HIST-03: the FK cascade must take the sets with the session.
        sessionDao.deleteSession("s1")

        assertNull(sessionDao.observeSessionWithSets("s1").first())
        assertTrue(sessionDao.setsFor("s1").isEmpty())
    }

    /**
     * v7: the note is on the session row and is written by its own statement.
     * `finalizeSession` owns the aggregates, so the two must be able to act
     * independently — writing a note after the fact must not reset the totals.
     */
    @Test
    fun sessionNoteRoundTripsWithoutTouchingTheAggregates() = runTest {
        val dao = db.sessionDao()
        dao.insertSession(
            WorkoutSessionEntity(
                id = "s1",
                dateMs = 1_700_000_000_000,
                endedAt = null,
                status = "ACTIVE",
                name = "Push",
                durationSec = 0,
                totalSets = 0,
                volumeKg = 0.0,
                prs = 0,
            ),
        )
        dao.finalizeSession(
            id = "s1",
            endedAt = 1_700_000_600_000,
            status = "COMPLETED",
            durationSec = 600,
            totalSets = 6,
            volumeKg = 2400.0,
            prs = 2,
        )

        // A write-ahead row has no note until the user writes one.
        assertEquals("", dao.sessionById("s1")?.note)

        dao.updateNote("s1", "Schulter hat gezwickt")

        val stored = dao.sessionById("s1")
        assertEquals("Schulter hat gezwickt", stored?.note)
        assertEquals(6, stored?.totalSets)
        assertEquals(2400.0, stored?.volumeKg ?: 0.0, 0.001)
        assertEquals(2, stored?.prs)
    }

    /**
     * The baseline for the session-detail PR card. The half that matters is the
     * exclusion: a set logged *during* the session being viewed must not become
     * its own benchmark, or every session would look like a tie with itself.
     */
    @Test
    fun previousBestsExcludeAnythingLoggedAtOrAfterTheCutoff() = runTest {
        val dao = db.setLogDao()
        val sessionStart = 1_700_000_000_000L
        // Older history for e1: 80 -> 85 kg. The bare `reps` must come from the
        // 85 kg row, not from some unrelated one.
        dao.insert(SetLogEntity(exerciseId = "e1", weightKg = 80.0, reps = 8, dateMs = sessionStart - 2_000))
        dao.insert(SetLogEntity(exerciseId = "e1", weightKg = 85.0, reps = 6, dateMs = sessionStart - 1_000))
        // Inside the session under review — must be ignored.
        dao.insert(SetLogEntity(exerciseId = "e1", weightKg = 120.0, reps = 1, dateMs = sessionStart + 1_000))
        // A different exercise, no history before the cutoff.
        dao.insert(SetLogEntity(exerciseId = "e2", weightKg = 60.0, reps = 10, dateMs = sessionStart + 2_000))

        val bests = dao.observeBestsBefore(sessionStart).first().associateBy { it.exerciseId }

        assertEquals(setOf("e1"), bests.keys)
        assertEquals(85.0, bests.getValue("e1").weightKg, 0.001)
        assertEquals(6, bests.getValue("e1").reps)
    }

    @Test
    fun targetsAreScopedToTheirExercise() = runTest {
        val dao = db.targetDao()
        dao.insert(TargetEntity(id = "t1", exerciseId = "e1", targetKg = 100.0, targetReps = 5, startKg = 80.0))
        dao.insert(TargetEntity(id = "t2", exerciseId = "e2", targetKg = 60.0, targetReps = 10, startKg = 40.0))

        assertEquals(2, dao.observeAll().first().size)
        assertEquals("t1", dao.forExercise("e1")?.id)

        dao.delete("t1")
        assertNull(dao.forExercise("e1"))

        // Deleting an exercise must clear its goal: targets.exerciseId has no
        // foreign key, so an orphan would silently survive.
        dao.deleteForExercise("e2")
        assertTrue(dao.observeAll().first().isEmpty())
    }
}
