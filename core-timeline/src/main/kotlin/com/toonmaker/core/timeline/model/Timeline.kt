package com.toonmaker.core.timeline.model

import kotlinx.serialization.Serializable

@Serializable
data class Track(
    val id: String,
    val type: TrackType,
    val name: String = type.displayName,
    /** Clips ordered by [Clip.startUs]; clips on one track never overlap. */
    val clips: List<Clip> = emptyList(),
    val locked: Boolean = false,
    val hidden: Boolean = false,
    val muted: Boolean = false,
    val solo: Boolean = false,
    val volumePercent: Int = 100,
) {
    val endUs: Long get() = clips.maxOfOrNull { it.endUs } ?: 0L
}

@Serializable
data class Timeline(
    val tracks: List<Track>,
    val fps: Int = 30,
) {
    val durationUs: Long get() = tracks.maxOfOrNull { it.endUs } ?: 0L

    fun track(trackId: String): Track? = tracks.firstOrNull { it.id == trackId }

    fun firstTrackOf(type: TrackType): Track? = tracks.firstOrNull { it.type == type }

    fun findClip(clipId: String): ClipLocation? {
        tracks.forEach { track ->
            track.clips.forEach { clip -> if (clip.id == clipId) return ClipLocation(track, clip) }
        }
        return null
    }

    fun allClips(): List<Clip> = tracks.flatMap { it.clips }

    companion object {
        /** A new project's timeline: one empty track of each kind. */
        fun empty(fps: Int = 30): Timeline = Timeline(
            tracks = TrackType.entries.map { Track(id = "track-${it.name.lowercase()}", type = it) },
            fps = fps,
        )
    }
}

data class ClipLocation(val track: Track, val clip: Clip)
