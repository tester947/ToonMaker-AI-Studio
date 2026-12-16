package com.toonmaker.core.media.storage

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The app's private folders. Imported media is never copied here; projects keep references
 * to the user's own files. Cache and temp can be cleared without touching originals.
 *
 * ```
 * ToonMaker/
 *   projects/ characters/ assets/ audio/
 *   models/language/ models/speech/
 *   media_cache/ exports/ temp/
 * ```
 */
@Singleton
class StorageLayout @Inject constructor(@ApplicationContext private val context: Context) {
    val root: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, "ToonMaker")

    val projects get() = dir("projects")
    val characters get() = dir("characters")
    val assets get() = dir("assets")
    val audio get() = dir("audio")
    val languageModels get() = dir("models/language")
    val speechModels get() = dir("models/speech")
    val mediaCache get() = dir("media_cache")
    val exports get() = dir("exports")
    val temp get() = dir("temp")

    private fun dir(path: String): File = File(root, path).apply { mkdirs() }

    fun sizeOf(file: File): Long = if (file.isDirectory) file.listFiles().orEmpty().sumOf { sizeOf(it) } else file.length()

    fun usage(): StorageUsage = StorageUsage(
        exportsBytes = sizeOf(exports),
        cacheBytes = sizeOf(mediaCache) + sizeOf(temp) + sizeOf(context.cacheDir),
        modelsBytes = sizeOf(languageModels) + sizeOf(speechModels),
        freeBytes = root.usableSpace,
    )

    /** Deletes cached thumbnails, proxies and temp files. Never touches originals or exports. */
    fun clearCache() {
        listOf(mediaCache, temp, context.cacheDir).forEach { dir -> dir.listFiles()?.forEach { it.deleteRecursively() } }
    }
}

data class StorageUsage(val exportsBytes: Long, val cacheBytes: Long, val modelsBytes: Long, val freeBytes: Long)
