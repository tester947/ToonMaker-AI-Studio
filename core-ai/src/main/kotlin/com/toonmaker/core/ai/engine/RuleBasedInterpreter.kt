package com.toonmaker.core.ai.engine

import com.toonmaker.core.ai.command.AiCommand
import com.toonmaker.core.ai.command.AiPlan
import com.toonmaker.core.animation.catalog.AnimationCatalog
import com.toonmaker.core.animation.catalog.StarterCatalog
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.TrackType

/**
 * Understands a handful of common editing requests without a model, so the assistant works
 * offline before a language model is downloaded. It produces the same structured plans as
 * the model, which then go through the same validation.
 */
class RuleBasedInterpreter(private val catalog: AnimationCatalog = StarterCatalog) : CommandInterpreter {

    override suspend fun interpret(request: String, timeline: Timeline): InterpretResult {
        val text = request.trim().lowercase()
        val commands = listOfNotNull(
            volume(text),
            mute(text),
            reorder(text),
            delete(text),
            speed(text),
            intro(text),
            subtitle(request.trim(), text),
            character(text),
        )
        return if (commands.isEmpty()) {
            InterpretResult.NotUnderstood(
                "I can't do that offline yet. Try \"Reduce background music to 30%\", " +
                    "\"Move the second video clip to the beginning\" or \"Make the tomato dance\".",
            )
        } else {
            InterpretResult.Plan(AiPlan(summary = request.trim().take(80), commands = commands.take(1)))
        }
    }

    private val ordinals = mapOf(
        "first" to 1, "1st" to 1, "second" to 2, "2nd" to 2, "third" to 3, "3rd" to 3,
        "fourth" to 4, "4th" to 4, "fifth" to 5, "5th" to 5, "last" to -1,
    )

    private fun trackIn(text: String): TrackType? = when {
        "music" in text || "song" in text || "bgm" in text -> TrackType.MUSIC
        "voice" in text || "dialogue" in text -> TrackType.VOICE
        "sound effect" in text || "sfx" in text -> TrackType.SOUND_EFFECT
        "video" in text || "clip" in text -> TrackType.VIDEO
        else -> null
    }

    private fun volume(text: String): AiCommand? {
        val match = Regex("""(\d{1,3})\s*%""").find(text) ?: return null
        if (!("volume" in text || "music" in text || "reduce" in text || "lower" in text || "set" in text)) return null
        val track = trackIn(text) ?: TrackType.MUSIC
        return AiCommand.SetTrackVolume(track, match.groupValues[1].toInt())
    }

    private fun mute(text: String): AiCommand? {
        val muted = when {
            Regex("""\bunmute\b""").containsMatchIn(text) -> false
            Regex("""\bmute\b""").containsMatchIn(text) -> true
            else -> return null
        }
        return AiCommand.MuteTrack(trackIn(text) ?: TrackType.MUSIC, muted)
    }

    private fun ordinal(text: String): Int? =
        Regex("""\b(first|1st|second|2nd|third|3rd|fourth|4th|fifth|5th|last)\b""").find(text)?.let { ordinals[it.value] }
            ?: Regex("""clip\s+(\d+)""").find(text)?.groupValues?.get(1)?.toInt()

    private fun reorder(text: String): AiCommand? {
        if (!text.startsWith("move")) return null
        val number = ordinal(text) ?: return null
        val to = when {
            "beginning" in text || "start" in text || "front" in text -> 1
            else -> return null
        }
        return AiCommand.ReorderClip(trackIn(text) ?: TrackType.VIDEO, number, to)
    }

    private fun delete(text: String): AiCommand? {
        if (!(text.startsWith("delete") || text.startsWith("remove"))) return null
        val number = ordinal(text) ?: return null
        return AiCommand.DeleteClip(trackIn(text) ?: TrackType.VIDEO, number)
    }

    private fun speed(text: String): AiCommand? {
        val number = ordinal(text) ?: 1
        val percent = when {
            "speed up" in text || "faster" in text -> 200
            "slow down" in text || "slower" in text || "slow motion" in text -> 50
            else -> return null
        }
        return AiCommand.SetClipSpeed(trackIn(text) ?: TrackType.VIDEO, number, percent)
    }

    private fun intro(text: String): AiCommand? {
        if (!("intro" in text || "title" in text)) return null
        val seconds = Regex("""(\d{1,2})[- ]?(second|sec|s)\b""").find(text)?.groupValues?.get(1)?.toDouble() ?: 5.0
        val title = Regex(""""([^"]+)"""").find(text)?.groupValues?.get(1) ?: "Introduction"
        return AiCommand.AddText(title.replaceFirstChar { it.uppercase() }, 0.0, seconds)
    }

    private fun subtitle(original: String, text: String): AiCommand? {
        if (!text.contains("subtitle")) return null
        val quoted = Regex(""""([^"]+)"""").find(original)?.groupValues?.get(1) ?: return null
        return AiCommand.AddSubtitle(quoted, 0.0, 3.0)
    }

    private fun character(text: String): AiCommand? {
        val match = Regex("""make the (\w+)(?: character)? (\w+)""").find(text) ?: return null
        val character = catalog.findCharacter(match.groupValues[1]) ?: return null
        return AiCommand.CharacterAction(character.id, match.groupValues[2])
    }
}
