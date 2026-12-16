package com.toonmaker.core.media.preview

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.toonmaker.core.timeline.render.MediaSegment
import com.toonmaker.core.timeline.render.RenderPlan
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.math.abs

/**
 * Plays a [RenderPlan]: the video sequence in one player and each audio layer (music, voice,
 * sound effects) in its own player kept in sync with it. Uses the same plan as the exporter,
 * so the preview matches the export. Must be used from the main thread.
 */
class PreviewPlayer(context: Context) {
    val videoPlayer: ExoPlayer = ExoPlayer.Builder(context).build()
    private val appContext = context.applicationContext
    private val layers = mutableListOf<Layer>()
    private var video: List<MediaSegment> = emptyList()

    private class Layer(val player: ExoPlayer, val segments: List<MediaSegment>)

    init {
        videoPlayer.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                applyGain(videoPlayer, video)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) syncLayers(force = true) else layers.forEach { it.player.pause() }
            }
        })
    }

    val durationUs: Long get() = video.sumOf { it.durationUs }

    val isPlaying: Boolean get() = videoPlayer.isPlaying

    /** Loads a plan, keeping the current timeline position where possible. */
    fun setPlan(plan: RenderPlan, uris: Map<String, Uri>) {
        val position = positionUs()
        video = plan.video.filter { it.assetId in uris }
        videoPlayer.setMediaItems(video.map { it.toMediaItem(uris.getValue(it.assetId)) })
        videoPlayer.prepare()

        layers.forEach { it.player.release() }
        layers.clear()
        plan.audioLayers.forEach { layer ->
            val segments = layer.segments.filter { it.assetId in uris }
            if (segments.isEmpty()) return@forEach
            val player = ExoPlayer.Builder(appContext).build()
            player.setMediaItems(segments.map { it.toMediaItem(uris.getValue(it.assetId)) })
            player.addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = applyGain(player, segments)
            })
            player.prepare()
            layers += Layer(player, segments)
        }
        seekTo(position.coerceAtMost(durationUs))
    }

    fun play() {
        if (video.isEmpty()) return
        if (videoPlayer.playbackState == Player.STATE_ENDED) seekTo(0)
        videoPlayer.play()
    }

    fun pause() {
        videoPlayer.pause()
        layers.forEach { it.player.pause() }
    }

    fun seekTo(timelineUs: Long) {
        seek(videoPlayer, video, timelineUs)
        applyGain(videoPlayer, video)
        syncLayers(force = true)
    }

    /** Current position on the (render plan) timeline. */
    fun positionUs(): Long {
        val segment = video.getOrNull(videoPlayer.currentMediaItemIndex) ?: return 0L
        return segment.timelineStartUs + videoPlayer.currentPosition * 1_000
    }

    /** Call periodically while playing to correct audio drift. */
    fun syncLayers(force: Boolean = false) {
        val now = positionUs()
        val playing = videoPlayer.playWhenReady && videoPlayer.playbackState != Player.STATE_ENDED
        layers.forEach { layer ->
            val end = layer.segments.lastOrNull()?.let { it.timelineStartUs + it.durationUs } ?: 0L
            if (now >= end) {
                layer.player.pause()
                return@forEach
            }
            val layerPosition = layer.segments.getOrNull(layer.player.currentMediaItemIndex)
                ?.let { it.timelineStartUs + layer.player.currentPosition * 1_000 }
            if (force || layerPosition == null || abs(layerPosition - now) > DRIFT_TOLERANCE_US) {
                seek(layer.player, layer.segments, now)
                applyGain(layer.player, layer.segments)
            }
            if (playing) layer.player.play() else layer.player.pause()
        }
    }

    fun release() {
        videoPlayer.release()
        layers.forEach { it.player.release() }
        layers.clear()
    }

    private fun seek(player: ExoPlayer, segments: List<MediaSegment>, timelineUs: Long) {
        if (segments.isEmpty()) return
        val index = segments.indexOfLast { it.timelineStartUs <= timelineUs }.coerceAtLeast(0)
        val offsetMs = ((timelineUs - segments[index].timelineStartUs) / 1_000).coerceAtLeast(0)
        player.seekTo(index, offsetMs)
    }

    private fun applyGain(player: ExoPlayer, segments: List<MediaSegment>) {
        segments.getOrNull(player.currentMediaItemIndex)?.let { player.volume = it.gain }
    }

    private fun MediaSegment.toMediaItem(uri: Uri): MediaItem = MediaItem.Builder()
        .setUri(uri)
        .setMediaId(clipId)
        .setClippingConfiguration(
            MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(sourceStartUs / 1_000)
                .setEndPositionMs(sourceEndUs / 1_000)
                .build(),
        )
        .build()

    private companion object {
        const val DRIFT_TOLERANCE_US = 150_000L
    }
}

class PreviewPlayerFactory @Inject constructor(@ApplicationContext private val context: Context) {
    fun create(): PreviewPlayer = PreviewPlayer(context)
}
