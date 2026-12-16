package com.toonmaker.core.ai.engine

import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.timeline.model.Timeline

/** A compact text description of the project for the model's prompt. */
object ProjectContext {
    fun describe(timeline: Timeline): String = buildString {
        appendLine("Duration: ${TimeUs.format(timeline.durationUs)}")
        timeline.tracks.filter { it.clips.isNotEmpty() }.forEach { track ->
            append("${track.type} (${track.clips.size} clips, volume ${track.volumePercent}%")
            if (track.muted) append(", muted")
            appendLine("):")
            track.clips.forEachIndexed { i, clip ->
                val label = clip.text?.let { " \"${it.take(40)}\"" } ?: ""
                appendLine("  ${i + 1}. ${TimeUs.format(clip.startUs)}-${TimeUs.format(clip.endUs)}$label")
            }
        }
        if (timeline.allClips().isEmpty()) appendLine("The timeline is empty.")
    }
}
