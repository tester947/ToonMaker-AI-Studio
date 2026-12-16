package com.toonmaker.core.common.model

enum class ModelKind { LANGUAGE, SPEECH }

/**
 * An optional on-device model. Models are never bundled in the APK; the user chooses to
 * download them, and the app explains size and RAM needs first.
 */
data class ModelInfo(
    val id: String,
    val kind: ModelKind,
    val displayName: String,
    val fileName: String,
    val downloadSizeMb: Int,
    val ramMb: Int,
    val license: String,
    val description: String,
)

object ModelCatalog {
    /** Candidates sized for 6 GB phones. Licences must be re-checked before shipping. */
    val models = listOf(
        ModelInfo(
            id = "assistant-small",
            kind = ModelKind.LANGUAGE,
            displayName = "Assistant (small)",
            fileName = "assistant-small-q4.gguf",
            downloadSizeMb = 1_000,
            ramMb = 1_500,
            license = "To be confirmed",
            description = "A ~1.5B parameter instruction model in GGUF Q4 format for llama.cpp. Plans edits and stories.",
        ),
        ModelInfo(
            id = "whisper-base-en",
            kind = ModelKind.SPEECH,
            displayName = "Speech recognition (English)",
            fileName = "ggml-base.en.bin",
            downloadSizeMb = 142,
            ramMb = 400,
            license = "MIT (whisper.cpp / OpenAI Whisper)",
            description = "whisper.cpp base.en model for voice commands and subtitles.",
        ),
    )

    fun byId(id: String) = models.firstOrNull { it.id == id }
}
