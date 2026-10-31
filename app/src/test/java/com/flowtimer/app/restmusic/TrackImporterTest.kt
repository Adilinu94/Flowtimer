package com.flowtimer.app.restmusic

import android.content.Context
import android.net.Uri
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.db.RestTrackDao
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.audio.AnalysisLimits
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/** The real retriever yields nothing under Robolectric; the seam is the point. */
internal class FakeMediaProbe(private val duration: (Uri) -> Long?) : MediaProbe {
    override fun durationMs(uri: Uri): Long? = duration(uri)
}

/**
 * The import path is where a user's file first touches app storage, so the two
 * promises under test are: a successful import leaves exactly one file and one
 * row, and a failed one leaves neither.
 */
@RunWith(RobolectricTestRunner::class)
class TrackImporterTest {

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
    fun importCopiesTheFileAndWritesAnUnanalysedRow() = runTest {
        val track = importer { 185_000 }.import(Uri.fromFile(source("Bankdruecken Beat.mp3", 3)))

        val copied = RestTrackFiles.file(context, track.fileName)
        assertTrue(copied.isFile)
        assertEquals(3, copied.readBytes().size)
        assertTrue(track.fileName.endsWith(".mp3"))
        assertEquals("Bankdruecken Beat", track.title)
        assertEquals(185_000, track.durationMs)
        assertEquals(RestTrackEntity.ANALYSIS_UNANALYSED, track.analysisVersion)
        assertEquals("", track.dropsMsCsv)
        assertEquals(0, track.primaryDropMs)
        assertEquals(0, track.waveform.size)

        val stored = dao.byId(track.id)!!
        assertEquals(track.id, stored.id)
        assertEquals(track.title, stored.title)
        assertEquals(track.fileName, stored.fileName)
        assertEquals(track.durationMs, stored.durationMs)
    }

    @Test
    fun aNameWithoutExtensionGetsTheFallbackExtension() = runTest {
        val track = importer { 60_000 }.import(Uri.fromFile(source("Song ohne Endung", 1)))

        assertTrue(track.fileName.endsWith(".${TrackImporter.DEFAULT_EXTENSION}"))
        assertEquals("Song ohne Endung", track.title)
    }

    @Test
    fun aFailedDurationReadLeavesNeitherFileNorRow() = runTest {
        try {
            importer { null }.import(Uri.fromFile(source("x.mp3", 7)))
            fail("expected TrackImportException")
        } catch (_: TrackImportException) {
            // expected
        }

        assertTrue(dao.all().isEmpty())
        assertTrue(RestTrackFiles.directory(context).listFiles().isNullOrEmpty())
    }

    @Test
    fun anUnreadableSourceLeavesNothingBehind() = runTest {
        val missing = File(File(context.cacheDir, "nowhere"), "missing.mp3")

        try {
            importer { 60_000 }.import(Uri.fromFile(missing))
            fail("expected TrackImportException")
        } catch (_: TrackImportException) {
            // expected
        }

        assertTrue(dao.all().isEmpty())
        assertTrue(RestTrackFiles.directory(context).listFiles().isNullOrEmpty())
    }

    @Test
    fun aTooShortSourceIsRejectedBeforeCopying() = runTest {
        try {
            importerWithDurations(sourceDurationMs = 10_000, copiedDurationMs = 60_000)
                .import(Uri.fromFile(source("short.mp3", 3)))
            fail("expected TrackImportException")
        } catch (e: TrackImportException) {
            assertEquals(AnalysisLimits.TOO_SHORT, e.reason)
        }

        assertTrue(dao.all().isEmpty())
        assertFalse(RestTrackFiles.directory(context).exists())
    }

    @Test
    fun aTooLongSourceIsRejectedBeforeCopying() = runTest {
        try {
            importerWithDurations(sourceDurationMs = 800_000, copiedDurationMs = 60_000)
                .import(Uri.fromFile(source("long.mp3", 3)))
            fail("expected TrackImportException")
        } catch (e: TrackImportException) {
            assertEquals(AnalysisLimits.TOO_LONG, e.reason)
        }

        assertTrue(dao.all().isEmpty())
        assertFalse(RestTrackFiles.directory(context).exists())
    }

    @Test
    fun aSourceWithoutDurationFallsBackToTheCopiedFile() = runTest {
        val track = importerWithDurations(sourceDurationMs = null, copiedDurationMs = 60_000)
            .import(Uri.fromFile(source("unknown.m4a", 4)))

        assertEquals(60_000, track.durationMs)
        assertTrue(RestTrackFiles.file(context, track.fileName).isFile)
        assertEquals(1, dao.all().size)
    }

    @Test
    fun aCopiedFileThatTurnsOutTooLongIsDeleted() = runTest {
        try {
            importerWithDurations(sourceDurationMs = 60_000, copiedDurationMs = 800_000)
                .import(Uri.fromFile(source("grew.mp3", 5)))
            fail("expected TrackImportException")
        } catch (e: TrackImportException) {
            assertEquals(AnalysisLimits.TOO_LONG, e.reason)
        }

        assertTrue(dao.all().isEmpty())
        assertTrue(RestTrackFiles.directory(context).listFiles().isNullOrEmpty())
    }

    @Test
    fun importingTheSameFileTwiceCreatesTwoFilesAndTwoRows() = runTest {
        val source = source("same.mp3", 2)
        val importer = importer { 60_000 }

        val first = importer.import(Uri.fromFile(source))
        val second = importer.import(Uri.fromFile(source))

        assertNotEquals(first.fileName, second.fileName)
        assertTrue(RestTrackFiles.file(context, first.fileName).isFile)
        assertTrue(RestTrackFiles.file(context, second.fileName).isFile)
        assertEquals(listOf(first.id, second.id), dao.all().map { it.id })
    }

    @Test
    fun aNameThatIsOnlyAnExtensionGetsAPlaceholderTitle() = runTest {
        val track = importer { 60_000 }.import(Uri.fromFile(source(".mp3", 1)))

        assertEquals("Unbenannt", track.title)
        assertTrue(track.fileName.endsWith(".mp3"))
        assertTrue(RestTrackFiles.file(context, track.fileName).isFile)
    }

    private fun importer(durationMs: () -> Long?): TrackImporter =
        TrackImporter(context, dao, FakeMediaProbe { durationMs() })

    /**
     * Source preflight runs first, the copied-file check second. The counter
     * keeps that order explicit without depending on URI internals.
     */
    private fun importerWithDurations(
        sourceDurationMs: Long?,
        copiedDurationMs: Long?,
    ): TrackImporter {
        var calls = 0
        return TrackImporter(
            context,
            dao,
            FakeMediaProbe { if (calls++ == 0) sourceDurationMs else copiedDurationMs },
        )
    }

    private fun source(name: String, bytes: Int): File {
        val directory = File(context.cacheDir, "import-src").apply { mkdirs() }
        return File(directory, name).apply { writeBytes(ByteArray(bytes)) }
    }
}
