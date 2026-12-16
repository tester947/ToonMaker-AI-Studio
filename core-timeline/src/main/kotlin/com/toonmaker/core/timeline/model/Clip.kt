package com.toonmaker.core.timeline.model

import kotlinx.serialization.Serializable

@Serializable
data class Transform(
    /** Normalized centre position, 0..1 of the frame. */
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val flipHorizontal: Boolean = false,
)

@Serializable
data class Keyframe(
    /** Offset from the clip's timeline start. */
    val offsetUs: Long,
    val transform: Transform,
)

@Serializable
enum class TransitionType { FADE, CROSSFADE, SLIDE_LEFT, SLIDE_RIGHT, WIPE }

@Serializable
data class Transition(val type: TransitionType, val durationUs: Long)

@Serializable
data class ClipEffect(val type: String, val params: Map<String, Float> = emptyMap())

/**
 * A non-destructive reference to a range of a source asset placed on the timeline.
 *
 * All times are integer microseconds. Speed and volume are integer percentages so that
 * every duration stays an exact integer: `durationUs = sourceLength * 100 / speedPercent`.
 */
@Serializable
data class Clip(
    val id: String,
    /** Media asset id, or null for generated clips (text, subtitles). */
    val assetId: String? = null,
    /** Position of the clip on the timeline. */
    val startUs: Long,
    val sourceStartUs: Long,
    val sourceEndUs: Long,
    /** Full length of the source media, used to bound trims. Null for generated clips. */
    val sourceMaxUs: Long? = null,
    val speedPercent: Int = 100,
    val volumePercent: Int = 100,
    val fadeInUs: Long = 0,
    val fadeOutUs: Long = 0,
    val transform: Transform = Transform(),
    val effects: List<ClipEffect> = emptyList(),
    val keyframes: List<Keyframe> = emptyList(),
    val transitionIn: Transition? = null,
    val enabled: Boolean = true,
    val layer: Int = 0,
    /** Text for subtitle and text clips, or a label for character clips. */
    val text: String? = null,
) {
    val sourceDurationUs: Long get() = sourceEndUs - sourceStartUs
    val durationUs: Long get() = sourceDurationUs * 100 / speedPercent
    val endUs: Long get() = startUs + durationUs

    fun overlaps(other: Clip): Boolean = startUs < other.endUs && other.startUs < endUs

    /** Maps a timeline position inside this clip to a source media position. */
    fun sourcePositionAt(timelineUs: Long): Long =
        sourceStartUs + (timelineUs - startUs) * speedPercent / 100
}
