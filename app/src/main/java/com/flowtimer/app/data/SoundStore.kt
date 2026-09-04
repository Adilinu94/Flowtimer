package com.flowtimer.app.data

import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import java.io.File

/**
 * Owns the custom-chime storage under filesDir/sounds (POL-02).
 * At most one file lives there at a time: a successful import deletes every
 * other file, and the startup cleanup removes files the active preference
 * no longer points at (e.g. after switching back to a system sound).
 */
object SoundStore {

    private const val DIR_NAME = "sounds"
    private const val FILE_PREFIX = "custom_chime_"

    private fun soundsDir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { mkdirs() }

    /**
     * Copies [src] into the store and deletes every previously stored file.
     * Returns the new file's Uri, or null on failure (best-effort, D-28 —
     * a partial file is removed so nothing accumulates on errors either).
     */
    fun import(context: Context, src: Uri): Uri? {
        val dir = soundsDir(context)
        val dest = File(dir, "$FILE_PREFIX${System.currentTimeMillis()}")
        val copied = try {
            context.contentResolver.openInputStream(src)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            } != null
        } catch (_: Exception) {
            false
        }
        if (!copied) {
            dest.delete()
            return null
        }
        dir.listFiles()?.forEach { file ->
            if (file != dest) file.delete()
        }
        return Uri.fromFile(dest)
    }

    /** Deletes every stored file except the one [activeUri] references. */
    fun cleanup(context: Context, activeUri: String) {
        val activePath = if (activeUri.isNotEmpty()) activeUri.toUri().path else null
        soundsDir(context).listFiles()?.forEach { file ->
            if (file.absolutePath != activePath) file.delete()
        }
    }

    /**
     * Whether [uri] points at a file this store imported. Lets the UI show
     * which of the two sound sources is actually active — the two buttons
     * used to render identically regardless of the selection.
     */
    fun isImported(uri: String): Boolean =
        uri.isNotEmpty() && uri.toUri().path?.contains("/$DIR_NAME/$FILE_PREFIX") == true
}
