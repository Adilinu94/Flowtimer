package com.flowtimer.app.sensor.data

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.entity.ExerciseEntity
import com.flowtimer.sensor.domain.CalibrationProfile
import com.flowtimer.sensor.domain.ProfileStatus
import com.flowtimer.sensor.domain.PromotionResult
import com.flowtimer.sensor.domain.RepEngineVersion
import com.flowtimer.sensor.domain.RepSignalKind
import com.flowtimer.sensor.domain.SensorResult
import com.flowtimer.sensor.domain.TemplateMatcher
import com.flowtimer.sensor.domain.calibration.ProfileLearningPolicy
import com.flowtimer.sensor.domain.errorOrNull
import com.flowtimer.sensor.domain.getOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.sin

/**
 * 261026-2A: die Persistenzschicht der Kalibrierungsprofile.
 *
 * Diese Klasse prüft die drei Eigenschaften, die vorher fehlten: atomare
 * Statusübergänge (eine ACTIVE, höchstens eine CANDIDATE), append-only
 * Revisionsidentität über RETIRED hinweg, und Fail-Closed bei korrupten Daten
 * statt stiller Reparatur. Korruption wird bewusst *direkt* über das DAO
 * eingeschleust — so kommt sie in der Realität auch an (alte App-Version,
 * beschädigter Datensatz), niemals über einen validierenden Repository-Aufruf.
 *
 * Kein expliziter SQLite-Treiber: Robolectric bringt einen mit; das `sqlite-bundled`-JNI
 * ist Android-only und würde hier mit `UnsatisfiedLinkError: no sqliteJni` fallen.
 */
@RunWith(RobolectricTestRunner::class)
class RoomCalibrationProfileRepositoryTest {

