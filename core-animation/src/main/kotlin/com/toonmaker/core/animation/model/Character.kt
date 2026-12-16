package com.toonmaker.core.animation.model

enum class CharacterCategory(val displayName: String) {
    HUMANS("Humans"),
    ANIMALS("Animals"),
    BIRDS("Birds"),
    FRUITS("Fruits"),
    VEGETABLES("Vegetables"),
    FANTASY("Fantasy"),
    ROBOTS("Robots"),
    VILLAINS("Cartoon villains"),
    EDUCATIONAL("Educational"),
    CUSTOM("Custom"),
}

/** Body layout. Actions declare which rigs they support so one action serves many characters. */
enum class RigType { BIPED, QUADRUPED, BIRD, LIMBED_OBJECT }

enum class Expression { NEUTRAL, SMILE, LAUGH, CRY, ANGRY, SCARED, SURPRISED, CONFUSED, EXCITED, SAD, SLEEPY }

/** Mouth shapes used for approximate lip-sync. */
enum class MouthShape { CLOSED, OPEN, WIDE, ROUNDED, TEETH, NEUTRAL }

data class VoiceSettings(val pitch: Float = 1f, val rate: Float = 1f)

data class CharacterDefinition(
    val id: String,
    val displayName: String,
    val category: CharacterCategory,
    val rig: RigType,
    /** Path of the preview image inside the asset pack; null until art is added. */
    val previewAsset: String? = null,
    /** Sprite sheet or body-part atlas inside the asset pack. */
    val spriteAsset: String? = null,
    val bodyParts: List<String> = DEFAULT_BODY_PARTS[rig].orEmpty(),
    val defaultPose: String = "idle",
    val expressions: Set<Expression> = Expression.entries.toSet(),
    val mouthShapes: Set<MouthShape> = MouthShape.entries.toSet(),
    val voice: VoiceSettings = VoiceSettings(),
    val premium: Boolean = false,
    /** Short placeholder shown until preview art ships. */
    val emoji: String = "🙂",
) {
    companion object {
        val DEFAULT_BODY_PARTS = mapOf(
            RigType.BIPED to listOf("head", "torso", "arm_l", "arm_r", "leg_l", "leg_r", "mouth", "eyes"),
            RigType.QUADRUPED to listOf("head", "body", "leg_fl", "leg_fr", "leg_bl", "leg_br", "tail", "mouth", "eyes"),
            RigType.BIRD to listOf("head", "body", "wing_l", "wing_r", "leg_l", "leg_r", "beak", "eyes"),
            RigType.LIMBED_OBJECT to listOf("body", "arm_l", "arm_r", "leg_l", "leg_r", "mouth", "eyes"),
        )
    }
}
