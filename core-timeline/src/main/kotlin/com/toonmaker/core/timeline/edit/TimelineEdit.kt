package com.toonmaker.core.timeline.edit

import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Keyframe
import com.toonmaker.core.timeline.model.Track
import com.toonmaker.core.timeline.model.Transform
import com.toonmaker.core.timeline.model.Transition

/**
 * Every change to a timeline is one of these values. They carry any new ids they need so
 * that applying an edit is a pure, repeatable function (see [TimelineReducer]).
 */
sealed interface TimelineEdit {
    /** Short human-readable label, e.g. for "Undo split". */
    val label: String

    data class AddTrack(val track: Track, val index: Int? = null) : TimelineEdit {
        override val label = "Add track"
    }

    data class AddClip(val trackId: String, val clip: Clip) : TimelineEdit {
        override val label = "Add clip"
    }

    /** Adds [clip] right after the last clip on the track, ignoring the clip's own start. */
    data class AppendClip(val trackId: String, val clip: Clip) : TimelineEdit {
        override val label = "Add clip"
    }

    data class DeleteClip(val clipId: String) : TimelineEdit {
        override val label = "Delete clip"
    }

    /** Copies a clip to the first free slot after the original on the same track. */
    data class DuplicateClip(val clipId: String, val newClipId: String) : TimelineEdit {
        override val label = "Duplicate clip"
    }

    data class MoveClip(
        val clipId: String,
        val newStartUs: Long,
        val targetTrackId: String? = null,
    ) : TimelineEdit {
        override val label = "Move clip"
    }

    /**
     * Moves a clip to [newIndex] in its track's order and packs the track's clips
     * back to back, starting where the first clip started.
     */
    data class ReorderClip(val clipId: String, val newIndex: Int) : TimelineEdit {
        override val label = "Reorder clip"
    }

    /** Changes the in point. The clip's out point stays where it is on the timeline. */
    data class TrimStart(val clipId: String, val newSourceStartUs: Long) : TimelineEdit {
        override val label = "Trim clip"
    }

    /** Changes the out point. The clip's start stays where it is. */
    data class TrimEnd(val clipId: String, val newSourceEndUs: Long) : TimelineEdit {
        override val label = "Trim clip"
    }

    data class SplitClip(val clipId: String, val atUs: Long, val newClipId: String) : TimelineEdit {
        override val label = "Split clip"
    }

    /** Joins two touching clips of the same source range back into one. */
    data class MergeClips(val firstClipId: String, val secondClipId: String) : TimelineEdit {
        override val label = "Merge clips"
    }

    data class SetClipSpeed(val clipId: String, val speedPercent: Int) : TimelineEdit {
        override val label = "Change speed"
    }

    data class SetClipVolume(val clipId: String, val volumePercent: Int) : TimelineEdit {
        override val label = "Change volume"
    }

    data class SetClipFades(val clipId: String, val fadeInUs: Long, val fadeOutUs: Long) : TimelineEdit {
        override val label = "Change fades"
    }

    data class SetClipTransform(val clipId: String, val transform: Transform) : TimelineEdit {
        override val label = "Change transform"
    }

    data class SetClipEnabled(val clipId: String, val enabled: Boolean) : TimelineEdit {
        override val label = if (enabled) "Enable clip" else "Disable clip"
    }

    data class SetClipText(val clipId: String, val text: String) : TimelineEdit {
        override val label = "Edit text"
    }

    data class SetTransition(val clipId: String, val transition: Transition?) : TimelineEdit {
        override val label = "Change transition"
    }

    data class AddKeyframe(val clipId: String, val keyframe: Keyframe) : TimelineEdit {
        override val label = "Add keyframe"
    }

    data class SetTrackVolume(val trackId: String, val volumePercent: Int) : TimelineEdit {
        override val label = "Change track volume"
    }

    data class SetTrackLocked(val trackId: String, val locked: Boolean) : TimelineEdit {
        override val label = if (locked) "Lock track" else "Unlock track"
    }

    data class SetTrackHidden(val trackId: String, val hidden: Boolean) : TimelineEdit {
        override val label = if (hidden) "Hide track" else "Show track"
    }

    data class SetTrackMuted(val trackId: String, val muted: Boolean) : TimelineEdit {
        override val label = if (muted) "Mute track" else "Unmute track"
    }

    data class SetTrackSolo(val trackId: String, val solo: Boolean) : TimelineEdit {
        override val label = if (solo) "Solo track" else "Unsolo track"
    }

    /** Several edits applied atomically and undone as one step (used by AI plans). */
    data class Composite(val edits: List<TimelineEdit>, override val label: String) : TimelineEdit
}
