package com.toonmaker.core.ai

import com.toonmaker.core.ai.engine.LoadableModel
import com.toonmaker.core.ai.engine.ModelSlot
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ModelSlotTest {
    private class FakeModel(override val id: String) : LoadableModel {
        override val estimatedRamMb = 100
        override var isLoaded = false
        override suspend fun load() { isLoaded = true }
        override fun unload() { isLoaded = false }
    }

    @Test
    fun onlyOneModelIsLoadedAtATime() = runTest {
        val slot = ModelSlot()
        val llm = FakeModel("llm")
        val whisper = FakeModel("whisper")
        slot.use(llm) { assertTrue(it.isLoaded) }
        slot.use(whisper) { assertTrue(it.isLoaded) }
        assertFalse(llm.isLoaded)
        assertEquals("whisper", slot.loadedModelId)
        slot.release()
        assertFalse(whisper.isLoaded)
        assertNull(slot.loadedModelId)
    }
}
