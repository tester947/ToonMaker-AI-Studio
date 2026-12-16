package com.toonmaker.core.timeline.edit

import com.toonmaker.core.timeline.model.Timeline

/**
 * Undo/redo over immutable timeline snapshots. Every successful edit is undoable; a
 * rejected edit leaves both the timeline and the history untouched.
 */
class TimelineHistory(initial: Timeline, private val limit: Int = DEFAULT_LIMIT) {
    private data class Entry(val timeline: Timeline, val label: String)

    private val past = ArrayDeque<Entry>()
    private val future = ArrayDeque<Entry>()

    var current: Timeline = initial
        private set

    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()
    val undoLabel: String? get() = past.lastOrNull()?.label
    val redoLabel: String? get() = future.lastOrNull()?.label

    fun apply(edit: TimelineEdit): EditOutcome {
        val outcome = TimelineReducer.apply(current, edit)
        if (outcome is EditOutcome.Applied && outcome.timeline != current) {
            past.addLast(Entry(current, edit.label))
            if (past.size > limit) past.removeFirst()
            future.clear()
            current = outcome.timeline
        }
        return outcome
    }

    fun undo(): Boolean {
        val entry = past.removeLastOrNull() ?: return false
        future.addLast(Entry(current, entry.label))
        current = entry.timeline
        return true
    }

    fun redo(): Boolean {
        val entry = future.removeLastOrNull() ?: return false
        past.addLast(Entry(current, entry.label))
        current = entry.timeline
        return true
    }

    /** Replaces the timeline without history (e.g. after loading a project). */
    fun reset(timeline: Timeline) {
        past.clear()
        future.clear()
        current = timeline
    }

    companion object {
        const val DEFAULT_LIMIT = 200
    }
}
