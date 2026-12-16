package com.toonmaker.core.timeline.model

import kotlinx.serialization.Serializable

/** Track kinds in their default top-to-bottom display order. */
@Serializable
enum class TrackType(val displayName: String, val isAudio: Boolean, val isVisual: Boolean) {
    VIDEO("Video", isAudio = false, isVisual = true),
    IMAGE("Images", isAudio = false, isVisual = true),
    CHARACTER("Characters", isAudio = false, isVisual = true),
    ANIMATION("Animation", isAudio = false, isVisual = true),
    VOICE("Voice", isAudio = true, isVisual = false),
    MUSIC("Music", isAudio = true, isVisual = false),
    SOUND_EFFECT("Sound effects", isAudio = true, isVisual = false),
    SUBTITLE("Subtitles", isAudio = false, isVisual = true),
    TEXT("Text", isAudio = false, isVisual = true);

    /** Whether a clip that lives on this track may be moved onto [other]. */
    fun acceptsClipsFrom(other: TrackType): Boolean =
        this == other || (isAudio && other.isAudio) || (setOf(this, other) == setOf(SUBTITLE, TEXT))
}
