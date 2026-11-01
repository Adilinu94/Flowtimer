package com.flowtimer.app.restmusic

import com.flowtimer.app.data.db.RestTrackDao
import com.flowtimer.app.entity.RestTrackEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Was der Nutzer ueber einen laufenden Analyse-Auftrag sieht. Ein erfolgreicher
 * Lauf verschwindet aus der Map — danach traegt die Zeile das Ergebnis
 * (`analysisVersion` = [RestTrackEntity.ANALYSIS_CURRENT]), und ein Zustand waere nur ein zweiter Wahrheitsstand.
 */
sealed interface AnalysisState {
    data object Queued : AnalysisState

    data class Running(val progress: Float) : AnalysisState

    /** [reason] ist ein Code aus [com.flowtimer.audio.AnalysisLimits] oder eine Meldung des Dekoders. */
    data class Failed(val reason: String?) : AnalysisState
}

/**
 * Fuehrt die Song-Analyse im Hintergrund aus (Bauplan §8, N5).
 *
 * Ein Mutex, kein Pool: zwei MediaCodec-Dekoder gleichzeitig wuerden den
 * Speicher verdoppeln und die Bibliothek bei mehreren Importen ausbremsen.
 * Je Zeile gibt es hoechstens einen offenen Auftrag; ein zweiter `enqueue`
 * waehrend eines Laufs wird ignoriert, `retry` nach einem Fehler ist erlaubt.
 * Ob ein Auftrag offen ist, sagt allein [states] — ein zweites Buchfuehrungs-
 * Set daneben waere genau die Stelle, an der ein `retry` kurz nach `Failed`
 * verloren ginge.
 */
class RestMusicAnalysisRunner(
    private val dao: RestTrackDao,
    private val fileFor: (RestTrackEntity) -> File,
    private val analyzer: TrackAnalyzer,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    private val _states = MutableStateFlow<Map<Long, AnalysisState>>(emptyMap())
    val states: StateFlow<Map<Long, AnalysisState>> = _states.asStateFlow()

    private val mutex = Mutex()
    private val guard = Any()

    fun enqueue(id: Long) {
        synchronized(guard) {
            val current = _states.value[id]
            if (current is AnalysisState.Queued || current is AnalysisState.Running) return
            update(id, AnalysisState.Queued)
        }
        scope.launch {
            try {
                mutex.withLock { withContext(ioDispatcher) { process(id) } }
            } finally {
                // Ein abgebrochener Lauf darf keinen Zustand hinterlassen, den
                // niemand mehr aufloest — terminale Zustaende bleiben stehen.
                _states.update { map ->
                    when (map[id]) {
                        is AnalysisState.Queued, is AnalysisState.Running -> map - id
                        else -> map
                    }
                }
            }
        }
    }

    /**
     * Reiht jede Zeile ein, deren Analyse aelter als der aktuelle Stand ist.
     * Unanalysierte und gescheiterte Zeilen bleiben beim Nutzer: die einen
     * laufen schon nach dem Import, die anderen startet er bewusst neu.
     */
    suspend fun enqueueOutdated() {
        dao.all()
            .filter { it.analysisVersion in 1 until RestTrackEntity.ANALYSIS_CURRENT }
            .forEach { enqueue(it.id) }
    }

    /** Nach einem Fehler oder einer Ablehnung derselbe Weg wie beim ersten Mal. */
    fun retry(id: Long) = enqueue(id)

    /** Nach dem Loeschen: der Zustand darf die Zeile nicht ueberleben. */
    fun forget(id: Long) {
        synchronized(guard) { _states.update { it - id } }
    }

    private suspend fun process(id: Long) {
        val track = dao.byId(id)
        if (track == null) {
            // Unbekannte oder gerade geloeschte Zeile: kein Zustand, kein Dekoder.
            _states.update { it - id }
            return
        }

        update(id, AnalysisState.Running(0f))
        val analysis = try {
            analyzer.analyze(fileFor(track), track.durationMs) { progress ->
                update(id, AnalysisState.Running(progress))
            }
        } catch (rejected: TrackAnalysisRejected) {
            markFailed(id, rejected.reason)
            return
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (t: Throwable) {
            markFailed(id, t.message)
            return
        }

        // Eine Zeile aus einem aelteren Analyse-Stand traegt Marker, die der
        // Nutzer im Editor geprueft oder verschoben haben kann. Das Upgrade
        // erneuert nur Wellenform, Huellkurve und Gain; die Marker bleiben.
        val keptDrops = DropTimes.parse(track.dropsMsCsv)
            .takeIf { track.analysisVersion in 1 until RestTrackEntity.ANALYSIS_CURRENT }
            ?.takeIf { it.isNotEmpty() }
        dao.updateAnalysis(
            id = id,
            waveform = WaveformCodec.encode(analysis.waveform.peaks),
            dropsMsCsv = keptDrops?.let(DropTimes::toCsv)
                ?: DropTimes.toCsv(analysis.drops.map { it.timeMs }),
            primaryDropMs = if (keptDrops != null) {
                track.primaryDropMs.takeIf { it in keptDrops } ?: keptDrops.first()
            } else {
                analysis.primaryDrop?.timeMs ?: 0
            },
            gain = analysis.gain,
            analysisVersion = RestTrackEntity.ANALYSIS_CURRENT,
            envelope = EnvelopeCodec.encode(analysis.envelope),
        )
        _states.update { it - id }
    }

    private suspend fun markFailed(id: Long, reason: String?) {
        // Version -1 macht den Song fuer die Pause unnutzbar (E7); ein alter
        // Wellenform-Rest wuerde sonst zu einer Analyse gehoeren, die es nicht
        // mehr gibt.
        dao.updateAnalysis(
            id = id,
            waveform = ByteArray(0),
            dropsMsCsv = "",
            primaryDropMs = 0,
            gain = 1.0,
            analysisVersion = RestTrackEntity.ANALYSIS_FAILED,
            envelope = ByteArray(0),
        )
        update(id, AnalysisState.Failed(reason))
    }

    private fun update(id: Long, state: AnalysisState) {
        _states.update { it + (id to state) }
    }
}