    private lateinit var db: FlowtimerDatabase
    private lateinit var dao: CalibrationProfileDao
    private lateinit var repository: RoomCalibrationProfileRepository

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            FlowtimerDatabase::class.java,
        )
            .allowMainThreadQueries()
            .build()
        dao = db.calibrationProfileDao()
        repository = RoomCalibrationProfileRepository(db)
        // Der Fremdschlüssel auf exercises ist seit v9 scharf: ohne Übung gibt es
        // kein Profil mehr.
        runBlocking {
            db.exerciseDao().insert(ExerciseEntity(id = EXERCISE, name = "Bankdrücken", muscle = "CHEST"))
        }
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- Revisionsidentität -------------------------------------------------

    @Test
    fun `saveNewRevision assigns the revision it reports and makes it active`() = runTest {
        val saved = repository.saveNewRevision(draft(), expectedActiveRevision = null)

        val profile = saved.getOrNull()
        assertNotNull(profile)
        assertEquals(1, profile!!.revision)
        assertNull(profile.parentRevision)
        assertEquals(ProfileStatus.ACTIVE, profile.status)

        val active = repository.load(EXERCISE, DEVICE).getOrNull()
        assertEquals(1, active?.revision)
    }

    @Test
    fun `saveNewRevision allocates above retired revisions so a rollback cannot reuse a number`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.saveNewRevision(draft(), expectedActiveRevision = 1)
        // Rollback wirft Revision 2 weg und macht wieder Revision 1 aktiv.
        assertTrue(repository.rollback(EXERCISE, DEVICE).getOrNull() == true)
        assertEquals(1, repository.load(EXERCISE, DEVICE).getOrNull()?.revision)

        // Die nächste Revision muss über dem Maximum der *gesamten* Historie
        // liegen. `active.revision + 1` würde hier wieder die 2 vergeben.
        val next = repository.saveNewRevision(draft(), expectedActiveRevision = 1).getOrNull()
        assertEquals(3, next?.revision)
        assertEquals(1, next?.parentRevision)

        val revisions = repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!.map { it.revision }
        assertEquals(revisions.distinct().size, revisions.size)
    }

    @Test
    fun `saveNewRevision rejects a stale expectedActiveRevision`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)

        val stale = repository.saveNewRevision(draft(), expectedActiveRevision = null)

        assertNotNull(stale.errorOrNull())
        // Abgelehnt heißt: nichts geschrieben.
        assertEquals(1, repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!.size)
        assertEquals(1, repository.load(EXERCISE, DEVICE).getOrNull()?.revision)
    }

    @Test
    fun `successive revisions keep exactly one ACTIVE and retire the predecessor`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.saveNewRevision(draft(), expectedActiveRevision = 1)
        repository.saveNewRevision(draft(), expectedActiveRevision = 2)

        val history = repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!
        assertEquals(3, history.size)
        val active = history.filter { it.status == ProfileStatus.ACTIVE }
        assertEquals(1, active.size)
        assertEquals(3, active.single().revision)
        assertEquals(2, history.count { it.status == ProfileStatus.RETIRED })
    }

    // --- Kandidaten ---------------------------------------------------------

    @Test
    fun `a candidate leaves the active revision untouched`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)

        val result = repository.save(draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE))

        assertNull(result.errorOrNull())
        assertEquals(1, repository.load(EXERCISE, DEVICE).getOrNull()?.revision)
        val candidate = dao.candidateFor(EXERCISE, DEVICE)
        assertEquals(2, candidate?.revision)
    }

    @Test
    fun `a second candidate retires the first so at most one is pending`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.save(draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE))

        repository.save(draft().copy(revision = 3, parentRevision = 1, status = ProfileStatus.CANDIDATE))

        val history = repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!
        assertEquals(1, history.count { it.status == ProfileStatus.CANDIDATE })
        assertEquals(3, history.single { it.status == ProfileStatus.CANDIDATE }.revision)
        // Der ersetzte Kandidat bleibt als Historie erhalten.
        assertEquals(ProfileStatus.RETIRED, history.single { it.revision == 2 }.status)
        assertEquals(1, history.count { it.status == ProfileStatus.ACTIVE })
    }

    @Test
    fun `save refuses to re-parent an existing revision`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.save(draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE))

        val reParented = repository.save(
            draft().copy(revision = 2, parentRevision = 99, status = ProfileStatus.CANDIDATE),
        )

        assertNotNull(reParented.errorOrNull())
        assertEquals(1, dao.byRevision(EXERCISE, DEVICE, 2)?.parentRevision)
    }

    @Test
    fun `repeating an identical save is idempotent`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        val candidate = draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE)
        repository.save(candidate)

        val repeat = repository.save(candidate)

        assertNull(repeat.errorOrNull())
        assertEquals(2, repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!.size)
    }

    // --- Promotion und Validierung -----------------------------------------

    @Test
    fun `three validated sets promote the candidate and retire the old active`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.save(draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE))

        val outcomes = (1..ProfileLearningPolicy.PROMOTION_SETS).map {
            repository.noteValidatedSet(EXERCISE, DEVICE).getOrNull()
        }

        assertEquals(
            listOf(PromotionResult.PENDING, PromotionResult.PENDING, PromotionResult.PROMOTED),
            outcomes,
        )
        assertEquals(2, repository.load(EXERCISE, DEVICE).getOrNull()?.revision)
        val history = repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!
        assertEquals(1, history.count { it.status == ProfileStatus.ACTIVE })
        assertEquals(ProfileStatus.RETIRED, history.single { it.revision == 1 }.status)
    }

    @Test
    fun `noteValidatedSet without a candidate reports NO_CANDIDATE`() = runTest {
        assertEquals(
            "NO_CANDIDATE",
            repository.noteValidatedSet(EXERCISE, DEVICE).getOrNull()?.name,
        )
    }

    @Test
    fun `noteValidatedSetFor rejects a stale candidate revision`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.save(draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE))

        val stale = repository.noteValidatedSetFor(EXERCISE, DEVICE, expectedCandidateRevision = 7, setToken = "s1")

        assertNotNull(stale.errorOrNull())
        // Der abgelehnte Beweis darf nicht zählen.
        assertEquals(0, dao.candidateFor(EXERCISE, DEVICE)?.validatedSetCount)
    }

    @Test
    fun `noteValidatedSetFor counts a set token only once`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.save(draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE))

        val first = repository.noteValidatedSetFor(EXERCISE, DEVICE, 2, "set-42")
        val duplicate = repository.noteValidatedSetFor(EXERCISE, DEVICE, 2, "set-42")
        val distinct = repository.noteValidatedSetFor(EXERCISE, DEVICE, 2, "set-43")

        assertEquals("PENDING", first.getOrNull()?.name)
        assertEquals("DUPLICATE_TOKEN", duplicate.getOrNull()?.name)
        assertEquals("PENDING", distinct.getOrNull()?.name)
        assertEquals(2, dao.candidateFor(EXERCISE, DEVICE)?.validatedSetCount)
    }

    // --- Rollback -----------------------------------------------------------

    @Test
    fun `rollback restores the parent and retires the child`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.saveNewRevision(draft(), expectedActiveRevision = 1)

        assertTrue(repository.rollback(EXERCISE, DEVICE).getOrNull() == true)

        assertEquals(1, repository.load(EXERCISE, DEVICE).getOrNull()?.revision)
        assertEquals(
            ProfileStatus.RETIRED,
            repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!.single { it.revision == 2 }.status,
        )
    }

    @Test
    fun `rollback returns false on a first calibration that has no parent`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)

        assertFalse(repository.rollback(EXERCISE, DEVICE).getOrNull() ?: true)
        assertEquals(1, repository.load(EXERCISE, DEVICE).getOrNull()?.revision)
    }

    @Test
    fun `rollback refuses to activate a corrupt parent`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.saveNewRevision(draft(), expectedActiveRevision = 1)
        corruptActiveParent()

        val result = repository.rollback(EXERCISE, DEVICE)

        assertNotNull(result.errorOrNull())
        // Fail closed: die Kind-Revision bleibt aktiv statt auf Müll zu fallen.
        assertEquals(2, repository.load(EXERCISE, DEVICE).getOrNull()?.revision)
        assertEquals(ProfileStatus.ACTIVE.name, dao.byRevision(EXERCISE, DEVICE, 2)?.status)
    }

    // --- Fail closed bei Korruption ----------------------------------------

    @Test
    fun `an unknown status string is rejected instead of read as ACTIVE`() = runTest {
        dao.insert(validEntity(revision = 1, status = ProfileStatus.ACTIVE.name).copy(status = "AKTIV"))

        val result = repository.load(EXERCISE, DEVICE)

        assertNotNull(result.errorOrNull())
        assertTrue(result is SensorResult.Failure)
        val state = repository.observeState(EXERCISE, DEVICE).first()
        assertTrue("expected Recalibrate but got $state", state is ProfileState.Recalibrate)
        // Die Live-Pipeline sieht „nicht kalibriert", nicht „kaputt aber nutzbar".
        assertNull(repository.observeActive(EXERCISE, DEVICE).first())
    }

    @Test
    fun `a malformed rotation axis is rejected instead of silently shortened`() = runTest {
        dao.insert(validEntity(revision = 1).copy(rotationAxis = "1.0,abc,3.0"))

        assertNotNull(repository.load(EXERCISE, DEVICE).errorOrNull())
    }

    @Test
    fun `a truncated template is rejected instead of accepted at the wrong shape`() = runTest {
        dao.insert(validEntity(revision = 1).copy(repTemplate = "1.0,2.0,3.0"))

        assertNotNull(repository.load(EXERCISE, DEVICE).errorOrNull())
    }

    @Test
    fun `a non-finite sample is rejected`() = runTest {
        dao.insert(validEntity(revision = 1).copy(rotationAxis = "NaN,0.0,1.0"))

        assertNotNull(repository.load(EXERCISE, DEVICE).errorOrNull())
    }

    @Test
    fun `an axis without direction is rejected`() = runTest {
        dao.insert(validEntity(revision = 1).copy(rotationAxis = "0.0,0.0,0.0"))

        assertNotNull(repository.load(EXERCISE, DEVICE).errorOrNull())
    }

    @Test
    fun `an unsupported schema version is rejected`() = runTest {
        dao.insert(validEntity(revision = 1).copy(schemaVersion = CalibrationProfile.PROFILE_SCHEMA_VERSION + 1))

        assertNotNull(repository.load(EXERCISE, DEVICE).errorOrNull())
    }

    @Test
    fun `an unknown engine version is rejected instead of defaulted`() = runTest {
        dao.insert(validEntity(revision = 1).copy(engineVersion = "V9_EXPERIMENTAL"))

        assertNotNull(repository.load(EXERCISE, DEVICE).errorOrNull())
    }

    @Test
    fun `a corrupt row makes the whole history fail closed`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        dao.insert(validEntity(revision = 2, status = ProfileStatus.RETIRED.name).copy(signalKind = "TELEPATHY"))

        assertNotNull(repository.loadHistory(EXERCISE, DEVICE).errorOrNull())
    }

    @Test
    fun `a valid profile survives the round trip unchanged`() = runTest {
        val original = draft()
        repository.saveNewRevision(original, expectedActiveRevision = null)

        val loaded = repository.load(EXERCISE, DEVICE).getOrNull()!!

        assertEquals(original.rotationAxis, loaded.rotationAxis)
        assertEquals(original.gyroBias, loaded.gyroBias)
        assertEquals(original.repTemplate, loaded.repTemplate)
        assertEquals(original.expectedProminence, loaded.expectedProminence, 0.0)
        assertEquals(original.detectionThreshold, loaded.detectionThreshold, 0.0)
        assertEquals(original.dtwBand, loaded.dtwBand)
        assertEquals(original.engineVersion, loaded.engineVersion)
        assertEquals(original.signalKind, loaded.signalKind)
    }

    // --- Kaskade und Aufräumen ---------------------------------------------

    @Test
    fun `deleting the exercise cascades its profiles`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.save(draft().copy(revision = 2, parentRevision = 1, status = ProfileStatus.CANDIDATE))
        assertEquals(2, dao.historyFor(EXERCISE, DEVICE).size)

        db.exerciseDao().delete(EXERCISE)

        assertEquals(0, dao.historyFor(EXERCISE, DEVICE).size)
    }

    @Test
    fun `deleteForDevice clears only that device`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.saveNewRevision(draft(deviceId = OTHER_DEVICE), expectedActiveRevision = null)

        assertNull(repository.deleteForDevice(DEVICE).errorOrNull())

        assertEquals(0, dao.historyFor(EXERCISE, DEVICE).size)
        assertEquals(1, dao.historyFor(EXERCISE, OTHER_DEVICE).size)
    }

    @Test
    fun `delete clears every revision of the pair`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.saveNewRevision(draft(), expectedActiveRevision = 1)

        assertNull(repository.delete(EXERCISE, DEVICE).errorOrNull())

        assertEquals(0, dao.historyFor(EXERCISE, DEVICE).size)
        assertTrue(repository.observeState(EXERCISE, DEVICE).first() is ProfileState.Empty)
    }

    @Test
    fun `a profile for an unknown exercise is rejected by the foreign key`() = runTest {
        val result = repository.save(
            draft().copy(exerciseId = "gibt-es-nicht", revision = 1, status = ProfileStatus.ACTIVE),
        )

        assertNotNull(result.errorOrNull())
    }

    // --- Kettenintegrität ---------------------------------------------------

    @Test
    fun `chainIntegrity reports a dangling parent instead of inventing one`() = runTest {
        // Direkt eingeschleust: Revision 4 behauptet, von Revision 3 abzustammen,
        // die es nicht gibt. Die Migration darf so etwas nicht „reparieren".
        dao.insert(validEntity(revision = 4, status = ProfileStatus.ACTIVE.name, parentRevision = 3))

        val report = repository.chainIntegrity(EXERCISE, DEVICE).getOrNull()!!

        assertFalse(report.isConsistent)
        assertEquals(listOf(4 to 3), report.danglingParents)
        assertEquals(1, report.activeCount)
        // Gemeldet, nicht umgeschrieben.
        assertEquals(3, dao.byRevision(EXERCISE, DEVICE, 4)?.parentRevision)
    }

    @Test
    fun `chainIntegrity reports duplicate ACTIVE rows left behind by the old code`() = runTest {
        dao.insert(validEntity(revision = 1, status = ProfileStatus.ACTIVE.name))
        dao.insert(validEntity(revision = 2, status = ProfileStatus.ACTIVE.name))

        val report = repository.chainIntegrity(EXERCISE, DEVICE).getOrNull()!!

        assertEquals(2, report.activeCount)
        assertFalse(report.isConsistent)
    }

    @Test
    fun `chainIntegrity is clean for a regular two revision history`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)
        repository.saveNewRevision(draft(), expectedActiveRevision = 1)

        val report = repository.chainIntegrity(EXERCISE, DEVICE).getOrNull()!!

        assertTrue(report.isConsistent)
        assertEquals(listOf(1, 2), report.revisions)
        assertEquals(1, report.activeCount)
        assertTrue(report.danglingParents.isEmpty())
    }

    // --- Serialisierung -----------------------------------------------------

    @Test
    fun `concurrent revisions keep one ACTIVE and never collide on a revision number`() = runBlocking {
        repository.saveNewRevision(draft(), expectedActiveRevision = null)

        val results = coroutineScope {
            (1..8).map {
                async(Dispatchers.Default) {
                    // Alle lesen denselben Stand und erwarten Revision 1 — nur einer
                    // darf durchkommen, der Rest muss als stale abprallen.
                    repository.saveNewRevision(draft(), expectedActiveRevision = 1)
                }
            }.awaitAll()
        }

        val committed = results.mapNotNull { it.getOrNull() }
        assertEquals("exactly one concurrent revision may win", 1, committed.size)
        assertEquals(7, results.count { it.errorOrNull() != null })

        val history = repository.loadHistory(EXERCISE, DEVICE).getOrNull()!!
        val revisions = history.map { it.revision }
        assertEquals(revisions.distinct().size, revisions.size)
        assertEquals(1, history.count { it.status == ProfileStatus.ACTIVE })
        assertEquals(2, history.single { it.status == ProfileStatus.ACTIVE }.revision)
    }

    // --- Wave-1 hardening (plan §6.2) ---------------------------------------

    @Test
    fun `save with same revision but different payload is a stale conflict`() = runTest {
        val candidate = draft().copy(revision = 2, parentRevision = null, status = ProfileStatus.CANDIDATE)
        assertTrue(repository.save(candidate) is SensorResult.Success)
        // Identical repeat save stays idempotent.
        assertTrue(repository.save(candidate) is SensorResult.Success)

        val changed = candidate.copy(expectedDurationMs = 9999.0)
        val conflict = repository.save(changed)
        assertTrue(
            "payload conflict must be typed stale, was ${conflict.errorOrNull()}",
            conflict.errorOrNull() is com.flowtimer.sensor.domain.SensorFailure.ProfileStale,
        )
    }

    @Test
    fun `saveCandidateRevision allocates above retired history and binds the parent`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null).getOrNull()!!
        repository.saveNewRevision(draft(), expectedActiveRevision = 1).getOrNull()!!
        // Revision 1 is RETIRED now; the candidate must allocate 3, not reuse.
        val candidate = repository.saveCandidateRevision(
            draft().copy(revision = 99, status = ProfileStatus.ACTIVE),
            expectedActiveRevision = 2,
        ).getOrNull()!!
        assertEquals(3, candidate.revision)
        assertEquals(2, candidate.parentRevision)
        assertEquals(ProfileStatus.CANDIDATE, candidate.status)

        // Stale parent expectation is typed, not Unknown.
        val stale = repository.saveCandidateRevision(draft(), expectedActiveRevision = 1)
        assertTrue(stale.errorOrNull() is com.flowtimer.sensor.domain.SensorFailure.ProfileStale)
    }

    @Test
    fun `noteValidatedSetFor only counts while the parent revision stays active`() = runTest {
        repository.saveNewRevision(draft(), expectedActiveRevision = null).getOrNull()!!
        val candidate = repository.saveCandidateRevision(draft(), expectedActiveRevision = 1).getOrNull()!!
        val wrongParent = repository.noteValidatedSetFor(
            EXERCISE, DEVICE, candidate.revision, "set-1", expectedParentRevision = 99,
        )
        assertTrue(wrongParent.errorOrNull() is com.flowtimer.sensor.domain.SensorFailure.ProfileStale)

        val ok = repository.noteValidatedSetFor(
            EXERCISE, DEVICE, candidate.revision, "set-1", expectedParentRevision = 1,
        )
        assertEquals(SetValidationOutcome.PENDING, ok.getOrNull())
    }

    @Test
    fun `rotation axis is normalized on write`() = runTest {
        val saved = repository.saveNewRevision(
            draft().copy(rotationAxis = listOf(2.0, 0.0, 0.0)),
            expectedActiveRevision = null,
        ).getOrNull()!!
        assertEquals(listOf(1.0, 0.0, 0.0), saved.rotationAxis)
        val loaded = repository.load(EXERCISE, DEVICE).getOrNull()!!
        assertEquals(listOf(1.0, 0.0, 0.0), loaded.rotationAxis)
    }

    @Test
    fun `wildly off-norm stored axis loads as typed invalid`() = runTest {
        dao.insert(validEntity(revision = 1).copy(rotationAxis = "5.0,0.0,0.0"))
        val loaded = repository.load(EXERCISE, DEVICE)
        assertTrue(
            "off-norm axis must be ProfileInvalid, was ${loaded.errorOrNull()}",
            loaded.errorOrNull() is com.flowtimer.sensor.domain.SensorFailure.ProfileInvalid,
        )
    }

    // --- Fixtures -----------------------------------------------------------

    private fun draft(
        exerciseId: String = EXERCISE,
        deviceId: String = DEVICE,
    ) = CalibrationProfile(
        exerciseId = exerciseId,
        deviceId = deviceId,
        rotationAxis = listOf(1.0, 0.0, 0.0),
        gyroBias = listOf(0.01, -0.02, 0.0),
        repTemplate = template(),
        expectedProminence = 42.0,
        qualityScore = 0.9,
        schemaVersion = CalibrationProfile.PROFILE_SCHEMA_VERSION,
        engineVersion = RepEngineVersion.V2_RELIABLE,
        signalKind = RepSignalKind.SIGNED_GYRO_PROJECTION,
        detectionThreshold = 18.5,
        noiseFloor = 1.25,
        expectedDurationMs = 2600.0,
        revision = 1,
        parentRevision = null,
        status = ProfileStatus.ACTIVE,
        validatedSetCount = 0,
        accelThreshold = 0.16,
        templateThreshold = 0.7,
        minQualityScore = 0.55,
        dtwBand = 8,
    )

    private fun template(): List<Double> =
        (0 until TemplateMatcher.TEMPLATE_LENGTH).map { sin(it * 0.4) }

    private fun validEntity(
        revision: Int,
        status: String = ProfileStatus.ACTIVE.name,
        parentRevision: Int? = null,
    ) = CalibrationProfileEntity(
        exerciseId = EXERCISE,
        deviceId = DEVICE,
        revision = revision,
        parentRevision = parentRevision,
        status = status,
        validatedSetCount = 0,
        schemaVersion = CalibrationProfile.PROFILE_SCHEMA_VERSION,
        engineVersion = RepEngineVersion.V2_RELIABLE.name,
        signalKind = RepSignalKind.SIGNED_GYRO_PROJECTION.name,
        rotationAxis = "1.0,0.0,0.0",
        gyroBias = "0.01,-0.02,0.0",
        repTemplate = template().joinToString(","),
        expectedProminence = 42.0,
        qualityScore = 0.9,
        detectionThreshold = 18.5,
        noiseFloor = 1.25,
        expectedDurationMs = 2600.0,
        accelThreshold = 0.16,
        templateThreshold = 0.7,
        minQualityScore = 0.55,
        dtwBand = 8,
        updatedAtMs = 1_700_000_000_000L,
    )

    /** Macht die Elternrevision (1) der aktiven Revision (2) unlesbar. */
    private suspend fun corruptActiveParent() {
        val parent = dao.byRevision(EXERCISE, DEVICE, 1)!!
        dao.update(parent.copy(repTemplate = "kaputt"))
    }

    private companion object {
        const val EXERCISE = "e1"
        const val DEVICE = "AA:BB:CC:DD:EE:FF"
        const val OTHER_DEVICE = "11:22:33:44:55:66"
    }
}
