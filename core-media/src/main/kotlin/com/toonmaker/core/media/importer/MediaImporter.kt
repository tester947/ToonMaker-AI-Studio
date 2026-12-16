package com.toonmaker.core.media.importer

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.toonmaker.core.common.IdGenerator
import com.toonmaker.core.common.model.MediaAsset
import com.toonmaker.core.common.model.MediaKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ImportResult {
    data class Imported(val asset: MediaAsset) : ImportResult
    data class Failed(val message: String) : ImportResult
}

/**
 * Reads metadata from a user-selected document and keeps a persistent read grant to it.
 * The file itself is never copied or modified.
 */
@Singleton
class MediaImporter @Inject constructor(@ApplicationContext private val context: Context) {
    private val resolver: ContentResolver get() = context.contentResolver

    suspend fun import(uri: Uri, projectId: String, expected: MediaKind): ImportResult = withContext(Dispatchers.IO) {
        try {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (e: SecurityException) {
            // Some providers don't offer persistable grants; the file stays usable this session.
        }
        val mime = resolver.getType(uri)
        val kind = kindOf(mime) ?: expected
        var name = uri.lastPathSegment ?: "Media"
        var size = 0L
        try {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getColumnIndex(OpenableColumns.DISPLAY_NAME).takeIf { it >= 0 }?.let { name = c.getString(it) ?: name }
                    c.getColumnIndex(OpenableColumns.SIZE).takeIf { it >= 0 && !c.isNull(it) }?.let { size = c.getLong(it) }
                }
            }
        } catch (e: Exception) {
            return@withContext ImportResult.Failed("Couldn't read that file")
        }

        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val hasVideo = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            var width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            if (rotation == 90 || rotation == 270) width = height.also { height = width }

            when {
                kind == MediaKind.VIDEO && !hasVideo -> ImportResult.Failed("$name has no video track")
                kind == MediaKind.AUDIO && !hasAudio -> ImportResult.Failed("$name has no audio track")
                kind != MediaKind.IMAGE && durationMs <= 0 -> ImportResult.Failed("$name has an unknown length or unsupported format")
                else -> ImportResult.Imported(
                    MediaAsset(
                        id = IdGenerator.Random.newId(),
                        projectId = projectId,
                        uri = uri.toString(),
                        kind = kind,
                        displayName = name,
                        mimeType = mime,
                        durationUs = durationMs * 1_000,
                        width = width,
                        height = height,
                        sizeBytes = size,
                        hasAudio = hasAudio,
                        importedAtMs = System.currentTimeMillis(),
                    ),
                )
            }
        } catch (e: RuntimeException) {
            ImportResult.Failed("$name isn't a supported media file")
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun kindOf(mime: String?): MediaKind? = when {
        mime == null -> null
        mime.startsWith("video/") -> MediaKind.VIDEO
        mime.startsWith("audio/") -> MediaKind.AUDIO
        mime.startsWith("image/") -> MediaKind.IMAGE
        else -> null
    }
}

/** Detects when a user-selected file was moved, deleted or its permission revoked. */
@Singleton
class MediaAccessChecker @Inject constructor(@ApplicationContext private val context: Context) {
    suspend fun isAccessible(uri: String): Boolean = withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openFileDescriptor(Uri.parse(uri), "r")?.use { true } ?: false
        } catch (e: Exception) {
            false
        }
    }

    suspend fun missing(assets: List<MediaAsset>): Set<String> =
        assets.filterNot { isAccessible(it.uri) }.map { it.id }.toSet()
}
