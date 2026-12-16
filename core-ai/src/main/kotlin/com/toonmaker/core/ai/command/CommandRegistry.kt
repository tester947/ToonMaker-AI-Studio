package com.toonmaker.core.ai.command

/** Describes each allowed command, for the model's prompt and for the plan review UI. */
data class CommandSpec(
    val op: String,
    val description: String,
    val exampleJson: String,
    /** Major changes are always shown to the user for review before being applied. */
    val major: Boolean,
)

object CommandRegistry {
    const val MAX_COMMANDS_PER_PLAN = 20
    const val MAX_TEXT_LENGTH = 200
    const val MAX_SECONDS = 3600.0

    val specs: List<CommandSpec> = listOf(
        CommandSpec("set_track_volume", "Set a whole track's volume (0-200%).", """{"op":"set_track_volume","track":"MUSIC","percent":30}""", major = false),
        CommandSpec("set_clip_volume", "Set one clip's volume.", """{"op":"set_clip_volume","track":"VIDEO","clipNumber":1,"percent":50}""", major = false),
        CommandSpec("reorder_clip", "Move a clip to another position on its track.", """{"op":"reorder_clip","track":"VIDEO","clipNumber":2,"toPosition":1}""", major = true),
        CommandSpec("delete_clip", "Remove a clip.", """{"op":"delete_clip","track":"VIDEO","clipNumber":1}""", major = true),
        CommandSpec("split_clip", "Split a clip at a time inside it (seconds from the timeline start).", """{"op":"split_clip","track":"VIDEO","clipNumber":1,"atSeconds":4.5}""", major = false),
        CommandSpec("set_clip_speed", "Change a clip's speed (25-400%).", """{"op":"set_clip_speed","track":"VIDEO","clipNumber":1,"percent":200}""", major = false),
        CommandSpec("mute_track", "Mute or unmute a track.", """{"op":"mute_track","track":"MUSIC","muted":true}""", major = false),
        CommandSpec("add_text", "Add a text title.", """{"op":"add_text","text":"My Story","startSeconds":0,"durationSeconds":5}""", major = false),
        CommandSpec("add_subtitle", "Add a subtitle line.", """{"op":"add_subtitle","text":"Hello!","startSeconds":2,"durationSeconds":3}""", major = false),
        CommandSpec("character_action", "Make a library character perform an action.", """{"op":"character_action","character":"tomato","action":"dance","startSeconds":0}""", major = true),
    )

    fun spec(op: String): CommandSpec? = specs.firstOrNull { it.op == op }

    fun opOf(command: AiCommand): String = when (command) {
        is AiCommand.SetTrackVolume -> "set_track_volume"
        is AiCommand.SetClipVolume -> "set_clip_volume"
        is AiCommand.ReorderClip -> "reorder_clip"
        is AiCommand.DeleteClip -> "delete_clip"
        is AiCommand.SplitClip -> "split_clip"
        is AiCommand.SetClipSpeed -> "set_clip_speed"
        is AiCommand.MuteTrack -> "mute_track"
        is AiCommand.AddText -> "add_text"
        is AiCommand.AddSubtitle -> "add_subtitle"
        is AiCommand.CharacterAction -> "character_action"
    }

    /** Instructions for the local model. Keeps the model on the structured command set. */
    fun systemPrompt(projectContext: String): String = buildString {
        appendLine("You are the editing assistant inside ToonMaker AI Studio.")
        appendLine("Reply with ONE JSON object and nothing else, shaped like:")
        appendLine("""{"summary":"<one sentence>","commands":[ ... ]}""")
        appendLine("Use only these commands:")
        specs.forEach { appendLine("- ${it.op}: ${it.description} Example: ${it.exampleJson}") }
        appendLine("Tracks: VIDEO, IMAGE, CHARACTER, ANIMATION, VOICE, MUSIC, SOUND_EFFECT, SUBTITLE, TEXT.")
        appendLine("Clip numbers count from 1 on each track. Never output code or shell commands.")
        appendLine("If the request can't be done with these commands, return an empty commands list and explain in summary.")
        appendLine()
        appendLine("Current project:")
        append(projectContext)
    }
}
