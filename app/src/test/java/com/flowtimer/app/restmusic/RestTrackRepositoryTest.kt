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

    private fun repository(): RestTrackRepository =
        RestTrackRepository(context, dao, FakeMediaProbe { 120_000 })

    private fun source(name: String): File {
        val directory = File(context.cacheDir, "repo-src").apply { mkdirs() }
        return File(directory, name).apply { writeBytes(ByteArray(4)) }
    }
}
