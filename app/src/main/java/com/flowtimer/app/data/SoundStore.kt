package com.flowtimer.app.data

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import java.io.File

/**
 * Cleans up the custom-chime storage under filesDir/sounds (POL-02).
 *
 * The "own file" option is gone (2026-10-20, user decision): the sound is
 * either the picked system sound or the spoken time announcement. What is
 * left of the old feature is its leftovers — a file in filesDir/sounds from
 * an earlier install. The startup cleanup removes every stored file the
 * active preference no longer points at, so nothing accumulates.
 */
object SoundStore {

    private const val DIR_NAME = "sounds"
    private const val FILE_PREFIX = "custom_chime_"

    private fun soundsDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    /** Deletes every stored file except the one [activeUri] references. */
    fun cleanup(context: Context, activeUri: String) {
        val activePath = if (activeUri.isNotEmpty()) activeUri.toUri().path else null
        soundsDir(context).listFiles()?.forEach { file ->
            if (file.absolutePath != activePath) file.delete()
        }
    }

    /** Whether [uri] points at a file this store used to own. */
    fun isImported(uri: String): Boolean =
        uri.isNotEmpty() && uri.toUri().path?.contains("/$DIR_NAME/$FILE_PREFIX") == true
}
