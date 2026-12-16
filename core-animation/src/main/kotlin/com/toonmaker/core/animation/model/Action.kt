package com.toonmaker.core.animation.model

enum class ActionCategory(val displayName: String) {
    BASIC("Basic"),
    MOVEMENT("Movement"),
    DANCE("Dance"),
    COMMUNICATION("Communication"),
    EMOTION("Emotions"),
    DAILY("Daily activities"),
    SPORTS("Sports"),
    INTERACTION("Interactions"),
    OBJECT("Object activities"),
    VEHICLE("Vehicle activities"),
}

/** A named pose: rotation in degrees for each body part, plus an offset of the whole body. */
data class Pose(
    val name: String,
    val partRotations: Map<String, Float> = emptyMap(),
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
)

data class PoseKeyframe(val offsetUs: Long, val pose: Pose)

data class ActionDefinition(
    val id: String,
    val displayName: String,
    val category: ActionCategory,
    val durationUs: Long,
    val loop: Boolean,
    val rigs: Set<RigType>,
    val startPose: Pose = Pose("idle"),
    val endPose: Pose = Pose("idle"),
    val keyframes: List<PoseKeyframe> = emptyList(),
    /** Blend time from the previous action. */
    val transitionUs: Long = 200_000,
    val soundAsset: String? = null,
    val expression: Expression? = null,
    val premium: Boolean = false,
)
