package com.toonmaker.core.animation.catalog

import com.toonmaker.core.animation.model.ActionCategory
import com.toonmaker.core.animation.model.ActionCategory.BASIC
import com.toonmaker.core.animation.model.ActionCategory.COMMUNICATION
import com.toonmaker.core.animation.model.ActionCategory.DAILY
import com.toonmaker.core.animation.model.ActionCategory.DANCE
import com.toonmaker.core.animation.model.ActionCategory.EMOTION
import com.toonmaker.core.animation.model.ActionCategory.INTERACTION
import com.toonmaker.core.animation.model.ActionCategory.MOVEMENT
import com.toonmaker.core.animation.model.ActionCategory.SPORTS
import com.toonmaker.core.animation.model.ActionDefinition
import com.toonmaker.core.animation.model.CharacterCategory
import com.toonmaker.core.animation.model.CharacterDefinition
import com.toonmaker.core.animation.model.Expression
import com.toonmaker.core.animation.model.RigType
import com.toonmaker.core.animation.model.RigType.BIPED
import com.toonmaker.core.animation.model.RigType.BIRD
import com.toonmaker.core.animation.model.RigType.LIMBED_OBJECT
import com.toonmaker.core.animation.model.RigType.QUADRUPED

/**
 * A small first collection of characters and actions (metadata only; art and rigs are
 * added with the animation runtime). Expand toward 1,000+ assets over time.
 */
object StarterCatalog : AnimationCatalog {
    private fun c(
        id: String,
        name: String,
        category: CharacterCategory,
        rig: RigType,
        emoji: String,
        premium: Boolean = false,
    ) = CharacterDefinition(
        id = id,
        displayName = name,
        category = category,
        rig = rig,
        emoji = emoji,
        premium = premium,
        previewAsset = "characters/$id/preview.webp",
        spriteAsset = "characters/$id/atlas.webp",
    )

    override val characters: List<CharacterDefinition> = listOf(
        c("boy", "Boy", CharacterCategory.HUMANS, BIPED, "👦"),
        c("girl", "Girl", CharacterCategory.HUMANS, BIPED, "👧"),
        c("teacher", "Teacher", CharacterCategory.HUMANS, BIPED, "🧑‍🏫"),
        c("father", "Father", CharacterCategory.HUMANS, BIPED, "👨"),
        c("mother", "Mother", CharacterCategory.HUMANS, BIPED, "👩"),
        c("doctor", "Doctor", CharacterCategory.HUMANS, BIPED, "🧑‍⚕️", premium = true),
        c("dog", "Dog", CharacterCategory.ANIMALS, QUADRUPED, "🐶"),
        c("cat", "Cat", CharacterCategory.ANIMALS, QUADRUPED, "🐱"),
        c("elephant", "Elephant", CharacterCategory.ANIMALS, QUADRUPED, "🐘"),
        c("lion", "Lion", CharacterCategory.ANIMALS, QUADRUPED, "🦁", premium = true),
        c("parrot", "Parrot", CharacterCategory.BIRDS, BIRD, "🦜"),
        c("owl", "Owl", CharacterCategory.BIRDS, BIRD, "🦉", premium = true),
        c("tomato", "Tomato", CharacterCategory.FRUITS, LIMBED_OBJECT, "🍅"),
        c("mango", "Mango", CharacterCategory.FRUITS, LIMBED_OBJECT, "🥭"),
        c("banana", "Banana", CharacterCategory.FRUITS, LIMBED_OBJECT, "🍌"),
        c("brinjal", "Brinjal", CharacterCategory.VEGETABLES, LIMBED_OBJECT, "🍆"),
        c("carrot", "Carrot", CharacterCategory.VEGETABLES, LIMBED_OBJECT, "🥕"),
        c("robot", "Robot", CharacterCategory.ROBOTS, BIPED, "🤖"),
        c("dragon", "Dragon", CharacterCategory.FANTASY, QUADRUPED, "🐉", premium = true),
        c("fairy", "Fairy", CharacterCategory.FANTASY, BIPED, "🧚", premium = true),
        c("villain", "Villain", CharacterCategory.VILLAINS, BIPED, "🦹", premium = true),
    )

    private val all = setOf(BIPED, QUADRUPED, BIRD, LIMBED_OBJECT)
    private val upright = setOf(BIPED, LIMBED_OBJECT)

    private fun a(
        id: String,
        name: String,
        category: ActionCategory,
        seconds: Double,
        loop: Boolean,
        rigs: Set<RigType>,
        expression: Expression? = null,
        premium: Boolean = false,
    ) = ActionDefinition(
        id = id,
        displayName = name,
        category = category,
        durationUs = (seconds * 1_000_000).toLong(),
        loop = loop,
        rigs = rigs,
        expression = expression,
        premium = premium,
    )

    override val actions: List<ActionDefinition> = listOf(
        a("idle", "Idle", BASIC, 2.0, loop = true, rigs = all),
        a("sit", "Sit", BASIC, 1.0, loop = false, rigs = all),
        a("sleep", "Sleep", BASIC, 3.0, loop = true, rigs = all, expression = Expression.SLEEPY),
        a("turn_left", "Turn left", BASIC, 0.5, loop = false, rigs = all),
        a("turn_right", "Turn right", BASIC, 0.5, loop = false, rigs = all),
        a("walk", "Walk", MOVEMENT, 1.0, loop = true, rigs = all),
        a("run", "Run", MOVEMENT, 0.6, loop = true, rigs = all),
        a("jump", "Jump", MOVEMENT, 0.8, loop = false, rigs = all),
        a("fly", "Fly", MOVEMENT, 1.0, loop = true, rigs = setOf(BIRD)),
        a("dance", "Dance", DANCE, 2.0, loop = true, rigs = upright, expression = Expression.EXCITED),
        a("spin", "Spin", DANCE, 1.0, loop = false, rigs = all),
        a("clap", "Clap", DANCE, 0.8, loop = true, rigs = upright),
        a("talk", "Talk", COMMUNICATION, 1.0, loop = true, rigs = all),
        a("wave", "Wave", COMMUNICATION, 1.2, loop = false, rigs = upright, expression = Expression.SMILE),
        a("point", "Point", COMMUNICATION, 0.8, loop = false, rigs = upright),
        a("nod", "Nod", COMMUNICATION, 0.6, loop = false, rigs = all),
        a("smile", "Smile", EMOTION, 1.0, loop = false, rigs = all, expression = Expression.SMILE),
        a("laugh", "Laugh", EMOTION, 1.5, loop = false, rigs = all, expression = Expression.LAUGH),
        a("cry", "Cry", EMOTION, 2.0, loop = true, rigs = all, expression = Expression.CRY),
        a("angry", "Angry", EMOTION, 1.0, loop = false, rigs = all, expression = Expression.ANGRY),
        a("surprised", "Surprised", EMOTION, 0.8, loop = false, rigs = all, expression = Expression.SURPRISED),
        a("eat", "Eat", DAILY, 2.0, loop = true, rigs = all),
        a("read", "Read", DAILY, 3.0, loop = true, rigs = setOf(BIPED), premium = true),
        a("kick_ball", "Kick ball", SPORTS, 1.0, loop = false, rigs = upright, premium = true),
        a("hug", "Hug", INTERACTION, 1.5, loop = false, rigs = upright),
        a("high_five", "High-five", INTERACTION, 1.0, loop = false, rigs = upright),
    )
}
