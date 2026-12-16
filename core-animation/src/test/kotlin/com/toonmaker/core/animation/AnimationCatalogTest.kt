package com.toonmaker.core.animation

import com.toonmaker.core.animation.catalog.StarterCatalog
import com.toonmaker.core.animation.lipsync.LipSync
import com.toonmaker.core.animation.lipsync.SpeechSegment
import com.toonmaker.core.animation.model.MouthShape
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AnimationCatalogTest {
    @Test
    fun idsAreUnique() {
        assertEquals(StarterCatalog.characters.size, StarterCatalog.characters.map { it.id }.toSet().size)
        assertEquals(StarterCatalog.actions.size, StarterCatalog.actions.map { it.id }.toSet().size)
    }

    @Test
    fun actionsAreSharedAcrossCompatibleRigs() {
        val tomato = StarterCatalog.findCharacter("Tomato")!!
        val elephant = StarterCatalog.findCharacter("elephant")!!
        assertTrue(StarterCatalog.actionsFor(tomato).any { it.id == "dance" })
        assertTrue(StarterCatalog.actionsFor(elephant).any { it.id == "walk" })
        assertFalse(StarterCatalog.actionsFor(elephant).any { it.id == "dance" })
    }

    @Test
    fun lipSyncClosesMouthBetweenWords() {
        val cues = LipSync.cues(
            listOf(
                SpeechSegment(0, 400_000, "hello"),
                SpeechSegment(600_000, 900_000, "bob"),
            ),
        )
        assertEquals(MouthShape.WIDE, cues.first().shape)
        assertTrue(cues.any { it.atUs == 400_000L && it.shape == MouthShape.CLOSED })
        assertEquals(MouthShape.CLOSED, cues.last().shape)
        assertTrue(cues.zipWithNext().all { (a, b) -> a.atUs <= b.atUs && a.shape != b.shape })
    }
}
