package com.toonmaker.core.timeline

import com.toonmaker.core.timeline.edit.EditOutcome
import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.edit.TimelineHistory
import com.toonmaker.core.timeline.model.Timeline
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class TimelineHistoryTest {

    @Test
    fun everyEditCanBeUndoneAndRedone() {
        val history = TimelineHistory(Timeline.empty())
        val states = mutableListOf(history.current)
        listOf(
            TimelineEdit.AppendClip(VIDEO, videoClip("a")),
            TimelineEdit.AppendClip(VIDEO, videoClip("b")),
            TimelineEdit.SplitClip("a", 3 * SEC, "a2"),
            TimelineEdit.ReorderClip("b", 0),
            TimelineEdit.SetTrackVolume(MUSIC, 30),
        ).forEach {
            assertIs<EditOutcome.Applied>(history.apply(it))
            states += history.current
        }
        for (i in states.indices.reversed().drop(1)) {
            assertTrue(history.undo())
            assertEquals(states[i], history.current)
        }
        assertFalse(history.undo())
        for (i in 1 until states.size) {
            assertTrue(history.redo())
            assertEquals(states[i], history.current)
        }
        assertFalse(history.redo())
    }

    @Test
    fun newEditClearsRedo() {
        val history = TimelineHistory(Timeline.empty())
        history.apply(TimelineEdit.AppendClip(VIDEO, videoClip("a")))
        history.undo()
        assertTrue(history.canRedo)
        history.apply(TimelineEdit.AppendClip(VIDEO, videoClip("b")))
        assertFalse(history.canRedo)
    }

    @Test
    fun rejectedEditDoesNotTouchHistory() {
        val history = TimelineHistory(Timeline.empty())
        history.apply(TimelineEdit.AppendClip(VIDEO, videoClip("a")))
        val before = history.current
        assertIs<EditOutcome.Rejected>(history.apply(TimelineEdit.DeleteClip("missing")))
        assertEquals(before, history.current)
        assertTrue(history.undo())
        assertFalse(history.canUndo)
    }

    @Test
    fun noOpEditIsNotRecorded() {
        val history = TimelineHistory(Timeline.empty())
        history.apply(TimelineEdit.SetTrackMuted(MUSIC, false))
        assertFalse(history.canUndo)
    }

    @Test
    fun compositeUndoesInOneStep() {
        val history = TimelineHistory(twoVideos())
        history.apply(
            TimelineEdit.Composite(
                listOf(TimelineEdit.SetClipVolume("a", 10), TimelineEdit.SetClipVolume("b", 10)),
                label = "AI: lower volume",
            ),
        )
        assertEquals("AI: lower volume", history.undoLabel)
        history.undo()
        assertEquals(twoVideos(), history.current)
    }

    @Test
    fun historyIsBoundedByLimit() {
        val history = TimelineHistory(Timeline.empty(), limit = 3)
        repeat(5) { i -> history.apply(TimelineEdit.SetTrackVolume(MUSIC, 10 + i)) }
        var undos = 0
        while (history.undo()) undos++
        assertEquals(3, undos)
    }
}
