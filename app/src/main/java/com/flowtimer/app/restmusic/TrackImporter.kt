package com.flowtimer.app.restmusic

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.flowtimer.app.data.db.RestTrackDao
import com.flowtimer.app.entity.RestTrackEntity
import com.flowtimer.audio.AnalysisLimits
import java.io.File
import java.util.UUID

/**
 * An import that could not be completed. The copied file is already removed.
 * [reason] is an [AnalysisLimits] code when the duration was the problem, so
 * the library can name the concrete limit instead of a generic failure.
 */
class TrackImportException(
    message: String,
    cause: Throwable? = null,
    val reason: String? = null,
) : Exception(message, cause)

/**
 * Where imported audio lives. The stored name is always a fresh UUID plus the
 * source extension: two imports of the same song must not overwrite each other,
 * and a hostile display name must never be able to address a path outside this
 * folder.
 */
object RestTrackFiles {
    const val DIRECTORY = "resttracks"

    fun directory(context: Context): File = File(context.filesDir, DIRECTORY)

    fun file(context: Context, fileName: String): File = File(directory(context), fileName)
}

/**
 * Narrow seam over [MediaMetadataRetriever]: the retriever returns nothing
 * under Robolectric, so the importer's failure handling would be untestable
 * without it.
 */
interface MediaProbe {
    fun durationMs(uri: Uri): Long?
}

class MediaMetadataProbe(
    private val context: Context,
    private val newRetriever: () -> MediaMetadataRetriever = ::MediaMetadataRetriever,
) : MediaProbe {

    override fun durationMs(uri: Uri): Long? {
        val retriever = newRetriever()
        return try {
            when (uri.scheme) {
                "file" -> uri.path?.let(retriever::setDataSource)
                else -> retriever.setDataSource(context, uri)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull()
                ?.takeIf { it > 0 }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }
}

/**
 * Copies a picked document into the rest-music folder and records it.
 *
 * The order is copy → read duration → insert so that every failure has exactly
 * one cleanup: the copied file is deleted and no row survives. The reverse
 * order would leave a row pointing at a file that was never written.
 */
class TrackImporter(
    private val context: Context,
    private val dao: RestTrackDao,
    private val probe: MediaProbe,
    private val clock: () -> Long = System::currentTimeMillis,
) {

    companion object {
        /** Used when the picked document has no usable extension. */
        const val DEFAULT_EXTENSION = "audio"
    }

    suspend fun import(uri: Uri): RestTrackEntity {
        // Preflight on the source. A two-hour file must not be copied first
        // just to be rejected by the analyser afterwards. A provider that
        // cannot answer leaves the check to the copied file below.
        probe.durationMs(uri)?.let { sourceDurationMs ->
            AnalysisLimits.rejectReason(sourceDurationMs)?.let { reason ->
                throw TrackImportException("Quelle $uri: $reason", reason = reason)
            }
        }

        val directory = RestTrackFiles.directory(context)
        if (!directory.isDirectory && !directory.mkdirs()) {
            throw TrackImportException("Ordner ${directory.absolutePath} nicht anlegbar")
        }

        val displayName = displayName(uri)
        val fileName = "${UUID.randomUUID()}.${extensionOf(displayName)}"
        val target = File(directory, fileName)

        try {
            copyTo(uri, target)
            val durationMs = probe.durationMs(Uri.fromFile(target))
                ?: throw TrackImportException("Dauer von '$displayName' nicht lesbar")
            AnalysisLimits.rejectReason(durationMs)?.let { reason ->
                throw TrackImportException("Dauer von '$displayName': $reason", reason = reason)
            }

            val track = RestTrackEntity(
                title = displayName.substringBeforeLast('.', displayName).ifBlank { "Unbenannt" },
                fileName = fileName,
                durationMs = durationMs,
                waveform = ByteArray(0),
                dropsMsCsv = "",
                primaryDropMs = 0,
                analysisVersion = RestTrackEntity.ANALYSIS_UNANALYSED,
                createdAt = clock(),
            )
            return track.copy(id = dao.insert(track))
        } catch (t: Throwable) {
            target.delete()
            throw t
        }
    }

    private fun copyTo(uri: Uri, target: File) {
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw TrackImportException("Quelle '$uri' nicht lesbar")
            input.use { source ->
                target.outputStream().use { sink -> source.copyTo(sink) }
            }
        } catch (e: TrackImportException) {
            throw e
        } catch (t: Throwable) {
            // A missing file throws FileNotFoundException; the caller only
            // needs to know "this import did not work", not why.
            throw TrackImportException("Quelle '$uri' nicht lesbar", t)
        }
    }

    private fun displayName(uri: Uri): String {
        val fromProvider = runCatching {
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
        // Both separators: a file:// URI keeps the platform's separators, and
        // on a Windows host (Robolectric) that is a backslash.
        val fromUri = uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() }
        return fromProvider?.takeIf { it.isNotBlank() } ?: fromUri ?: "Unbenannt"
    }

    // Nur 1..5 Zeichen aus a-z/0-9 ueberleben; alles andere waere ein Pfadfragment.
    private fun extensionOf(name: String): String {
        val raw = name.substringAfterLast('.', "").lowercase()
        return raw.takeIf { candidate ->
            candidate.length in 1..5 && candidate.all { it in 'a'..'z' || it in '0'..'9' }
        } ?: DEFAULT_EXTENSION
    }
}
