package com.toonmaker.core.ai.command

import com.toonmaker.core.timeline.model.TrackType
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The only things the AI is allowed to ask for. The model must answer with JSON that
 * decodes into these types; anything else is refused. No code, shell or raw media commands
 * can ever be expressed here.
 *
 * Clip numbers are 1-based positions on a track, as a person would say them
 * ("the second video clip" = clipNumber 2).
 */
@Serializable
sealed interface AiCommand {
    @Serializable
    @SerialName("set_track_volume")
    data class SetTrackVolume(val track: TrackType, val percent: Int) : AiCommand

    @Serializable
    @SerialName("set_clip_volume")
    data class SetClipVolume(val track: TrackType, val clipNumber: Int, val percent: Int) : AiCommand

    @Serializable
    @SerialName("reorder_clip")
    data class ReorderClip(val track: TrackType, val clipNumber: Int, val toPosition: Int) : AiCommand

    @Serializable
    @SerialName("delete_clip")
    data class DeleteClip(val track: TrackType, val clipNumber: Int) : AiCommand

    @Serializable
    @SerialName("split_clip")
    data class SplitClip(val track: TrackType, val clipNumber: Int, val atSeconds: Double) : AiCommand

    @Serializable
    @SerialName("set_clip_speed")
    data class SetClipSpeed(val track: TrackType, val clipNumber: Int, val percent: Int) : AiCommand

    @Serializable
    @SerialName("mute_track")
    data class MuteTrack(val track: TrackType, val muted: Boolean) : AiCommand

    @Serializable
    @SerialName("add_text")
    data class AddText(val text: String, val startSeconds: Double, val durationSeconds: Double) : AiCommand

    @Serializable
    @SerialName("add_subtitle")
    data class AddSubtitle(val text: String, val startSeconds: Double, val durationSeconds: Double) : AiCommand

    @Serializable
    @SerialName("character_action")
    data class CharacterAction(
        val character: String,
        val action: String,
        val startSeconds: Double = 0.0,
        val durationSeconds: Double? = null,
    ) : AiCommand
}

/** What the model returns: a short explanation plus the commands to run, in order. */
@Serializable
data class AiPlan(
    val summary: String,
    val commands: List<AiCommand>,
)
