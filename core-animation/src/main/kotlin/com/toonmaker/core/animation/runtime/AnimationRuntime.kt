package com.toonmaker.core.animation.runtime

import com.toonmaker.core.animation.model.Expression
import com.toonmaker.core.animation.model.MouthShape
import com.toonmaker.core.animation.model.Pose

/** What a character looks like at one moment. The 2D renderer draws this. */
data class CharacterFrame(
    val characterId: String,
    val pose: Pose,
    val expression: Expression,
    val mouth: MouthShape,
)

/**
 * The 2D animation runtime (sprite + skeletal + keyframes, with blending between actions).
 * Not implemented in the first working version; the editor and AI only place character
 * clips on the timeline for now.
 */
interface AnimationRuntime {
    fun evaluate(characterId: String, actionId: String, timeUs: Long): CharacterFrame
}
