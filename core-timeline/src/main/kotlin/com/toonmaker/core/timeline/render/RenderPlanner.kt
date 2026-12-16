package com.toonmaker.core.timeline.render

import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.Track
import com.toonmaker.core.timeline.model.TrackType

/**
 * Turns the timeline into a [RenderPlan] for the first working version's media pipeline:
 * the first video track becomes the picture, and each unmuted audio track becomes a layer
 * mixed on top. Anything the pipeline can't render yet is reported as a warning rather
 * than silently dropped.
 */
object RenderPlanner {
    fun plan(timeline: Timeline): RenderPlan {
        val warnings = mutableListOf<String>()
        val videoTrack = timeline.firstTrackOf(TrackType.VIDEO)
        val anySolo = timeline.tracks.any { it.solo && it.type.isAudio }

        val videoClips = videoTrack
            ?.takeUnless { it.hidden }
            ?.clips.orEmpty()
            .filter { it.enabled && it.assetId != null }
            .sortedBy { it.startUs }
        if (videoTrack?.hidden == true && videoTrack.clips.isNotEmpty()) warnings += "The video track is hidden"

        if (videoClips.isNotEmpty() && videoClips.first().startUs > 0) {
            warnings += "The export starts at the first video clip"
        }
        if (videoClips.zipWithNext().any { (a, b) -> b.startUs > a.endUs }) {
            warnings += "Gaps between video clips are closed in the export"
        }
        if (videoClips.any { it.transitionIn != null }) warnings += "Transitions are not rendered yet"
        if (timeline.allClips().any { it.speedPercent != 100 }) {
            warnings += "Speed changes are not rendered yet, clips play at 1x"
        }

        val videoGainFactor = trackGain(videoTrack, anySolo = anySolo)
        var cursor = 0L
        val video = videoClips.map { clip ->
            segment(clip, videoGainFactor, cursor).also { cursor += it.durationUs }
        }
        val duration = cursor
        val videoOffset = videoClips.firstOrNull()?.startUs ?: 0L

        val audioLayers = timeline.tracks
            .filter { it.type.isAudio && it.clips.isNotEmpty() }
            .mapNotNull { track ->
                val gain = trackGain(track, anySolo)
                if (gain == 0f) return@mapNotNull null
                val clips = track.clips.filter { it.enabled && it.assetId != null }.sortedBy { it.startUs }
                if (clips.isEmpty()) return@mapNotNull null
                if (clips.first().startUs > videoOffset || clips.zipWithNext().any { (a, b) -> b.startUs > a.endUs }) {
                    warnings += "${track.name}: gaps are closed, audio plays back to back from the start"
                }
                AudioLayer(track.type, fitAudio(clips, gain, duration))
            }
            .filter { it.segments.isNotEmpty() }

        timeline.tracks
            .filter { it.type.isVisual && it.type != TrackType.VIDEO && it.clips.isNotEmpty() }
            .forEach { warnings += "${it.name} are not rendered in this version" }
        if (timeline.allClips().any { it.volumePercent > 100 } || timeline.tracks.any { it.volumePercent > 100 }) {
            warnings += "Volume above 100% is limited to 100% to avoid clipping"
        }

        return RenderPlan(video = video, audioLayers = audioLayers, durationUs = duration, warnings = warnings.distinct())
    }

    private fun trackGain(track: Track?, anySolo: Boolean): Float = when {
        track == null -> 1f
        track.muted -> 0f
        anySolo && track.type.isAudio && !track.solo -> 0f
        else -> track.volumePercent / 100f
    }

    private fun segment(clip: Clip, trackGain: Float, timelineStartUs: Long) = MediaSegment(
        clipId = clip.id,
        assetId = requireNotNull(clip.assetId),
        timelineStartUs = timelineStartUs,
        sourceStartUs = clip.sourceStartUs,
        sourceEndUs = clip.sourceEndUs,
        // The first version's preview and export play every clip at 1x (see warnings).
        speedPercent = 100,
        gain = (clip.volumePercent / 100f * trackGain).coerceIn(0f, 1f),
    )

    /** Lays audio clips back to back and cuts them at the end of the video. */
    private fun fitAudio(clips: List<Clip>, trackGain: Float, videoDurationUs: Long): List<MediaSegment> {
        val result = mutableListOf<MediaSegment>()
        var cursor = 0L
        for (clip in clips) {
            if (cursor >= videoDurationUs) break
            var seg = segment(clip, trackGain, cursor)
            val remaining = videoDurationUs - cursor
            if (seg.durationUs > remaining) {
                seg = seg.copy(sourceEndUs = seg.sourceStartUs + remaining * seg.speedPercent / 100)
            }
            if (seg.durationUs > 0) result += seg
            cursor += seg.durationUs
        }
        return result
    }
}
