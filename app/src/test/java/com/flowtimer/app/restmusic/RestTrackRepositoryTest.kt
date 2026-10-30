package com.flowtimer.app.restmusic

import android.content.Context
import android.net.Uri
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.db.RestTrackDao
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * The repository is the only thing that deletes audio files, and deletion is
 * the one operation where a half-done state is user-visible: a row that points
 * at a missing file fails at playback time, in the middle of a rest.
 */
@RunWith(RobolectricTestRunner::class)
class RestTrackRepositoryTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var db: FlowtimerDatabase
    private lateinit var dao: RestTrackDao

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(context, FlowtimerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        dao = db.restTrackDao()
    }

    @After
    fun tearDown() {
        db.close()
        RestTrackFiles.directory(context).deleteRecursively()
    }

    @Test
    fun importThenRemoveDeletesRowAndFile() = runTest {
        val repository = repository()
        val track = repository.import(Uri.fromFile(source("song.mp3")))
        val file = repository.fileFor(track)
        assertTrue(file.isFile)

        assertTrue(repository.remove(track.id))

        assertNull(dao.byId(track.id))
        assertFalse(file.exists())
    }

    @Test
    fun removingAnUnknownIdIsNotAnError() = runTest {
        assertFalse(repository().remove(404))
    }

    @Test
    fun removingWhenTheFileIsAlreadyGoneStillDropsTheRow() = runTest {
        val repository = repository()
        val track = repository.import(Uri.fromFile(source("song.mp3")))
        assertTrue(repository.fileFor(track).delete())

        assertTrue(repository.remove(track.id))
        assertNull(dao.byId(track.id))
    }

    @Test
    fun observeAllSeesImportsAndStaysOrdered() = runTest {
        val repository = repository()
        val first = repository.import(Uri.fromFile(source("a.mp3")))
        val second = repository.import(Uri.fromFile(source("b.mp3")))

        assertEquals(listOf(first.id, second.id), repository.observeAll().first().map { it.id })
    }

    @Test
    fun markPlayedIsPersisted() = runTest {
        val repository = repository()
        val track = repository.import(Uri.fromFile(source("song.mp3")))

        repository.markPlayed(track.id, atMs = 1_234)

        assertEquals(1_234, dao.byId(track.id)!!.lastPlayedAt)
    }

    @Test
    fun saveDropsStoresSortedTimesAndKeepsAValidPrimary() = runTest {
        val repository = repository()
        val track = repository.import(Uri.fromFile(source("song.mp3")))

        // Unsorted input plus a negative value: the editor may hand over both,
        // and neither may reach the persisted timeline.
        repository.saveDrops(track.id, listOf(30_000, -1, 10_000, 20_000), primaryMs = 20_000)

        val row = dao.byId(track.id)!!
        assertEquals("10000,20000,30000", row.dropsMsCsv)
        assertEquals(20_000L, row.primaryDropMs)
    }

    @Test
    fun saveDropsFallsBackToTheFirstDropWhenThePrimaryIsUnknown() = runTest {
        val repository = repository()
        val track = repository.import(Uri.fromFile(source("song.mp3")))

        repository.saveDrops(track.id, listOf(9_000, 5_000), primaryMs = 7_000)

        val row = dao.byId(track.id)!!
        assertEquals("5000,9000", row.dropsMsCsv)
        assertEquals(5_000L, row.primaryDropMs)
    }

    @Test
    fun saveDropsWithoutDropsClearsListAndPrimary() = runTest {
        val repository = repository()
        val track = repository.import(Uri.fromFile(source("song.mp3")))
        repository.saveDrops(track.id, listOf(5_000), primaryMs = 5_000)

        repository.saveDrops(track.id, emptyList(), primaryMs = 5_000)

        val row = dao.byId(track.id)!!
        assertEquals("", row.dropsMsCsv)
        assertEquals(0L, row.primaryDropMs)
    }

    private fun repository(): RestTrackRepository =
        RestTrackRepository(context, dao, FakeMediaProbe { 120_000 })

    private fun source(name: String): File {
        val directory = File(context.cacheDir, "repo-src").apply { mkdirs() }
        return File(directory, name).apply { writeBytes(ByteArray(4)) }
    }
}
