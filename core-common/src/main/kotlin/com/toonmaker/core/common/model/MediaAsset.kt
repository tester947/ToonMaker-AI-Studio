package com.toonmaker.core.common.model

enum class MediaKind { VIDEO, AUDIO, IMAGE }

/**
 * A reference to a user-selected file. The app never copies or modifies the original;
 * it keeps the document URI (with a persisted read grant) and checks it is still reachable.
 */
data class MediaAsset(
    val id: String,
    val projectId: String,
    val uri: String,
    val kind: MediaKind,
    val displayName: String,
    val mimeType: String?,
    val durationUs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val hasAudio: Boolean,
    val importedAtMs: Long,
)
