package com.toonmaker.core.timeline.edit

/** Why an edit was refused. The timeline is left unchanged when an edit is rejected. */
sealed class EditError(val message: String) {
    class TrackNotFound(trackId: String) : EditError("Track $trackId was not found")
    class ClipNotFound(clipId: String) : EditError("Clip $clipId was not found")
    class DuplicateId(id: String) : EditError("Id $id is already used")
    class TrackLocked(trackName: String) : EditError("Track \"$trackName\" is locked")
    class Overlap(trackName: String) : EditError("Clips would overlap on \"$trackName\"")
    class IncompatibleTrack(from: String, to: String) : EditError("A $from clip can't go on a $to track")
    class OutOfRange(what: String) : EditError(what)
    class NotMergeable(reason: String) : EditError(reason)
    class InComposite(index: Int, cause: EditError) : EditError("Step ${index + 1}: ${cause.message}")

    override fun toString(): String = message
}

sealed interface EditOutcome {
    data class Applied(val timeline: com.toonmaker.core.timeline.model.Timeline) : EditOutcome
    data class Rejected(val error: EditError) : EditOutcome
}
