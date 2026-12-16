package com.toonmaker.core.timeline.edit

import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.Track

/**
 * Applies [TimelineEdit]s to an immutable [Timeline]. Pure: the same input always gives
 * the same output, and a rejected edit never changes anything.
 */
object TimelineReducer {
    /** Shortest clip the editor allows (100 ms). */
    const val MIN_CLIP_US: Long = 100_000L
    const val MIN_SPEED_PERCENT = 25
    const val MAX_SPEED_PERCENT = 400
    const val MAX_VOLUME_PERCENT = 200

    fun apply(timeline: Timeline, edit: TimelineEdit): EditOutcome = try {
        EditOutcome.Applied(reduce(timeline, edit))
    } catch (e: EditRejection) {
        EditOutcome.Rejected(e.error)
    }

    private class EditRejection(val error: EditError) : RuntimeException(error.message, null, false, false)

    private fun reject(error: EditError): Nothing = throw EditRejection(error)

    private fun reduce(t: Timeline, edit: TimelineEdit): Timeline = when (edit) {
        is TimelineEdit.AddTrack -> {
            if (t.track(edit.track.id) != null) reject(EditError.DuplicateId(edit.track.id))
            val tracks = t.tracks.toMutableList()
            val index = (edit.index ?: tracks.size).coerceIn(0, tracks.size)
            tracks.add(index, edit.track.copy(clips = edit.track.clips.sortedBy { it.startUs }))
            t.copy(tracks = tracks)
        }

        is TimelineEdit.AddClip -> {
            val track = editableTrack(t, edit.trackId)
            ensureNewClipId(t, edit.clip.id)
            validateClip(edit.clip)
            t.withTrack(placeClip(track, edit.clip))
        }

        is TimelineEdit.AppendClip -> {
            val track = editableTrack(t, edit.trackId)
            ensureNewClipId(t, edit.clip.id)
            validateClip(edit.clip)
            t.withTrack(placeClip(track, edit.clip.copy(startUs = track.endUs)))
        }

        is TimelineEdit.DeleteClip -> {
            val (track, _) = editableClip(t, edit.clipId)
            t.withTrack(track.copy(clips = track.clips.filterNot { it.id == edit.clipId }))
        }

        is TimelineEdit.DuplicateClip -> {
            val (track, clip) = editableClip(t, edit.clipId)
            ensureNewClipId(t, edit.newClipId)
            val start = firstFreeStart(track, after = clip.endUs, durationUs = clip.durationUs)
            t.withTrack(placeClip(track, clip.copy(id = edit.newClipId, startUs = start)))
        }

        is TimelineEdit.MoveClip -> {
            val (source, clip) = editableClip(t, edit.clipId)
            if (edit.newStartUs < 0) reject(EditError.OutOfRange("A clip can't start before 0:00"))
            val targetId = edit.targetTrackId ?: source.id
            val moved = clip.copy(startUs = edit.newStartUs)
            if (targetId == source.id) {
                t.withTrack(placeClip(source.without(clip.id), moved))
            } else {
                val target = editableTrack(t, targetId)
                if (!target.type.acceptsClipsFrom(source.type)) {
                    reject(EditError.IncompatibleTrack(source.type.displayName, target.type.displayName))
                }
                t.withTrack(source.without(clip.id)).withTrack(placeClip(target, moved))
            }
        }

        is TimelineEdit.ReorderClip -> {
            val (track, clip) = editableClip(t, edit.clipId)
            val ordered = track.clips.toMutableList()
            ordered.remove(clip)
            ordered.add(edit.newIndex.coerceIn(0, ordered.size), clip)
            var cursor = track.clips.first().startUs
            val packed = ordered.map { c -> c.copy(startUs = cursor).also { cursor = it.endUs } }
            t.withTrack(track.copy(clips = packed))
        }

        is TimelineEdit.TrimStart -> {
            val (track, clip) = editableClip(t, edit.clipId)
            if (edit.newSourceStartUs < 0) reject(EditError.OutOfRange("Trim goes past the start of the media"))
            val trimmed = clip.copy(sourceStartUs = edit.newSourceStartUs)
            ensureMinDuration(trimmed)
            // Keep the out point fixed on the timeline.
            val placed = trimmed.copy(startUs = clip.endUs - trimmed.durationUs)
            if (placed.startUs < 0) reject(EditError.OutOfRange("A clip can't start before 0:00"))
            t.withTrack(placeClip(track.without(clip.id), placed))
        }

        is TimelineEdit.TrimEnd -> {
            val (track, clip) = editableClip(t, edit.clipId)
            val max = clip.sourceMaxUs
            if (max != null && edit.newSourceEndUs > max) {
                reject(EditError.OutOfRange("Trim goes past the end of the media"))
            }
            val trimmed = clip.copy(sourceEndUs = edit.newSourceEndUs)
            ensureMinDuration(trimmed)
            t.withTrack(placeClip(track.without(clip.id), trimmed))
        }

        is TimelineEdit.SplitClip -> {
            val (track, clip) = editableClip(t, edit.clipId)
            ensureNewClipId(t, edit.newClipId)
            if (edit.atUs < clip.startUs + MIN_CLIP_US || edit.atUs > clip.endUs - MIN_CLIP_US) {
                reject(EditError.OutOfRange("Move the playhead inside the clip to split it"))
            }
            val splitSource = clip.sourcePositionAt(edit.atUs)
            val first = clip.copy(sourceEndUs = splitSource, fadeOutUs = 0)
            val second = clip.copy(
                id = edit.newClipId,
                startUs = first.endUs,
                sourceStartUs = splitSource,
                fadeInUs = 0,
                transitionIn = null,
                keyframes = clip.keyframes
                    .filter { clip.startUs + it.offsetUs >= first.endUs }
                    .map { it.copy(offsetUs = clip.startUs + it.offsetUs - first.endUs) },
            )
            val firstWithKeys = first.copy(keyframes = clip.keyframes.filter { it.offsetUs < first.durationUs })
            val clips = track.clips.flatMap { if (it.id == clip.id) listOf(firstWithKeys, second) else listOf(it) }
            t.withTrack(track.copy(clips = clips))
        }

        is TimelineEdit.MergeClips -> {
            val (track, a) = editableClip(t, edit.firstClipId)
            val (trackB, b) = editableClip(t, edit.secondClipId)
            when {
                track.id != trackB.id -> reject(EditError.NotMergeable("Clips are on different tracks"))
                a.assetId == null || a.assetId != b.assetId -> reject(EditError.NotMergeable("Clips use different media"))
                a.endUs != b.startUs -> reject(EditError.NotMergeable("Clips must touch to merge"))
                a.sourceEndUs != b.sourceStartUs -> reject(EditError.NotMergeable("Clips are not continuous in the source"))
                a.speedPercent != b.speedPercent -> reject(EditError.NotMergeable("Clips have different speeds"))
            }
            val merged = a.copy(sourceEndUs = b.sourceEndUs, fadeOutUs = b.fadeOutUs)
            t.withTrack(track.copy(clips = track.clips.filterNot { it.id == b.id }.map { if (it.id == a.id) merged else it }))
        }

        is TimelineEdit.SetClipSpeed -> {
            val (track, clip) = editableClip(t, edit.clipId)
            if (edit.speedPercent !in MIN_SPEED_PERCENT..MAX_SPEED_PERCENT) {
                reject(EditError.OutOfRange("Speed must be between 0.25x and 4x"))
            }
            val changed = clip.copy(speedPercent = edit.speedPercent)
            ensureMinDuration(changed)
            t.withTrack(placeClip(track.without(clip.id), changed))
        }

        is TimelineEdit.SetClipVolume -> {
            checkVolume(edit.volumePercent)
            updateClip(t, edit.clipId) { it.copy(volumePercent = edit.volumePercent) }
        }

        is TimelineEdit.SetClipFades -> updateClip(t, edit.clipId) { clip ->
            if (edit.fadeInUs < 0 || edit.fadeOutUs < 0 || edit.fadeInUs + edit.fadeOutUs > clip.durationUs) {
                reject(EditError.OutOfRange("Fades must fit inside the clip"))
            }
            clip.copy(fadeInUs = edit.fadeInUs, fadeOutUs = edit.fadeOutUs)
        }

        is TimelineEdit.SetClipTransform -> updateClip(t, edit.clipId) { it.copy(transform = edit.transform) }

        is TimelineEdit.SetClipEnabled -> updateClip(t, edit.clipId) { it.copy(enabled = edit.enabled) }

        is TimelineEdit.SetClipText -> updateClip(t, edit.clipId) { it.copy(text = edit.text) }

        is TimelineEdit.SetTransition -> updateClip(t, edit.clipId) { clip ->
            val transition = edit.transition
            if (transition != null && (transition.durationUs <= 0 || transition.durationUs > clip.durationUs / 2)) {
                reject(EditError.OutOfRange("A transition must be shorter than half the clip"))
            }
            clip.copy(transitionIn = transition)
        }

        is TimelineEdit.AddKeyframe -> updateClip(t, edit.clipId) { clip ->
            if (edit.keyframe.offsetUs !in 0..clip.durationUs) {
                reject(EditError.OutOfRange("Keyframe must be inside the clip"))
            }
            val keys = clip.keyframes.filterNot { it.offsetUs == edit.keyframe.offsetUs } + edit.keyframe
            clip.copy(keyframes = keys.sortedBy { it.offsetUs })
        }

        is TimelineEdit.SetTrackVolume -> {
            checkVolume(edit.volumePercent)
            t.withTrack(requireTrack(t, edit.trackId).copy(volumePercent = edit.volumePercent))
        }

        // Lock, hide, mute and solo stay available on locked tracks so a track can be unlocked.
        is TimelineEdit.SetTrackLocked -> t.withTrack(requireTrack(t, edit.trackId).copy(locked = edit.locked))
        is TimelineEdit.SetTrackHidden -> t.withTrack(requireTrack(t, edit.trackId).copy(hidden = edit.hidden))
        is TimelineEdit.SetTrackMuted -> t.withTrack(requireTrack(t, edit.trackId).copy(muted = edit.muted))
        is TimelineEdit.SetTrackSolo -> t.withTrack(requireTrack(t, edit.trackId).copy(solo = edit.solo))

        is TimelineEdit.Composite -> edit.edits.foldIndexed(t) { index, acc, step ->
            when (val outcome = apply(acc, step)) {
                is EditOutcome.Applied -> outcome.timeline
                is EditOutcome.Rejected -> reject(EditError.InComposite(index, outcome.error))
            }
        }
    }

