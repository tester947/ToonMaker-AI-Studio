package com.toonmaker.core.ai.command

import com.toonmaker.core.animation.catalog.AnimationCatalog
import com.toonmaker.core.common.IdGenerator
import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.timeline.edit.EditOutcome
import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.edit.TimelineReducer
import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.TrackType

/** One reviewed line of a plan: what it will do, in words. */
data class PlanStep(val description: String, val major: Boolean)

sealed interface PreparedPlan {
    /**
     * A validated plan, already dry-run against the current timeline. [edit] applies it as
     * one undoable step.
     */
    data class Ready(
        val summary: String,
        val steps: List<PlanStep>,
        val edit: TimelineEdit.Composite,
        val requiresReview: Boolean,
    ) : PreparedPlan

    data class Invalid(val summary: String, val problems: List<String>) : PreparedPlan
}

/**
 * Validates an [AiPlan] against the project and turns it into timeline edits. This is the
 * gate between the model and the project: every command is checked here, and the combined
 * edit is dry-run with the same reducer the editor uses before anything is shown as ready.
 */
class PlanCompiler(
    private val catalog: AnimationCatalog,
    private val ids: IdGenerator = IdGenerator.Random,
) {
    fun prepare(plan: AiPlan, timeline: Timeline): PreparedPlan {
        val problems = mutableListOf<String>()
        if (plan.commands.isEmpty()) return PreparedPlan.Invalid(plan.summary, listOf("Nothing to change"))
        if (plan.commands.size > CommandRegistry.MAX_COMMANDS_PER_PLAN) {
            return PreparedPlan.Invalid(plan.summary, listOf("The plan has too many steps"))
        }

        // Compile step by step against the evolving timeline so clip numbers stay meaningful.
        var working = timeline
        val edits = mutableListOf<TimelineEdit>()
        val steps = mutableListOf<PlanStep>()
        plan.commands.forEachIndexed { index, command ->
            val compiled = try {
                compile(command, working)
            } catch (e: PlanProblem) {
                problems += "Step ${index + 1}: ${e.message}"
                return@forEachIndexed
            }
            when (val outcome = TimelineReducer.apply(working, compiled.edit)) {
                is EditOutcome.Applied -> {
                    working = outcome.timeline
                    edits += compiled.edit
                    steps += PlanStep(compiled.description, CommandRegistry.spec(CommandRegistry.opOf(command))?.major ?: true)
                }
                is EditOutcome.Rejected -> problems += "Step ${index + 1}: ${outcome.error.message}"
            }
        }
        if (problems.isNotEmpty()) return PreparedPlan.Invalid(plan.summary, problems)
        return PreparedPlan.Ready(
            summary = plan.summary,
            steps = steps,
            edit = TimelineEdit.Composite(edits, label = "AI: ${plan.summary.take(40)}"),
            requiresReview = steps.any { it.major },
        )
    }

    private class PlanProblem(message: String) : Exception(message)

    private data class Compiled(val edit: TimelineEdit, val description: String)

    private fun compile(command: AiCommand, t: Timeline): Compiled = when (command) {
        is AiCommand.SetTrackVolume -> {
            val track = trackOf(t, command.track)
            percent(command.percent, 0, TimelineReducer.MAX_VOLUME_PERCENT, "Volume")
            Compiled(TimelineEdit.SetTrackVolume(track.id, command.percent), "Set ${track.name} volume to ${command.percent}%")
        }
        is AiCommand.SetClipVolume -> {
            val clip = clipOf(t, command.track, command.clipNumber)
            percent(command.percent, 0, TimelineReducer.MAX_VOLUME_PERCENT, "Volume")
            Compiled(TimelineEdit.SetClipVolume(clip.id, command.percent), "Set ${describe(command.track, command.clipNumber)} volume to ${command.percent}%")
        }
        is AiCommand.ReorderClip -> {
            val clip = clipOf(t, command.track, command.clipNumber)
            val count = trackOf(t, command.track).clips.size
            if (command.toPosition !in 1..count) throw PlanProblem("Position ${command.toPosition} doesn't exist")
            Compiled(TimelineEdit.ReorderClip(clip.id, command.toPosition - 1), "Move ${describe(command.track, command.clipNumber)} to position ${command.toPosition}")
        }
        is AiCommand.DeleteClip -> {
            val clip = clipOf(t, command.track, command.clipNumber)
            Compiled(TimelineEdit.DeleteClip(clip.id), "Delete ${describe(command.track, command.clipNumber)}")
        }
        is AiCommand.SplitClip -> {
            val clip = clipOf(t, command.track, command.clipNumber)
            val at = seconds(command.atSeconds)
            Compiled(TimelineEdit.SplitClip(clip.id, at, ids.newId()), "Split ${describe(command.track, command.clipNumber)} at ${TimeUs.format(at)}")
        }
        is AiCommand.SetClipSpeed -> {
            val clip = clipOf(t, command.track, command.clipNumber)
            percent(command.percent, TimelineReducer.MIN_SPEED_PERCENT, TimelineReducer.MAX_SPEED_PERCENT, "Speed")
            Compiled(TimelineEdit.SetClipSpeed(clip.id, command.percent), "Set ${describe(command.track, command.clipNumber)} speed to ${command.percent / 100.0}x")
        }
        is AiCommand.MuteTrack -> {
            val track = trackOf(t, command.track)
            Compiled(TimelineEdit.SetTrackMuted(track.id, command.muted), "${if (command.muted) "Mute" else "Unmute"} ${track.name}")
        }
        is AiCommand.AddText -> textClip(t, TrackType.TEXT, command.text, command.startSeconds, command.durationSeconds, "title")
        is AiCommand.AddSubtitle -> textClip(t, TrackType.SUBTITLE, command.text, command.startSeconds, command.durationSeconds, "subtitle")
        is AiCommand.CharacterAction -> {
            val character = catalog.findCharacter(command.character)
                ?: throw PlanProblem("There is no character called \"${command.character}\" in the library")
            val action = catalog.actionsFor(character).firstOrNull {
                it.id == command.action.lowercase() || it.displayName.equals(command.action, ignoreCase = true)
            } ?: throw PlanProblem("${character.displayName} can't \"${command.action}\"")
            val start = seconds(command.startSeconds)
            val duration = command.durationSeconds?.let(::seconds) ?: action.durationUs
            val track = trackOf(t, TrackType.CHARACTER)
            val clip = Clip(
                id = ids.newId(),
                assetId = "character:${character.id}",
                startUs = start,
                sourceStartUs = 0,
                sourceEndUs = duration,
                text = "${character.id}:${action.id}",
            )
            Compiled(TimelineEdit.AddClip(track.id, clip), "${character.displayName}: ${action.displayName.lowercase()} at ${TimeUs.format(start)}")
        }
    }

    private fun textClip(t: Timeline, type: TrackType, text: String, start: Double, duration: Double, noun: String): Compiled {
        val clean = text.trim()
        if (clean.isEmpty()) throw PlanProblem("The $noun is empty")
        if (clean.length > CommandRegistry.MAX_TEXT_LENGTH) throw PlanProblem("The $noun is too long")
        val track = trackOf(t, type)
        val startUs = seconds(start)
        val durationUs = seconds(duration)
        val clip = Clip(id = ids.newId(), startUs = startUs, sourceStartUs = 0, sourceEndUs = durationUs, text = clean)
        return Compiled(TimelineEdit.AddClip(track.id, clip), "Add $noun \"$clean\" at ${TimeUs.format(startUs)}")
    }

    private fun trackOf(t: Timeline, type: TrackType) =
        t.firstTrackOf(type) ?: throw PlanProblem("This project has no ${type.displayName} track")

    /** [number] counts from 1; -1 means the last clip. */
    private fun clipOf(t: Timeline, type: TrackType, number: Int): Clip {
        val clips = trackOf(t, type).clips
        val index = if (number == -1) clips.size else number
        if (index !in 1..clips.size) {
            throw PlanProblem("There is no clip ${number} on ${type.displayName} (it has ${clips.size})")
        }
        return clips[index - 1]
    }

    private fun describe(type: TrackType, number: Int) = "${type.displayName.lowercase()} clip $number"

    private fun percent(value: Int, min: Int, max: Int, what: String) {
        if (value !in min..max) throw PlanProblem("$what must be between $min% and $max%")
    }

    private fun seconds(value: Double): Long {
        if (value.isNaN() || value < 0 || value > CommandRegistry.MAX_SECONDS) throw PlanProblem("Time $value s is out of range")
        return TimeUs.fromSeconds(value)
    }
}
