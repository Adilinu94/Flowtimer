package com.flowtimer.app.restmusic

import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.app.service.TimerPhase
import com.flowtimer.app.service.TimerState
import java.io.File
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Welle-3-Akzeptanz ohne Geraet: der Orchestrator spricht nur ueber Ports mit
 * der Aussenwelt, der Fake-Player hat eine Seek-Latenz (N6) und eine eigene Uhr.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RestMusicOrchestratorTest {

    @Test
    fun restStartLoadsSeeksAndPlays() = runTest {
        val f = fixture()

        val deadline = f.clock.nowMs + 30_000
        f.orchestrator.onTimerState(rest(deadline))

        assertEquals(listOf(1L), f.player.loads)
        assertEquals(listOf(15_000L), f.player.seeks)
        assertTrue(f.player.isPlaying)
        assertEquals(
            RestMusicUiState.Playing("Track 1", dropMs = 45_000, startMs = 15_000),
            f.orchestrator.uiState.value,
        )
    }

    @Test
    fun nudgingRealignsWithoutReloadingOrReseekingInsideTheTolerance() = runTest {
        val f = fixture()
        val start = f.clock.nowMs
        f.orchestrator.onTimerState(rest(start + 30_000))

        f.clock.nowMs = start + 5_000
        val nudged = f.clock.nowMs + 40_000
        f.orchestrator.onTimerState(rest(nudged))

        assertEquals(1, f.player.loads.size)
        assertEquals(listOf(15_000L, 5_000L), f.player.seeks)

        // Naechster Tick 500 ms spaeter: die Position liegt im 300-ms-Band,
        // ein zweiter Seek waere die Schleife aus T-24-08.
        f.clock.nowMs += 500
        f.orchestrator.onTimerState(rest(nudged))
        assertEquals(2, f.player.seeks.size)
    }

    @Test
    fun aRestAsLongAsTheDropStartsAtZeroAndNeverNegative() = runTest {
        val f = fixture(tracks = listOf(track(1, drops = "15000", primary = 15_000)))

        f.orchestrator.onTimerState(rest(f.clock.nowMs + 15_000, restSeconds = 15))

        assertEquals(
            RestMusicUiState.Playing("Track 1", dropMs = 15_000, startMs = 0),
            f.orchestrator.uiState.value,
        )
        // Start null: der Player steht nach load schon bei 0, ein Seek waere sinnlos.
        assertTrue(f.player.seeks.all { it >= 0L })
    }

    @Test
    fun aRestLongerThanTheLastDropDoesNotStartAndNamesTheLimit() = runTest {
        val f = fixture()

        f.orchestrator.onTimerState(rest(f.clock.nowMs + 90_000, restSeconds = 90))

        assertEquals(RestMusicUiState.NoFit("Track 1", maxRestSec = 45), f.orchestrator.uiState.value)
        assertTrue("stop" in f.player.calls)
        assertFalse(f.player.isPlaying)
    }

    @Test
    fun aSecondaryDropIsUsedWhenThePrimaryIsTooEarly() = runTest {
        val f = fixture(
            tracks = listOf(track(1, drops = "45000,75000", primary = 45_000)),
        )

        f.orchestrator.onTimerState(rest(f.clock.nowMs + 60_000, restSeconds = 60))

        assertEquals(listOf(15_000L), f.player.seeks)
        assertEquals(
            RestMusicUiState.Playing("Track 1", dropMs = 75_000, startMs = 15_000),
            f.orchestrator.uiState.value,
        )
    }

    @Test
    fun theLatencyOffsetMovesTheStartForward() = runTest {
        val f = fixture(offsetMs = 120)

        f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))

        assertEquals(listOf(14_880L), f.player.seeks)
        assertEquals(
            RestMusicUiState.Playing("Track 1", dropMs = 45_000, startMs = 14_880),
            f.orchestrator.uiState.value,
        )
    }

    @Test
    fun pausingPausesAndTheNextRunningTickResumesAligned() = runTest {
        val f = fixture()
        val start = f.clock.nowMs
        val deadline = start + 30_000
        f.orchestrator.onTimerState(rest(deadline))

        f.clock.nowMs = start + 2_000
        f.orchestrator.onTimerState(
            TimerState(
                phase = TimerPhase.Paused,
                sessionActive = true,
                restTargetSeconds = 30,
                targetEndElapsed = null,
            ),
        )
        assertFalse(f.player.isPlaying)

        f.orchestrator.onTimerState(rest(deadline))
        assertTrue(f.player.isPlaying)
        assertEquals(1, f.player.seeks.size)
    }

    @Test
    fun overtimeKeepsTheSongPlaying() = runTest {
        val f = fixture()
        val start = f.clock.nowMs
        val deadline = start + 30_000
        f.orchestrator.onTimerState(rest(deadline))

        f.clock.nowMs = deadline + 5_000
        f.orchestrator.onTimerState(
            TimerState(
                phase = TimerPhase.Overtime,
                sessionActive = true,
                restTargetSeconds = 30,
                targetEndElapsed = deadline,
            ),
        )

        assertTrue(f.player.isPlaying)
        assertTrue("stop" !in f.player.calls)
    }

    @Test
    fun measurementIsEmittedOnceAtTheRestEndWithTheAudibleDelta() = runTest {
        val f = fixture(offsetMs = 120)
        val deadline = f.clock.nowMs + 30_000
        f.orchestrator.onTimerState(rest(deadline))

        // The tick arrives 200 ms late. The 120-ms seek latency of the fake
        // means the file position at the deadline is 240 ms behind the drop;
        // adding the offset back leaves the audible delta at -120 ms.
        f.clock.nowMs = deadline + 200
        f.orchestrator.onTimerState(overtime(deadline))

        val measurement = f.measurements.single()
        assertEquals(45_000L, measurement.dropMs)
        assertEquals(deadline, measurement.deadlineElapsedMs)
        assertEquals(14_880L, measurement.startMs)
        assertEquals(44_760L, measurement.positionAtDeadlineMs)
        assertEquals(-240L, measurement.deltaMs)
        assertEquals(120, measurement.offsetMs)
        assertEquals(-120L, measurement.audibleDeltaMs)

        f.orchestrator.onTimerState(overtime(deadline))
        assertEquals(1, f.measurements.size)
    }

    @Test
    fun endingTheSessionStopsTheSong() = runTest {
        val f = fixture()
        f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))

        f.orchestrator.onTimerState(
            TimerState(
                phase = TimerPhase.Idle,
                sessionActive = false,
                restTargetSeconds = 0,
                targetEndElapsed = null,
            ),
        )

        assertFalse(f.player.isPlaying)
        assertTrue("stop" in f.player.calls)
        assertEquals(RestMusicUiState.Off, f.orchestrator.uiState.value)
    }

    @Test
    fun afterTheRestTheNextSongIsPreparedWithoutPlaying() = runTest {
        val f = fixture(
            tracks = listOf(track(1), track(2)),
            mode = RestMusicMode.RANDOM,
            random = Random(7),
        )
        f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))
        val first = f.library.played.single()

        f.player.pause()
        f.clock.nowMs += 30_000
        f.orchestrator.onTimerState(
            TimerState(
                phase = TimerPhase.Idle,
                sessionActive = true,
                restTargetSeconds = 0,
                targetEndElapsed = null,
            ),
        )

        assertEquals(2, f.player.loads.size)
        assertNotEquals(first, f.player.loads.last())
        assertFalse(f.player.isPlaying)
    }

    @Test
    fun randomNeverRepeatsTheSameSongTwiceInARow() = runTest {
        val f = fixture(
            tracks = listOf(track(1), track(2), track(3)),
            mode = RestMusicMode.RANDOM,
            random = Random(7),
        )

        repeat(5) {
            f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))
            f.orchestrator.onTimerState(
                TimerState(
                    phase = TimerPhase.Idle,
                    sessionActive = true,
                    restTargetSeconds = 0,
                    targetEndElapsed = null,
                ),
            )
            f.clock.nowMs += 60_000
        }

        val played = f.library.played
        assertEquals(5, played.size)
        for (index in 1 until played.size) {
            assertNotEquals(played[index - 1], played[index])
        }
    }

    @Test
    fun previewPlaysFromThreeSecondsBeforeTheDropAndStopsByItself() = runTest {
        val f = fixture()
        f.orchestrator.setPreviewMode(true)
        f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))
        assertTrue(f.player.calls.isEmpty())

        f.orchestrator.preview(1, dropMs = 45_000)
        assertEquals(listOf(42_000L), f.player.seeks)
        assertTrue(f.player.isPlaying)

        advanceTimeBy(5_000)
        assertFalse(f.player.isPlaying)
    }

    @Test
    fun transientFocusLossPausesAndRegainRealigns() = runTest {
        val f = fixture()
        val start = f.clock.nowMs
        val deadline = start + 30_000
        f.orchestrator.onTimerState(rest(deadline))

        f.clock.nowMs = start + 3_000
        f.player.events.tryEmit(PlayerInterruption.FocusLostTransient)
        assertFalse(f.player.isPlaying)

        f.orchestrator.onTimerState(rest(deadline))
        assertFalse(f.player.isPlaying)

        f.player.events.tryEmit(PlayerInterruption.FocusRegained)
        assertTrue(f.player.isPlaying)
    }

    @Test
    fun headphonesUnpluggedKeepsTheSongPaused() = runTest {
        val f = fixture()
        val deadline = f.clock.nowMs + 30_000
        f.orchestrator.onTimerState(rest(deadline))
        val playsBefore = f.player.calls.count { it == "play" }

        f.player.events.tryEmit(PlayerInterruption.HeadphonesUnplugged)
        assertFalse(f.player.isPlaying)

        f.clock.nowMs += 1_000
        f.orchestrator.onTimerState(rest(deadline))

        assertFalse(f.player.isPlaying)
        assertEquals(playsBefore, f.player.calls.count { it == "play" })
    }

    @Test
    fun playbackFailurePausesStopsAndNamesTheSong() = runTest {
        val f = fixture()
        val deadline = f.clock.nowMs + 30_000
        f.orchestrator.onTimerState(rest(deadline))

        f.player.events.tryEmit(PlayerInterruption.PlaybackFailed)

        assertEquals(RestMusicUiState.PlaybackFailed("Track 1"), f.orchestrator.uiState.value)
        assertFalse(f.player.isPlaying)
        assertTrue("stop" in f.player.calls)

        val playsBefore = f.player.calls.count { it == "play" }
        f.clock.nowMs += 1_000
        f.orchestrator.onTimerState(rest(deadline))
        assertEquals(playsBefore, f.player.calls.count { it == "play" })
    }

    @Test
    fun aMissingFileFailsBeforeThePlayerLoads() = runTest {
        val f = fixture()
        f.library.exists = false

        f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))

        assertEquals(RestMusicUiState.PlaybackFailed("Track 1"), f.orchestrator.uiState.value)
        assertTrue(f.player.loads.isEmpty())
        assertTrue("stop" in f.player.calls)
        assertFalse(f.player.isPlaying)
    }

    @Test
    fun theNextRestAfterAPlaybackFailureTriesAgain() = runTest {
        val f = fixture()
        val deadline = f.clock.nowMs + 30_000
        f.orchestrator.onTimerState(rest(deadline))
        f.player.events.tryEmit(PlayerInterruption.PlaybackFailed)

        f.clock.nowMs = deadline + 1_000
        f.orchestrator.onTimerState(
            TimerState(
                phase = TimerPhase.Idle,
                sessionActive = true,
                restTargetSeconds = 0,
                targetEndElapsed = null,
            ),
        )
        f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))

        assertTrue(f.player.isPlaying)
    }

    @Test
    fun permanentFocusLossNeverAutoResumes() = runTest {
        val f = fixture()
        val deadline = f.clock.nowMs + 30_000
        f.orchestrator.onTimerState(rest(deadline))

        f.player.events.tryEmit(PlayerInterruption.FocusLostPermanent)
        assertFalse(f.player.isPlaying)

        f.clock.nowMs += 1_000
        f.orchestrator.onTimerState(rest(deadline))
        assertFalse(f.player.isPlaying)

        f.clock.nowMs = deadline + 1_000
        f.orchestrator.onTimerState(
            TimerState(
                phase = TimerPhase.Idle,
                sessionActive = true,
                restTargetSeconds = 0,
                targetEndElapsed = null,
            ),
        )
        f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))

        assertTrue(f.player.isPlaying)
    }

    @Test
    fun editorPreviewStartsWithPreRollBeforeTheDropAndBlocksTimerTicks() = runTest {
        val f = fixture(seekLatencyMs = 0)
        try {
            f.orchestrator.startEditorPreview(1, 45_000)

            // Four seconds of build-up before the marker.
            assertTrue(f.player.isPlaying)
            assertTrue(f.orchestrator.editorPlaying.value)
            assertEquals(41_000L, f.orchestrator.editorPosition.value)
            assertEquals(41_000L, f.player.seeks.last())

            f.orchestrator.onTimerState(rest(f.clock.nowMs + 30_000))
            assertEquals(41_000L, f.orchestrator.editorPosition.value)

            f.orchestrator.stopEditorPreview()
            assertFalse(f.player.isPlaying)
            assertFalse(f.orchestrator.editorPlaying.value)
        } finally {
            f.orchestrator.stopEditorPreview()
        }
    }

    @Test
    fun editorPreviewPreRollIsClampedAtTheSongStart() = runTest {
        val f = fixture(seekLatencyMs = 0)
        try {
            f.orchestrator.startEditorPreview(1, 2_500)

            assertEquals(0L, f.player.seeks.last())
        } finally {
            f.orchestrator.stopEditorPreview()
        }
    }

    @Test
    fun editorPositionIsTheHeardPositionAfterTheLatencyOffset() = runTest {
        val f = fixture(seekLatencyMs = 0, offsetMs = 120)
        try {
            f.orchestrator.startEditorPreview(1, 45_000)

            assertEquals(41_000L, f.player.seeks.last())
            assertEquals(40_880L, f.orchestrator.editorPosition.value)
        } finally {
            f.orchestrator.stopEditorPreview()
        }
    }

    @Test
    fun editorPreviewSeekRestartsWithPreRollAndKeepsPlaying() = runTest {
        val f = fixture(seekLatencyMs = 0)
        try {
            f.orchestrator.startEditorPreview(1, 45_000)

            f.orchestrator.seekEditorPreview(60_000)

            assertTrue(f.player.isPlaying)
            assertEquals(56_000L, f.orchestrator.editorPosition.value)
            assertEquals(56_000L, f.player.seeks.last())
        } finally {
            f.orchestrator.stopEditorPreview()
        }
    }

    @Test
    fun editorPreviewTogglePausesAndRestartsBeforeTheDrop() = runTest {
        val f = fixture(seekLatencyMs = 0)
        try {
            f.orchestrator.startEditorPreview(1, 45_000)

            f.orchestrator.toggleEditorPreview()
            assertFalse(f.player.isPlaying)
            assertFalse(f.orchestrator.editorPlaying.value)

            f.orchestrator.toggleEditorPreview()
            assertTrue(f.player.isPlaying)
            assertTrue(f.orchestrator.editorPlaying.value)
            assertEquals(41_000L, f.player.seeks.last())
        } finally {
            f.orchestrator.stopEditorPreview()
        }
    }

    @Test
    fun editorPreviewLoopsAtTheEnd() = runTest {
        val f = fixture(seekLatencyMs = 0)
        try {
            f.orchestrator.startEditorPreview(1, 45_000)

            // 139 s nach dem abgeschlossenen Seek auf 41 s steht der Player am Songende.
            f.clock.nowMs = 1_139_120
            advanceTimeBy(120)

            assertEquals(2, f.player.seeks.count { it == 41_000L })
        } finally {
            f.orchestrator.stopEditorPreview()
        }
    }

    private fun TestScope.fixture(
        tracks: List<RestTrackEntity> = listOf(track(1)),
        mode: RestMusicMode = RestMusicMode.FIXED,
        trackId: Long = 1,
        offsetMs: Int = 0,
        random: Random = Random.Default,
        seekLatencyMs: Long = 120L,
    ): Fixture {
        val scope = CoroutineScope(UnconfinedTestDispatcher(testScheduler))
        return Fixture(scope, tracks, mode, trackId, offsetMs, random, seekLatencyMs)
    }

    private class Fixture(
        scope: CoroutineScope,
        tracks: List<RestTrackEntity>,
        mode: RestMusicMode,
        trackId: Long,
        offsetMs: Int,
        random: Random,
        seekLatencyMs: Long,
    ) {
        val clock = FakeClock()
        val player = FakePlayer(clock, seekLatencyMs)
        val library = FakeLibrary(tracks)
        val measurements = mutableListOf<RestMusicMeasurement>()
        val preferences = FakePreferences().apply {
            modeFlow.value = mode
            trackIdFlow.value = trackId
            offsetFlow.value = offsetMs
        }
        val orchestrator = RestMusicOrchestrator(
            player = player,
            library = library,
            settings = preferences,
            scope = scope,
            clock = { clock.nowMs },
            now = { clock.nowMs },
            random = random,
            onMeasurement = { measurements += it },
        )
    }

    private fun rest(deadline: Long, restSeconds: Int = 30) = TimerState(
        phase = TimerPhase.Running,
        sessionActive = true,
        restTargetSeconds = restSeconds,
        targetEndElapsed = deadline,
    )

    private fun overtime(deadline: Long, restSeconds: Int = 30) = TimerState(
        phase = TimerPhase.Overtime,
        sessionActive = true,
        restTargetSeconds = restSeconds,
        targetEndElapsed = deadline,
    )

    private fun track(
        id: Long,
        drops: String = "45000",
        primary: Long = 45_000,
        durationMs: Long = 180_000,
        gain: Double = 1.0,
    ) = RestTrackEntity(
        id = id,
        title = "Track $id",
        fileName = "track$id.m4a",
        durationMs = durationMs,
        waveform = ByteArray(0),
        dropsMsCsv = drops,
        primaryDropMs = primary,
        gain = gain,
        analysisVersion = RestTrackEntity.ANALYSIS_CURRENT,
        createdAt = 0,
    )

    private class FakeClock(var nowMs: Long = 1_000_000L)

    private class FakePlayer(
        private val clock: FakeClock,
        private val seekLatencyMs: Long = 120L,
    ) : RestMusicPlayer {

        val events = MutableSharedFlow<PlayerInterruption>(extraBufferCapacity = 8)
        override val interruptions: Flow<PlayerInterruption> = events

        val calls = mutableListOf<String>()
        val loads = mutableListOf<Long>()
        val seeks = mutableListOf<Long>()

        override var currentTrackId: Long? = null
            private set

        override var isPlaying: Boolean = false
            private set

        private var anchorMs = 0L
        private var anchorAtMs = clock.nowMs
        private var pendingSeekMs: Long? = null
        private var pendingSeekAtMs = 0L

        override val positionMs: Long
            get() {
                val pending = pendingSeekMs
                if (pending != null && clock.nowMs >= pendingSeekAtMs) {
                    pendingSeekMs = null
                    anchorMs = pending
                    anchorAtMs = pendingSeekAtMs
                }
                if (pendingSeekMs != null) return anchorMs
                return if (isPlaying) anchorMs + (clock.nowMs - anchorAtMs) else anchorMs
            }

        override fun load(trackId: Long, file: File, gain: Float) {
            calls += "load:$trackId"
            loads += trackId
            currentTrackId = trackId
            anchorMs = 0
            anchorAtMs = clock.nowMs
            pendingSeekMs = null
            isPlaying = false
        }

        override fun seekTo(positionMs: Long) {
            calls += "seek"
            seeks += positionMs
            pendingSeekMs = positionMs
            pendingSeekAtMs = clock.nowMs + seekLatencyMs
        }

        override fun play() {
            calls += "play"
            if (!isPlaying) {
                anchorMs = positionMs
                anchorAtMs = clock.nowMs
                isPlaying = true
            }
        }

        override fun pause() {
            calls += "pause"
            if (isPlaying) {
                anchorMs = positionMs
                anchorAtMs = clock.nowMs
                isPlaying = false
            }
        }

        override fun stop() {
            calls += "stop"
            isPlaying = false
            anchorMs = 0
            pendingSeekMs = null
        }

        override fun release() {
            calls += "release"
        }
    }

    private class FakeLibrary(tracks: List<RestTrackEntity>) : RestMusicLibrary {
        val rows = MutableStateFlow(tracks)
        val played = mutableListOf<Long>()
        var exists = true

        override fun observeAll(): Flow<List<RestTrackEntity>> = rows

        override suspend fun markPlayed(id: Long, atMs: Long) {
            played += id
        }

        override fun fileFor(track: RestTrackEntity): File = File(track.fileName)

        override fun exists(track: RestTrackEntity): Boolean = exists
    }

    private class FakePreferences : RestMusicPreferences {
        val modeFlow = MutableStateFlow(RestMusicMode.OFF)
        val trackIdFlow = MutableStateFlow(RestMusicSettings.NO_TRACK)
        val offsetFlow = MutableStateFlow(0)
        val lastFlow = MutableStateFlow(RestMusicSettings.NO_TRACK)

        override val mode: Flow<RestMusicMode> get() = modeFlow
        override val trackId: Flow<Long> get() = trackIdFlow
        override val latencyOffsetMs: Flow<Int> get() = offsetFlow
        override val lastTrackId: Flow<Long> get() = lastFlow

        override suspend fun saveLastTrackId(id: Long) {
            lastFlow.value = id
        }
    }
}