    // --- helpers ---

    private fun requireTrack(t: Timeline, trackId: String): Track =
        t.track(trackId) ?: reject(EditError.TrackNotFound(trackId))

    private fun editableTrack(t: Timeline, trackId: String): Track {
        val track = requireTrack(t, trackId)
        if (track.locked) reject(EditError.TrackLocked(track.name))
        return track
    }

    private fun editableClip(t: Timeline, clipId: String): Pair<Track, Clip> {
        val location = t.findClip(clipId) ?: reject(EditError.ClipNotFound(clipId))
        if (location.track.locked) reject(EditError.TrackLocked(location.track.name))
        return location.track to location.clip
    }

    private fun updateClip(t: Timeline, clipId: String, change: (Clip) -> Clip): Timeline {
        val (track, clip) = editableClip(t, clipId)
        val updated = change(clip)
        return t.withTrack(track.copy(clips = track.clips.map { if (it.id == clip.id) updated else it }))
    }

    private fun ensureNewClipId(t: Timeline, id: String) {
        if (t.findClip(id) != null) reject(EditError.DuplicateId(id))
    }

    private fun validateClip(clip: Clip) {
        if (clip.startUs < 0) reject(EditError.OutOfRange("A clip can't start before 0:00"))
        if (clip.sourceStartUs < 0) reject(EditError.OutOfRange("Source start can't be negative"))
        val max = clip.sourceMaxUs
        if (max != null && clip.sourceEndUs > max) reject(EditError.OutOfRange("Clip is longer than its media"))
        if (clip.speedPercent !in MIN_SPEED_PERCENT..MAX_SPEED_PERCENT) {
            reject(EditError.OutOfRange("Speed must be between 0.25x and 4x"))
        }
        checkVolume(clip.volumePercent)
        ensureMinDuration(clip)
    }

