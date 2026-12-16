package com.toonmaker.core.timeline.edit

import com.toonmaker.core.timeline.model.Timeline
import kotlin.math.abs

object Snapping {
    /**
     * Returns the clip edge, timeline start or playhead closest to [candidateUs] within
     * [thresholdUs], or [candidateUs] unchanged when nothing is close enough.
     */
    fun snap(
        timeline: Timeline,
        candidateUs: Long,
        thresholdUs: Long,
        excludeClipId: String? = null,
        playheadUs: Long? = null,
    ): Long {
        val points = buildList {
            add(0L)
            playheadUs?.let(::add)
            timeline.allClips().filter { it.id != excludeClipId }.forEach {
                add(it.startUs)
                add(it.endUs)
            }
        }
        val nearest = points.minByOrNull { abs(it - candidateUs) } ?: return candidateUs
        return if (abs(nearest - candidateUs) <= thresholdUs) nearest else candidateUs
    }

    /** Snaps a moving clip by whichever of its two edges is closer to a snap point. */
    fun snapClipStart(
        timeline: Timeline,
        clipId: String,
        candidateStartUs: Long,
        thresholdUs: Long,
        playheadUs: Long? = null,
    ): Long {
        val clip = timeline.findClip(clipId)?.clip ?: return candidateStartUs
        val byStart = snap(timeline, candidateStartUs, thresholdUs, clipId, playheadUs)
        val byEnd = snap(timeline, candidateStartUs + clip.durationUs, thresholdUs, clipId, playheadUs) - clip.durationUs
        val startDelta = abs(byStart - candidateStartUs)
        val endDelta = abs(byEnd - candidateStartUs)
        val snapped = when {
            startDelta == 0L && endDelta == 0L -> candidateStartUs
            startDelta == 0L -> byEnd
            endDelta == 0L -> byStart
            startDelta <= endDelta -> byStart
            else -> byEnd
        }
        return snapped.coerceAtLeast(0)
    }
}
