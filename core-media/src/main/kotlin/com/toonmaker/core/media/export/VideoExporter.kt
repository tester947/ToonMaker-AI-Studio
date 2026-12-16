package com.toonmaker.core.media.export

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.OptIn
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.toonmaker.core.media.gainProcessor
import com.toonmaker.core.media.storage.StorageLayout
import com.toonmaker.core.timeline.render.ExportSettings
import com.toonmaker.core.timeline.render.MediaSegment
import com.toonmaker.core.timeline.render.RenderPlan
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ExportState {
    data class Progress(val percent: Int) : ExportState
    data class Completed(val file: File, val sizeBytes: Long) : ExportState
    data class Failed(val message: String) : ExportState
}

/**
 * Renders a [RenderPlan] to an MP4 (H.264 video, AAC audio) with Media3 Transformer.
 * Source files are only read. Collecting the returned flow starts the export; cancelling
 * the collection cancels the export and deletes the partial file.
 */
@Singleton
class VideoExporter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val storage: StorageLayout,
) {
    @OptIn(UnstableApi::class)
    fun export(plan: RenderPlan, uris: Map<String, Uri>, settings: ExportSettings, fileName: String): Flow<ExportState> =
        callbackFlow {
            if (plan.video.isEmpty()) {
                trySend(ExportState.Failed("Add a video to the timeline first"))
                close()
                awaitClose { }
                return@callbackFlow
            }
            val output = File(storage.exports, fileName)
            output.delete()
            var finished = false

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(
                    VideoEncoderSettings.Builder().setBitrate(settings.resolution.videoBitrate).build(),
                )
                .build()

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        finished = true
                        trySend(ExportState.Progress(100))
                        trySend(ExportState.Completed(output, output.length()))
                        close()
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        finished = true
                        output.delete()
                        trySend(ExportState.Failed(describe(exportException)))
                        close()
                    }
                })
                .build()

            try {
                transformer.start(buildComposition(plan, uris, settings), output.absolutePath)
            } catch (e: IllegalArgumentException) {
                finished = true
                trySend(ExportState.Failed("This project can't be exported: ${e.message}"))
                close()
            }

            val progress = launch {
                val holder = ProgressHolder()
                while (isActive && !finished) {
                    if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                        trySend(ExportState.Progress(holder.progress))
                    }
                    delay(PROGRESS_INTERVAL_MS)
                }
            }

            awaitClose {
                progress.cancel()
                if (!finished) {
                    transformer.cancel()
                    output.delete()
                }
            }
        }.flowOn(Dispatchers.Main.immediate) // Transformer needs a Looper thread.

    @OptIn(UnstableApi::class)
    private fun buildComposition(plan: RenderPlan, uris: Map<String, Uri>, settings: ExportSettings): Composition {
        val resolution = settings.resolution
        val videoEffects = listOf(
            Presentation.createForWidthAndHeight(resolution.width, resolution.height, Presentation.LAYOUT_SCALE_TO_FIT),
            FrameDropEffect.createDefaultFrameDropEffect(settings.fps.toFloat()),
        )
        val videoItems = plan.video.map { segment ->
            EditedMediaItem.Builder(segment.toMediaItem(uris.getValue(segment.assetId)))
                .setEffects(Effects(listOfNotNull(gainProcessor(segment.gain)), videoEffects))
                .build()
        }
        val sequences = mutableListOf(EditedMediaItemSequence(videoItems))
        plan.audioLayers.forEach { layer ->
            val items = layer.segments.filter { it.assetId in uris }.map { segment ->
                EditedMediaItem.Builder(segment.toMediaItem(uris.getValue(segment.assetId)))
                    .setRemoveVideo(true)
                    .setEffects(Effects(listOfNotNull(gainProcessor(segment.gain)), emptyList()))
                    .build()
            }
            if (items.isNotEmpty()) sequences += EditedMediaItemSequence(items)
        }
        return Composition.Builder(sequences)
            .experimentalSetForceAudioTrack(true)
            .build()
    }

    private fun MediaSegment.toMediaItem(uri: Uri): MediaItem = MediaItem.Builder()
        .setUri(uri)
        .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(sourceStartUs / 1_000)
                .setEndPositionMs(sourceEndUs / 1_000)
                .build(),
        )
        .build()

    private fun describe(e: ExportException): String = when (e.errorCode) {
        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
        ExportException.ERROR_CODE_IO_NO_PERMISSION,
        -> "A media file is missing or no longer accessible"
        ExportException.ERROR_CODE_DECODER_INIT_FAILED,
        ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        -> "One of the files uses a format this phone can't decode"
        ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
        ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED,
        -> "This phone can't encode at this resolution. Try a lower one"
        else -> "Export failed (${e.errorCodeName})"
    }

    /** Copies an export into the shared Movies/ToonMaker folder so it shows in the gallery. */
    suspend fun saveToGallery(file: File): Uri? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/ToonMaker")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        try {
            resolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        } catch (e: Exception) {
            resolver.delete(uri, null, null)
            null
        }
    }

    fun shareIntent(file: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.exports", file)
        return Intent(Intent.ACTION_SEND)
            .setType("video/mp4")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    private companion object {
        const val PROGRESS_INTERVAL_MS = 300L
    }
}