    private fun ensureMinDuration(clip: Clip) {
        if (clip.sourceEndUs <= clip.sourceStartUs || clip.durationUs < MIN_CLIP_US) {
            reject(EditError.OutOfRange("A clip must be at least 0.1 seconds long"))
        }
    }

    private fun checkVolume(percent: Int) {
        if (percent !in 0..MAX_VOLUME_PERCENT) reject(EditError.OutOfRange("Volume must be between 0% and 200%"))
    }

    /** Inserts [clip] keeping the track sorted, rejecting overlaps. */
    private fun placeClip(track: Track, clip: Clip): Track {
        if (track.clips.any { it.id != clip.id && it.overlaps(clip) }) reject(EditError.Overlap(track.name))
        return track.copy(clips = (track.clips.filterNot { it.id == clip.id } + clip).sortedBy { it.startUs })
    }

    private fun firstFreeStart(track: Track, after: Long, durationUs: Long): Long {
        var candidate = after
        for (other in track.clips.sortedBy { it.startUs }) {
            if (other.endUs <= candidate) continue
            if (other.startUs >= candidate + durationUs) break
            candidate = other.endUs
        }
        return candidate
    }

    private fun Track.without(clipId: String): Track = copy(clips = clips.filterNot { it.id == clipId })

    private fun Timeline.withTrack(track: Track): Timeline =
        copy(tracks = tracks.map { if (it.id == track.id) track else it })
}
