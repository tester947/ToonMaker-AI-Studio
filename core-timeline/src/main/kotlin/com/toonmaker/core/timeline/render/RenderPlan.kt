package com.toonmaker.core.timeline.render

import com.toonmaker.core.timeline.model.TrackType

/** One piece of source media in the final render, in timeline order. */
data class MediaSegment(
    val clipId: String,
    val assetId: String,
    val timelineStartUs: Long,
    val sourceStartUs: Long,
    val sourceEndUs: Long,
    val speedPercent: Int,
    /** Linear gain 0..1 after clip and track volume, mute and solo. Clamped for headroom. */
    val gain: Float,
) {
    val durationUs: Long get() = (sourceEndUs - sourceStartUs) * 100 / speedPercent
}

data class AudioLayer(val trackType: TrackType, val segments: List<MediaSegment>)

/**
 * What preview and export should play: the main video sequence plus extra audio layers.
 * Built by [RenderPlanner] from a timeline; both the player and the exporter consume it so
 * that what you preview is what you export.
 */
data class RenderPlan(
    val video: List<MediaSegment>,
    val audioLayers: List<AudioLayer>,
    val durationUs: Long,
    val warnings: List<String>,
) {
    val isEmpty: Boolean get() = video.isEmpty()
    val assetIds: Set<String> get() = (video + audioLayers.flatMap { it.segments }).map { it.assetId }.toSet()
}
