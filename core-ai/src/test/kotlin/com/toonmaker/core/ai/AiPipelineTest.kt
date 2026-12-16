package com.toonmaker.core.ai

import com.toonmaker.core.ai.command.AiCommand
import com.toonmaker.core.ai.command.AiPlan
import com.toonmaker.core.ai.command.ParseResult
import com.toonmaker.core.ai.command.PlanCompiler
import com.toonmaker.core.ai.command.PlanParser
import com.toonmaker.core.ai.command.PreparedPlan
import com.toonmaker.core.ai.engine.InterpretResult
import com.toonmaker.core.ai.engine.RuleBasedInterpreter
import com.toonmaker.core.animation.catalog.StarterCatalog
import com.toonmaker.core.common.SequentialIdGenerator
import com.toonmaker.core.timeline.edit.EditOutcome
import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.edit.TimelineHistory
import com.toonmaker.core.timeline.edit.TimelineReducer
import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.TrackType
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.test.fail

class AiPipelineTest {
    private val sec = 1_000_000L
    private fun clip(id: String) = Clip(id = id, assetId = "asset-$id", startUs = 0, sourceStartUs = 0, sourceEndUs = 10 * sec, sourceMaxUs = 10 * sec)

    private val project: Timeline = listOf(
        TimelineEdit.AppendClip("track-video", clip("a")),
        TimelineEdit.AppendClip("track-video", clip("b")),
        TimelineEdit.AppendClip("track-music", clip("song")),
    ).fold(Timeline.empty()) { t, e -> (TimelineReducer.apply(t, e) as EditOutcome.Applied).timeline }

    private val compiler = PlanCompiler(StarterCatalog, SequentialIdGenerator("ai"))

    private fun ready(plan: AiPlan): PreparedPlan.Ready = when (val p = compiler.prepare(plan, project)) {
        is PreparedPlan.Ready -> p
        is PreparedPlan.Invalid -> fail("Expected ready plan, got ${p.problems}")
    }

    @Test
    fun parsesStructuredModelOutput() {
        val output = """
            Sure! {"summary":"Lower music","commands":[{"op":"set_track_volume","track":"MUSIC","percent":30}]}
        """.trimIndent()
        val parsed = assertIs<ParseResult.Success>(PlanParser.parse(output))
        assertEquals(AiCommand.SetTrackVolume(TrackType.MUSIC, 30), parsed.plan.commands.single())
    }

    @Test
    fun refusesUnknownOrMalformedCommands() {
        assertIs<ParseResult.Failure>(PlanParser.parse("""{"summary":"x","commands":[{"op":"run_shell","cmd":"rm -rf /"}]}"""))
        assertIs<ParseResult.Failure>(PlanParser.parse("""{"summary":"x","commands":[{"op":"set_track_volume","track":"NOPE","percent":1}]}"""))
        assertIs<ParseResult.Failure>(PlanParser.parse("no json here"))
    }

    @Test
    fun planRoundTripsThroughJson() {
        val plan = AiPlan("Dance", listOf(AiCommand.CharacterAction("tomato", "dance", 1.0)))
        assertEquals(plan, (PlanParser.parse(PlanParser.encode(plan)) as ParseResult.Success).plan)
    }

    @Test
    fun validPlanAppliesAsOneUndoableStep() {
        val plan = ready(
            AiPlan(
                "Intro and quieter music",
                listOf(
                    AiCommand.SetTrackVolume(TrackType.MUSIC, 30),
                    AiCommand.ReorderClip(TrackType.VIDEO, clipNumber = 2, toPosition = 1),
                    AiCommand.AddText("My Story", 0.0, 5.0),
                ),
            ),
        )
        assertTrue(plan.requiresReview) // reorder is a major change
        assertEquals(3, plan.steps.size)

        val history = TimelineHistory(project)
        assertIs<EditOutcome.Applied>(history.apply(plan.edit))
        assertEquals(30, history.current.firstTrackOf(TrackType.MUSIC)!!.volumePercent)
        assertEquals(listOf("b", "a"), history.current.firstTrackOf(TrackType.VIDEO)!!.clips.map { it.id })
        history.undo()
        assertEquals(project, history.current)
    }

    @Test
    fun minorPlanDoesNotRequireReview() {
        assertFalse(ready(AiPlan("Quieter", listOf(AiCommand.SetTrackVolume(TrackType.MUSIC, 30)))).requiresReview)
    }

    @Test
    fun invalidCommandsAreReportedNotApplied() {
        val result = compiler.prepare(
            AiPlan(
                "Bad",
                listOf(
                    AiCommand.DeleteClip(TrackType.VIDEO, 7),
                    AiCommand.SetTrackVolume(TrackType.MUSIC, 900),
                    AiCommand.CharacterAction("unicorn", "dance"),
                    AiCommand.CharacterAction("elephant", "dance"),
                    AiCommand.AddSubtitle("", 0.0, 1.0),
                ),
            ),
            project,
        )
        val invalid = assertIs<PreparedPlan.Invalid>(result)
        assertEquals(5, invalid.problems.size)
    }

    @Test
    fun laterStepsSeeEarlierSteps() {
        // After deleting clip 1, the old clip 2 becomes clip 1; deleting clip 2 must then fail.
        val result = compiler.prepare(
            AiPlan("Delete twice", listOf(AiCommand.DeleteClip(TrackType.VIDEO, 1), AiCommand.DeleteClip(TrackType.VIDEO, 2))),
            project,
        )
        assertIs<PreparedPlan.Invalid>(result)
    }

    @Test
    fun characterActionGoesOnCharacterTrack() {
        val plan = ready(AiPlan("Dance", listOf(AiCommand.CharacterAction("Tomato", "dance"))))
        val after = (TimelineReducer.apply(project, plan.edit) as EditOutcome.Applied).timeline
        val clip = after.firstTrackOf(TrackType.CHARACTER)!!.clips.single()
        assertEquals("character:tomato", clip.assetId)
        assertEquals("tomato:dance", clip.text)
    }

    @Test
    fun ruleBasedInterpreterUnderstandsBlueprintExamples() = runTest {
        val interpreter = RuleBasedInterpreter()
        suspend fun first(text: String) =
            (interpreter.interpret(text, project) as InterpretResult.Plan).plan.commands.single()

        assertEquals(AiCommand.SetTrackVolume(TrackType.MUSIC, 30), first("Reduce background music to 30%."))
        assertEquals(AiCommand.ReorderClip(TrackType.VIDEO, 2, 1), first("Move the second video clip to the beginning."))
        assertEquals(AiCommand.AddText("Introduction", 0.0, 5.0), first("Add a 5-second introduction."))
        assertEquals(AiCommand.CharacterAction("tomato", "dance"), first("Make the tomato character dance."))
        assertEquals(AiCommand.CharacterAction("boy", "smile"), first("Make the boy character smile."))
        assertIs<InterpretResult.NotUnderstood>(interpreter.interpret("Write me a poem", project))
    }

    @Test
    fun lastClipOrdinalResolves() {
        val plan = ready(AiPlan("Delete last", listOf(AiCommand.DeleteClip(TrackType.VIDEO, -1))))
        val after = (TimelineReducer.apply(project, plan.edit) as EditOutcome.Applied).timeline
        assertEquals(listOf("a"), after.firstTrackOf(TrackType.VIDEO)!!.clips.map { it.id })
    }
}
