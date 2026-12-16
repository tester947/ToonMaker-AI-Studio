package com.toonmaker.core.ai.engine

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A local model that can be loaded into and released from memory. */
interface LoadableModel {
    val id: String

    /** Approximate RAM while loaded, used to refuse loading on low-memory devices. */
    val estimatedRamMb: Int
    val isLoaded: Boolean

    suspend fun load()
    fun unload()
}

/** On-device text generation (llama.cpp). */
interface LanguageModel : LoadableModel {
    suspend fun complete(systemPrompt: String, userPrompt: String, maxTokens: Int = 512): String
}

/**
 * Keeps at most one model in memory at a time (6 GB phones can't hold the language model
 * and the speech model together). Loading another model unloads the current one.
 */
class ModelSlot {
    private val mutex = Mutex()
    private var current: LoadableModel? = null

    suspend fun <M : LoadableModel, T> use(model: M, block: suspend (M) -> T): T = mutex.withLock {
        val loaded = current
        if (loaded != null && loaded.id != model.id) {
            loaded.unload()
            current = null
        }
        if (!model.isLoaded) model.load()
        current = model
        block(model)
    }

    /** Called on memory pressure or before heavy rendering. */
    suspend fun release() = mutex.withLock {
        current?.unload()
        current = null
    }

    val loadedModelId: String? get() = current?.id
}
