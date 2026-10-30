package com.flowtimer.app.data.db

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.entity.RestTrackEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * `rest_tracks` is new in v10 and unlike the journal it is partly BLOB. The
 * round trip has to prove that the waveform survives byte for byte and that an
 * unanalysed track is stored as "version 0 + empty", not as a magic drop value.
 */
@RunWith(RobolectricTestRunner::class)
class RestTrackDaoTest {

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
    fun roundTripKeepsPlaceholdersAndWaveformBytes() = runTest {
        val dao = db.restTrackDao()
        val waveform = byteArrayOf(1, 2, -3, -4)
        val id = dao.insert(
            track(title = "Beat", fileName = "a.mp3", waveform = waveform, createdAt = 1_000),
        )

        val stored = dao.byId(id)!!
        assertEquals("Beat", stored.title)
        assertEquals("a.mp3", stored.fileName)
        assertEquals(185_000, stored.durationMs)
        assertEquals(waveform.toList(), stored.waveform.toList())
        assertEquals("", stored.dropsMsCsv)
        assertEquals(0, stored.primaryDropMs)
        assertEquals(1.0, stored.gain, 0.0)
        assertEquals(RestTrackEntity.ANALYSIS_UNANALYSED, stored.analysisVersion)
        assertEquals(0, stored.lastPlayedAt)
    }

    @Test
    fun observeAllIsOldestFirstAndSurvivesLaterEdits() = runTest {
        val dao = db.restTrackDao()
        val second = dao.insert(track(title = "Zweiter", fileName = "b.mp3", createdAt = 2_000))
        val first = dao.insert(track(title = "Erster", fileName = "a.mp3", createdAt = 1_000))

        assertEquals(listOf(first, second), dao.observeAll().first().map { it.id })

        dao.markPlayed(first, atMs = 9_000)
        val after = dao.observeAll().first()
        assertEquals(listOf(first, second), after.map { it.id })
        assertEquals(9_000, after.first().lastPlayedAt)
    }

    @Test
    fun markPlayedOnlyTouchesItsRow() = runTest {
        val dao = db.restTrackDao()
        val a = dao.insert(track(title = "A", fileName = "a.mp3", createdAt = 1))
        val b = dao.insert(track(title = "B", fileName = "b.mp3", createdAt = 2))

        dao.markPlayed(b, atMs = 42)

        assertEquals(0, dao.byId(a)!!.lastPlayedAt)
        assertEquals(42, dao.byId(b)!!.lastPlayedAt)
    }

    @Test
    fun deleteRemovesOnlyTheGivenRow() = runTest {
        val dao = db.restTrackDao()
        val a = dao.insert(track(title = "A", fileName = "a.mp3", createdAt = 1))
        val b = dao.insert(track(title = "B", fileName = "b.mp3", createdAt = 2))

        dao.deleteById(a)

        assertNull(dao.byId(a))
        assertEquals(listOf(b), dao.all().map { it.id })
    }

    private fun track(
        title: String,
        fileName: String,
        waveform: ByteArray = ByteArray(0),
        createdAt: Long,
    ) = RestTrackEntity(
        title = title,
        fileName = fileName,
        durationMs = 185_000,
        waveform = waveform,
        dropsMsCsv = "",
        primaryDropMs = 0,
        createdAt = createdAt,
    )
}
