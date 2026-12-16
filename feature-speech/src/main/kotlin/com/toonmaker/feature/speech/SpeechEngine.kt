package com.toonmaker.feature.speech

import com.toonmaker.core.ai.engine.LoadableModel
import com.toonmaker.core.ai.engine.ModelSlot
import com.toonmaker.core.animation.lipsync.SpeechSegment
import com.toonmaker.core.common.IdGenerator
import com.toonmaker.core.common.model.ModelCatalog
import com.toonmaker.core.media.storage.ModelStore
import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.TrackType
import javax.inject.Inject
import javax.inject.Singleton

/** Timestamped speech, used for voice commands, subtitles and lip-sync. */
data class Transcript(val language: String, val segments: List<SpeechSegment>) {
    val text: String get() = segments.joinToString(" ") { it.text }
}

class SpeechUnavailableException(message: String) : Exception(message)

interface SpeechRecognizerEngine : LoadableModel {
    /** True when the model file is downloaded and the native runtime is present. */
    val isAvailable: Boolean

    /** Transcribes 16 kHz mono PCM audio. */
    suspend fun transcribe(pcm16kMono: ShortArray, language: String = "en"): Transcript
}

/**
 * Offline speech recognition through whisper.cpp.
 *
 * Not wired up yet: the whisper.cpp JNI library isn't built into the app in this version,
 * so [isAvailable] is false and [transcribe] throws. The interface, model handling and
 * the one-model-at-a-time rule are in place for it.
 */
@Singleton
class WhisperCppSpeechEngine @Inject constructor(
    private val modelStore: ModelStore,
) : SpeechRecognizerEngine {
    private val model = requireNotNull(ModelCatalog.byId("whisper-base-en"))

    override val id: String = model.id
    override val estimatedRamMb: Int = model.ramMb
    override var isLoaded: Boolean = false
        private set

    val isModelDownloaded: Boolean get() = modelStore.isInstalled(model)
    override val isAvailable: Boolean get() = isModelDownloaded && NATIVE_RUNTIME_BUNDLED

    override suspend fun load() {
        if (!isAvailable) throw SpeechUnavailableException(unavailableReason())
        isLoaded = true
    }

    override fun unload() {
        isLoaded = false
    }

    override suspend fun transcribe(pcm16kMono: ShortArray, language: String): Transcript =
        throw SpeechUnavailableException(unavailableReason())

    fun unavailableReason(): String = when {
        !NATIVE_RUNTIME_BUNDLED -> "Offline speech recognition is coming in a later update."
        !isModelDownloaded -> "Download the speech model in Profile > Model downloads first."
        else -> "Speech recognition isn't ready."
    }

    private companion object {
        const val NATIVE_RUNTIME_BUNDLED = false
    }
}

/** Runs speech through the shared [ModelSlot] so it never overlaps the language model. */
class SpeechService @Inject constructor(
    private val engine: WhisperCppSpeechEngine,
    private val slot: ModelSlot,
) {
    val isAvailable: Boolean get() = engine.isAvailable
    fun unavailableReason(): String = engine.unavailableReason()

    suspend fun transcribe(pcm: ShortArray): Transcript = slot.use(engine) { it.transcribe(pcm) }
}

/** Turns a transcript into subtitle clips, applied as one undoable edit. */
object SubtitleBuilder {
    fun edit(transcript: Transcript, timeline: Timeline, ids: IdGenerator = IdGenerator.Random): TimelineEdit.Composite? {
        val track = timeline.firstTrackOf(TrackType.SUBTITLE) ?: return null
        val clips = transcript.segments
            .filter { it.text.isNotBlank() && it.endUs > it.startUs }
            .map { Clip(id = ids.newId(), startUs = it.startUs, sourceStartUs = 0, sourceEndUs = it.endUs - it.startUs, text = it.text.trim()) }
        if (clips.isEmpty()) return null
        return TimelineEdit.Composite(clips.map { TimelineEdit.AddClip(track.id, it) }, label = "Add subtitles")
    }
}
