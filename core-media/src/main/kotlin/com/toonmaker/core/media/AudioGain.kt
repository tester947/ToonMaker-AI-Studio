package com.toonmaker.core.media

import androidx.annotation.OptIn
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi

/** Builds an audio processor that scales volume by [gain] (0..1) for mono and stereo input. */
@OptIn(UnstableApi::class)
internal fun gainProcessor(gain: Float): AudioProcessor? {
    if (gain >= 0.999f) return null
    return ChannelMixingAudioProcessor().apply {
        for (channels in 1..2) {
            putChannelMixingMatrix(ChannelMixingMatrix.create(channels, channels).scaleBy(gain.coerceIn(0f, 1f)))
        }
    }
}
