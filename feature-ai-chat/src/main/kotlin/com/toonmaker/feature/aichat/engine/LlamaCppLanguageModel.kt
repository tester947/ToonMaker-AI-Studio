package com.toonmaker.feature.aichat.engine

import com.toonmaker.core.ai.engine.CommandInterpreter
import com.toonmaker.core.ai.engine.FallbackCommandInterpreter
import com.toonmaker.core.ai.engine.LanguageModel
import com.toonmaker.core.ai.engine.LlmCommandInterpreter
import com.toonmaker.core.ai.engine.ModelSlot
import com.toonmaker.core.ai.engine.RuleBasedInterpreter
import com.toonmaker.core.common.model.ModelCatalog
import com.toonmaker.core.media.storage.ModelStore
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Local language model through llama.cpp.
 *
 * Stub in this version: the llama.cpp JNI library isn't built into the app yet, so the
 * model reports itself unavailable and the assistant uses [RuleBasedInterpreter]. The
 * model file is never bundled; users download it from Profile > Model downloads.
 */
@Singleton
class LlamaCppLanguageModel @Inject constructor(private val modelStore: ModelStore) : LanguageModel {
    private val info = requireNotNull(ModelCatalog.byId("assistant-small"))

    override val id: String = info.id
    override val estimatedRamMb: Int = info.ramMb
    override var isLoaded: Boolean = false
        private set

    val isAvailable: Boolean get() = NATIVE_RUNTIME_BUNDLED && modelStore.isInstalled(info)

    override suspend fun load() {
        check(isAvailable) { "The local language model isn't available" }
        isLoaded = true
    }

    override fun unload() {
        isLoaded = false
    }

    override suspend fun complete(systemPrompt: String, userPrompt: String, maxTokens: Int): String =
        throw UnsupportedOperationException("llama.cpp runtime is not bundled in this version")

    private companion object {
        const val NATIVE_RUNTIME_BUNDLED = false
    }
}

/** Picks the model when it's usable, otherwise the offline rules. */
class AssistantInterpreterProvider @Inject constructor(
    private val model: LlamaCppLanguageModel,
    private val slot: ModelSlot,
) {
    fun get(): CommandInterpreter = FallbackCommandInterpreter(
        primary = if (model.isAvailable) LlmCommandInterpreter(model, slot) else null,
        fallback = RuleBasedInterpreter(),
    )

    val usesLocalModel: Boolean get() = model.isAvailable
}
