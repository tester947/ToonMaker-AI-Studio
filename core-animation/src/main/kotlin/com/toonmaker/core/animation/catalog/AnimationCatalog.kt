package com.toonmaker.core.animation.catalog

import com.toonmaker.core.animation.model.ActionDefinition
import com.toonmaker.core.animation.model.CharacterCategory
import com.toonmaker.core.animation.model.CharacterDefinition

interface AnimationCatalog {
    val characters: List<CharacterDefinition>
    val actions: List<ActionDefinition>

    fun character(id: String): CharacterDefinition? = characters.firstOrNull { it.id == id }
    fun action(id: String): ActionDefinition? = actions.firstOrNull { it.id == id }
    fun charactersIn(category: CharacterCategory) = characters.filter { it.category == category }

    /** Actions this character's rig can perform. */
    fun actionsFor(character: CharacterDefinition) = actions.filter { character.rig in it.rigs }

    /** Finds a character by id or display name, case-insensitively ("Tomato", "tomato"). */
    fun findCharacter(nameOrId: String): CharacterDefinition? {
        val key = nameOrId.trim().lowercase()
        return characters.firstOrNull { it.id == key || it.displayName.lowercase() == key }
    }
}
