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
) {

    private val importer = TrackImporter(context, dao, probe, clock)

    fun observeAll(): Flow<List<RestTrackEntity>> = dao.observeAll()

    suspend fun import(uri: Uri): RestTrackEntity = importer.import(uri)

    /** @return false when the row was already gone. */
    suspend fun remove(id: Long): Boolean {
        val track = dao.byId(id) ?: return false
        dao.deleteById(id)
        fileFor(track).delete()
        return true
    }

    suspend fun markPlayed(id: Long, atMs: Long) = dao.markPlayed(id, atMs)

    fun fileFor(track: RestTrackEntity): File = RestTrackFiles.file(context, track.fileName)
}
