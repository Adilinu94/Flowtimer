package com.flowtimer.app.restmusic

import android.content.Context
import android.net.Uri
import com.flowtimer.app.data.db.RestTrackDao
import com.flowtimer.app.entity.RestTrackEntity
import kotlinx.coroutines.flow.Flow
import java.io.File

/**
 * The rest-music library: rows in `rest_tracks`, audio under
 * `filesDir/resttracks/`.
 *
 * The row is the source of truth. A file without a row is unreachable, so
 * [remove] deletes the row first and treats a missing file as already done —
 * a half-finished delete must never leave a listed song that cannot play.
 */
class RestTrackRepository(
    private val context: Context,
    private val dao: RestTrackDao,
    probe: MediaProbe,
    clock: () -> Long = System::currentTimeMillis,
) : RestMusicLibrary {

    private val importer = TrackImporter(context, dao, probe, clock)

    override fun observeAll(): Flow<List<RestTrackEntity>> = dao.observeAll()

    suspend fun import(uri: Uri): RestTrackEntity = importer.import(uri)

    /** @return false when the row was already gone. */
    suspend fun remove(id: Long): Boolean {
        val track = dao.byId(id) ?: return false
        dao.deleteById(id)
        fileFor(track).delete()
        return true
    }

    override suspend fun markPlayed(id: Long, atMs: Long) = dao.markPlayed(id, atMs)

    suspend fun track(id: Long): RestTrackEntity? = dao.byId(id)

    /**
     * Editor-Speichern: die Marker ersetzen die alte Liste, alles andere an der
     * Analyse bleibt stehen. Sortiert, damit eine unsortierte Eingabe nie zu
     * einer Zeitachse mit Ruempfen wird (T-23-05); der Haupt-Drop muss in der
     * Liste liegen, sonst zeigt er ins Nichts.
     */
    suspend fun saveDrops(id: Long, drops: List<Long>, primaryMs: Long) {
        val ordered = drops.filter { it >= 0 }.sorted()
        val primary = if (primaryMs in ordered) primaryMs else ordered.firstOrNull() ?: 0
        dao.updateDrops(id, DropTimes.toCsv(ordered), primary)
    }

    override fun fileFor(track: RestTrackEntity): File = RestTrackFiles.file(context, track.fileName)

    override fun exists(track: RestTrackEntity): Boolean = fileFor(track).isFile
}
