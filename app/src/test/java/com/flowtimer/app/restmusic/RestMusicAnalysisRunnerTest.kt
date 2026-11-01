package com.flowtimer.app.restmusic

import android.content.Context
import androidx.room3.Room
import androidx.test.core.app.ApplicationProvider
import com.flowtimer.app.data.db.FlowtimerDatabase
import com.flowtimer.app.data.db.RestTrackDao
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.audio.AnalysisLimits
import com.flowtimer.audio.BandEnvelope
import com.flowtimer.audio.DropCandidate
import com.flowtimer.audio.FrameEnergy
import com.flowtimer.audio.TrackAnalysis
import com.flowtimer.audio.Waveform
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

/**
 * Die Analyse laeuft im Hintergrund, also muessen Zustand, Schreibpfad und
 * Fehlerbehandlung ohne Geraet und ohne echten Dekoder belegbar sein: ein
 * Fake-Analyzer liefert die [TrackAnalysis], die Zeile das Ergebnis.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class RestMusicAnalysisRunnerTest {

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
    }

    @Test
    fun `a successful run writes the analysis and clears the state`() = runTest {
        val id = insert()
        lateinit var runner: RestMusicAnalysisRunner
        val seenDuringRun = mutableListOf<AnalysisState?>()
        val analyzer = FakeAnalyzer { analysis() }.apply {
            onProgressSeen = { seenDuringRun += runner.states.value[id] }
        }
        runner = runner(analyzer)

        runner.enqueue(id)
        assertEquals(AnalysisState.Queued, runner.states.value[id])

        // Room schreibt auf einem eigenen Executor: ein leerer Scheduler sagt
        // nichts ueber den Auftrag. Der Zustand verschwindet erst nach dem
        // Schreiben der Zeile, also ist das der richtige Aufhaengepunkt.
        runner.states.first { it[id] == null }

        val row = dao.byId(id)!!
        assertEquals(RestTrackEntity.ANALYSIS_CURRENT, row.analysisVersion)
        assertArrayEquals(
            WaveformCodec.encode(List(Waveform.COLUMN_COUNT) { 1_000 }),
            row.waveform,
        )
        assertEquals("16000", row.dropsMsCsv)
        assertEquals(16_000L, row.primaryDropMs)
        assertEquals(0.8, row.gain, 1e-9)
        assertEquals(listOf<AnalysisState?>(AnalysisState.Running(0.5f)), seenDuringRun)
        assertTrue(runner.states.value.isEmpty())
        assertArrayEquals(byteArrayOf(10, 4, 20, 8), row.envelope)
    }

    @Test
    fun `an upgrade from an older analysis keeps the markers and adds the envelope`() = runTest {
        val id = insert(dropsMsCsv = "30000,61250", primaryDropMs = 61_250, analysisVersion = 2)
        val runner = runner(FakeAnalyzer { analysis() })

        runner.enqueue(id)
        runner.states.first { it[id] == null }

        val row = dao.byId(id)!!
        assertEquals(RestTrackEntity.ANALYSIS_CURRENT, row.analysisVersion)
        assertEquals("30000,61250", row.dropsMsCsv)
        assertEquals(61_250L, row.primaryDropMs)
        assertArrayEquals(byteArrayOf(10, 4, 20, 8), row.envelope)
    }

    @Test
    fun `outdated rows are queued, unanalysed failed and current rows are not`() = runTest {
        val outdated = insert(fileName = "old.mp3", dropsMsCsv = "30000", primaryDropMs = 30_000, analysisVersion = 2)
        insert(fileName = "new.mp3", analysisVersion = RestTrackEntity.ANALYSIS_UNANALYSED)
        insert(fileName = "failed.mp3", analysisVersion = RestTrackEntity.ANALYSIS_FAILED)
        insert(fileName = "current.mp3", analysisVersion = RestTrackEntity.ANALYSIS_CURRENT)
        val analyzer = FakeAnalyzer { analysis() }
        val runner = runner(analyzer)

        runner.enqueueOutdated()
        runner.states.first { it[outdated] == null }

        assertEquals(listOf("old.mp3"), analyzer.calls)
        assertEquals(RestTrackEntity.ANALYSIS_CURRENT, dao.byId(outdated)!!.analysisVersion)
    }

    @Test
    fun `a rejected track is marked failed with the reason code`() = runTest {
        val id = insert()
        val analyzer = FakeAnalyzer {
            throw TrackAnalysisRejected(AnalysisLimits.TOO_SHORT)
        }

        val runner = runner(analyzer)
        runner.enqueue(id)
        runner.states.first { it[id] == AnalysisState.Failed(AnalysisLimits.TOO_SHORT) }

        val row = dao.byId(id)!!
        assertEquals(RestTrackEntity.ANALYSIS_FAILED, row.analysisVersion)
        assertEquals(0, row.waveform.size)
        assertEquals("", row.dropsMsCsv)
        assertEquals(0L, row.primaryDropMs)
    }

    @Test
    fun `two jobs run one after another and never together`() = runTest {
        val first = insert("a.mp3")
        val second = insert("b.mp3")
        val analyzer = FakeAnalyzer { analysis() }

        val runner = runner(analyzer)
        runner.enqueue(first)
        runner.enqueue(second)
        runner.states.first { it.isEmpty() }

        assertEquals(2, analyzer.calls.size)
        assertEquals(1, analyzer.maxConcurrent)
        assertEquals(RestTrackEntity.ANALYSIS_CURRENT, dao.byId(first)!!.analysisVersion)
        assertEquals(RestTrackEntity.ANALYSIS_CURRENT, dao.byId(second)!!.analysisVersion)
        assertTrue(runner.states.value.isEmpty())
    }

    @Test
    fun `a retry after a failure can succeed`() = runTest {
        val id = insert()
        var broken = true
        val analyzer = FakeAnalyzer {
            if (broken) throw IllegalStateException("kaputt") else analysis()
        }

        val runner = runner(analyzer)
        runner.enqueue(id)
        runner.states.first { it[id] == AnalysisState.Failed("kaputt") }
        assertEquals(RestTrackEntity.ANALYSIS_FAILED, dao.byId(id)!!.analysisVersion)

        broken = false
        runner.retry(id)
        runner.states.first { it[id] == null }

        assertEquals(RestTrackEntity.ANALYSIS_CURRENT, dao.byId(id)!!.analysisVersion)
        assertTrue(runner.states.value.isEmpty())
    }

    @Test
    fun `an unknown id does nothing`() = runTest {
        val analyzer = FakeAnalyzer { analysis() }
        val runner = runner(analyzer)

        runner.enqueue(404)
        runner.states.first { it.isEmpty() }

        assertTrue(analyzer.calls.isEmpty())
        assertTrue(runner.states.value.isEmpty())
    }

    private fun kotlinx.coroutines.test.TestScope.runner(
        analyzer: TrackAnalyzer,
    ): RestMusicAnalysisRunner = RestMusicAnalysisRunner(
        dao = dao,
        fileFor = { track -> File(context.cacheDir, track.fileName) },
        analyzer = analyzer,
        scope = this,
        ioDispatcher = UnconfinedTestDispatcher(testScheduler, "analysis-io"),
    )

    private suspend fun insert(
        fileName: String = "song.mp3",
        durationMs: Long = 60_000,
        dropsMsCsv: String = "",
        primaryDropMs: Long = 0,
        analysisVersion: Int = RestTrackEntity.ANALYSIS_UNANALYSED,
    ): Long = dao.insert(
        RestTrackEntity(
            title = "Song",
            fileName = fileName,
            durationMs = durationMs,
            waveform = ByteArray(0),
            dropsMsCsv = dropsMsCsv,
            primaryDropMs = primaryDropMs,
            analysisVersion = analysisVersion,
            createdAt = 1,
        ),
    )

    private fun analysis(durationMs: Long = 60_000): TrackAnalysis = TrackAnalysis(
        durationMs = durationMs,
        waveform = Waveform(List(Waveform.COLUMN_COUNT) { 1_000 }),
        drops = listOf(DropCandidate(16_000, 7.5)),
        gain = 0.8,
        envelope = BandEnvelope(
            frameMs = FrameEnergy.FRAME_MS,
            total = byteArrayOf(10, 20),
            bass = byteArrayOf(4, 8),
        ),
    )

    private class FakeAnalyzer(
        private val onAnalyze: () -> TrackAnalysis,
    ) : TrackAnalyzer {

        val calls = mutableListOf<String>()
        var maxConcurrent = 0
        var onProgressSeen: (Float) -> Unit = {}

        private var concurrent = 0

        override suspend fun analyze(
            file: File,
            durationMs: Long,
            onProgress: (Float) -> Unit,
        ): TrackAnalysis {
            concurrent++
            maxConcurrent = maxOf(maxConcurrent, concurrent)
            calls += file.name
            try {
                // The delay is what lets the second job try the mutex early.
                delay(10)
                onProgress(0.5f)
                onProgressSeen(0.5f)
                return onAnalyze()
            } finally {
                concurrent--
            }
        }
    }
}
