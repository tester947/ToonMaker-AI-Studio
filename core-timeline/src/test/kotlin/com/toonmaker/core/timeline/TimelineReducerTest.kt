package com.toonmaker.core.timeline

import com.toonmaker.core.timeline.edit.EditError
import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.model.Keyframe
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.Transform
import com.toonmaker.core.timeline.model.TrackType
import com.toonmaker.core.timeline.model.Transition
import com.toonmaker.core.timeline.model.TransitionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class TimelineReducerTest {

    @Test
    fun emptyTimelineHasOneTrackPerType() {
        val t = Timeline.empty()
        assertEquals(TrackType.entries.toList(), t.tracks.map { it.type })
        assertEquals(0L, t.durationUs)
    }

    @Test
    fun appendPlacesClipsBackToBack() {
        val t = twoVideos()
        assertEquals(0L, t.clip("a").startUs)
        assertEquals(10 * SEC, t.clip("b").startUs)
        assertEquals(20 * SEC, t.durationUs)
    }

    @Test
    fun addClipRejectsOverlapAndLeavesTimelineUnchanged() {
        val t = twoVideos()
        val error = t.applyRejected(TimelineEdit.AddClip(VIDEO, videoClip("c", startUs = 5 * SEC)))
        assertIs<EditError.Overlap>(error)
    }

    @Test
    fun addClipRejectsDuplicateIds() {
        assertIs<EditError.DuplicateId>(twoVideos().applyRejected(TimelineEdit.AddClip(MUSIC, videoClip("a"))))
    }

    @Test
    fun addClipRejectsSourceLongerThanMedia() {
        val clip = videoClip("c").copy(sourceEndUs = 11 * SEC)
        assertIs<EditError.OutOfRange>(Timeline.empty().applyRejected(TimelineEdit.AddClip(VIDEO, clip)))
    }

    @Test
    fun deleteRemovesOnlyThatClip() {
        val t = twoVideos().applyOk(TimelineEdit.DeleteClip("a"))
        assertNull(t.findClip("a"))
        assertEquals(10 * SEC, t.clip("b").startUs)
    }

    @Test
    fun duplicateGoesToFirstFreeSlotAfterOriginal() {
        val t = twoVideos().applyOk(TimelineEdit.DuplicateClip("a", "a2"))
        assertEquals(20 * SEC, t.clip("a2").startUs)
        assertEquals("asset-a", t.clip("a2").assetId)
    }

    @Test
    fun moveWithinTrackAndRejectNegativeStart() {
        val t = twoVideos().applyOk(TimelineEdit.MoveClip("b", 25 * SEC))
        assertEquals(25 * SEC, t.clip("b").startUs)
        assertIs<EditError.OutOfRange>(t.applyRejected(TimelineEdit.MoveClip("b", -1)))
    }

    @Test
    fun moveAcrossIncompatibleTracksIsRejected() {
        val error = twoVideos().applyRejected(TimelineEdit.MoveClip("b", 30 * SEC, targetTrackId = MUSIC))
        assertIs<EditError.IncompatibleTrack>(error)
    }

    @Test
    fun moveBetweenAudioTracksIsAllowed() {
        val t = Timeline.empty()
            .applyOk(TimelineEdit.AppendClip(MUSIC, videoClip("m")))
            .applyOk(TimelineEdit.MoveClip("m", 0, targetTrackId = "track-voice"))
        assertEquals(TrackType.VOICE, t.findClip("m")!!.track.type)
    }

    @Test
    fun reorderMovesSecondClipToBeginningAndPacks() {
        val t = twoVideos().applyOk(TimelineEdit.ReorderClip("b", 0))
        assertEquals(0L, t.clip("b").startUs)
        assertEquals(10 * SEC, t.clip("a").startUs)
        assertEquals(listOf("b", "a"), t.track(VIDEO)!!.clips.map { it.id })
    }

    @Test
    fun trimStartKeepsOutPointFixed() {
        val t = twoVideos().applyOk(TimelineEdit.MoveClip("b", 30 * SEC))
            .applyOk(TimelineEdit.TrimStart("b", 4 * SEC))
        val b = t.clip("b")
        assertEquals(4 * SEC, b.sourceStartUs)
        assertEquals(34 * SEC, b.startUs)
        assertEquals(40 * SEC, b.endUs)
    }

    @Test
    fun trimEndIsBoundedByMediaLength() {
        val t = twoVideos().applyOk(TimelineEdit.TrimEnd("b", 6 * SEC))
        assertEquals(16 * SEC, t.clip("b").endUs)
        assertIs<EditError.OutOfRange>(t.applyRejected(TimelineEdit.TrimEnd("b", 12 * SEC)))
    }

    @Test
    fun trimCannotMakeClipShorterThanMinimum() {
        assertIs<EditError.OutOfRange>(twoVideos().applyRejected(TimelineEdit.TrimEnd("a", 50_000)))
    }

    @Test
    fun trimStartThatWouldGrowPastTimelineStartIsRejected() {
        val t = Timeline.empty().applyOk(
            TimelineEdit.AddClip(VIDEO, videoClip("c").copy(sourceStartUs = 2 * SEC, sourceMaxUs = 20 * SEC)),
        )
        assertIs<EditError.OutOfRange>(t.applyRejected(TimelineEdit.TrimStart("c", 0)))
    }

    @Test
    fun splitCreatesTwoContinuousClips() {
        val t = twoVideos().applyOk(TimelineEdit.SplitClip("a", 4 * SEC, "a2"))
        val first = t.clip("a")
        val second = t.clip("a2")
        assertEquals(0L to 4 * SEC, first.sourceStartUs to first.sourceEndUs)
        assertEquals(4 * SEC to 10 * SEC, second.sourceStartUs to second.sourceEndUs)
        assertEquals(first.endUs, second.startUs)
        assertEquals(20 * SEC, t.durationUs)
    }

    @Test
    fun splitAccountsForSpeed() {
        val t = Timeline.empty()
            .applyOk(TimelineEdit.AppendClip(VIDEO, videoClip("a")))
            .applyOk(TimelineEdit.SetClipSpeed("a", 200)) // 10 s of source now plays in 5 s
            .applyOk(TimelineEdit.SplitClip("a", 2 * SEC, "a2"))
        assertEquals(4 * SEC, t.clip("a").sourceEndUs)
        assertEquals(2 * SEC, t.clip("a2").startUs)
        assertEquals(5 * SEC, t.durationUs)
    }

    @Test
    fun splitMovesKeyframesToTheRightHalf() {
        val key = Keyframe(offsetUs = 7 * SEC, transform = Transform(scale = 2f))
        val t = twoVideos()
            .applyOk(TimelineEdit.AddKeyframe("a", key))
            .applyOk(TimelineEdit.SplitClip("a", 5 * SEC, "a2"))
        assertEquals(emptyList(), t.clip("a").keyframes)
        assertEquals(2 * SEC, t.clip("a2").keyframes.single().offsetUs)
    }

    @Test
    fun splitOutsideClipIsRejected() {
        assertIs<EditError.OutOfRange>(twoVideos().applyRejected(TimelineEdit.SplitClip("a", 15 * SEC, "x")))
    }

    @Test
    fun mergeUndoesASplit() {
        val original = twoVideos()
        val merged = original
            .applyOk(TimelineEdit.SplitClip("a", 4 * SEC, "a2"))
            .applyOk(TimelineEdit.MergeClips("a", "a2"))
        assertEquals(original, merged)
    }

    @Test
    fun mergeOfDifferentMediaIsRejected() {
        assertIs<EditError.NotMergeable>(twoVideos().applyRejected(TimelineEdit.MergeClips("a", "b")))
    }

    @Test
    fun speedChangeThatCausesOverlapIsRejected() {
        val error = twoVideos().applyRejected(TimelineEdit.SetClipSpeed("a", 50))
        assertIs<EditError.Overlap>(error)
    }

    @Test
    fun speedOutsideRangeIsRejected() {
        assertIs<EditError.OutOfRange>(twoVideos().applyRejected(TimelineEdit.SetClipSpeed("b", 1000)))
    }

    @Test
    fun volumeIsValidated() {
        val t = twoVideos().applyOk(TimelineEdit.SetClipVolume("a", 30))
        assertEquals(30, t.clip("a").volumePercent)
        assertIs<EditError.OutOfRange>(t.applyRejected(TimelineEdit.SetClipVolume("a", 250)))
        assertIs<EditError.OutOfRange>(t.applyRejected(TimelineEdit.SetTrackVolume(MUSIC, -1)))
    }

    @Test
    fun lockedTrackRefusesClipEditsButCanBeUnlocked() {
        val locked = twoVideos().applyOk(TimelineEdit.SetTrackLocked(VIDEO, true))
        assertIs<EditError.TrackLocked>(locked.applyRejected(TimelineEdit.DeleteClip("a")))
        assertIs<EditError.TrackLocked>(locked.applyRejected(TimelineEdit.AppendClip(VIDEO, videoClip("c"))))
        val unlocked = locked.applyOk(TimelineEdit.SetTrackLocked(VIDEO, false))
        unlocked.applyOk(TimelineEdit.DeleteClip("a"))
    }

    @Test
    fun transitionMustFitInsideClip() {
        val t = twoVideos().applyOk(TimelineEdit.SetTransition("b", Transition(TransitionType.FADE, SEC)))
        assertEquals(TransitionType.FADE, t.clip("b").transitionIn?.type)
        assertIs<EditError.OutOfRange>(t.applyRejected(TimelineEdit.SetTransition("b", Transition(TransitionType.FADE, 9 * SEC))))
    }

    @Test
    fun fadesMustFitInsideClip() {
        val t = twoVideos().applyOk(TimelineEdit.SetClipFades("a", SEC, 2 * SEC))
        assertEquals(SEC, t.clip("a").fadeInUs)
        assertIs<EditError.OutOfRange>(t.applyRejected(TimelineEdit.SetClipFades("a", 6 * SEC, 6 * SEC)))
    }

    @Test
    fun compositeIsAllOrNothing() {
        val t = twoVideos()
        val error = t.applyRejected(
            TimelineEdit.Composite(
                listOf(TimelineEdit.DeleteClip("a"), TimelineEdit.DeleteClip("missing")),
                label = "AI changes",
            ),
        )
        assertIs<EditError.InComposite>(error)
        val ok = t.applyOk(TimelineEdit.Composite(listOf(TimelineEdit.DeleteClip("a"), TimelineEdit.DeleteClip("b")), "Clear"))
        assertEquals(0L, ok.durationUs)
    }
}
