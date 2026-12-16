package com.toonmaker.core.animation.lipsync

import com.toonmaker.core.animation.model.MouthShape

/** A timestamped piece of speech, as produced by the speech engine (word level is best). */
data class SpeechSegment(val startUs: Long, val endUs: Long, val text: String)

data class MouthCue(val atUs: Long, val shape: MouthShape)

/**
 * Approximate lip-sync: spreads each word's letters across its time span and maps letter
 * groups to mouth shapes. Silence between words closes the mouth.
 */
object LipSync {
    /** Mouth changes faster than this look jittery, so shorter cues are merged. */
    const val MIN_CUE_US = 60_000L

    fun cues(segments: List<SpeechSegment>): List<MouthCue> {
        val raw = mutableListOf<MouthCue>()
        for (segment in segments.sortedBy { it.startUs }) {
            val letters = segment.text.lowercase().filter { it.isLetter() }
            val span = segment.endUs - segment.startUs
            if (letters.isEmpty() || span <= 0) continue
            val step = span / letters.length
            letters.forEachIndexed { i, ch -> raw += MouthCue(segment.startUs + i * step, shapeFor(ch)) }
            raw += MouthCue(segment.endUs, MouthShape.CLOSED)
        }
        return simplify(raw)
    }

    fun shapeFor(letter: Char): MouthShape = when (letter.lowercaseChar()) {
        'a', 'h' -> MouthShape.WIDE
        'o', 'u', 'w', 'q' -> MouthShape.ROUNDED
        'e', 'i', 'y', 's', 'z', 'c', 'j' -> MouthShape.TEETH
        'm', 'b', 'p' -> MouthShape.CLOSED
        'f', 'v', 't', 'd', 'n', 'l', 'r', 'k', 'g', 'x' -> MouthShape.OPEN
        else -> MouthShape.NEUTRAL
    }

    private fun simplify(cues: List<MouthCue>): List<MouthCue> {
        val out = mutableListOf<MouthCue>()
        for (cue in cues) {
            val last = out.lastOrNull()
            when {
                last == null -> out += cue
                last.shape == cue.shape -> Unit
                cue.atUs - last.atUs < MIN_CUE_US && cue.shape != MouthShape.CLOSED -> Unit
                else -> out += cue
            }
        }
        return out
    }
}
