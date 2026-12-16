package com.toonmaker.core.common.time

/**
 * The app uses integer microseconds everywhere for timing (timeline, preview, export).
 * Floating point seconds are only used for display.
 */
object TimeUs {
    const val PER_MS: Long = 1_000L
    const val PER_SECOND: Long = 1_000_000L

    fun fromMs(ms: Long): Long = ms * PER_MS
    fun fromSeconds(seconds: Long): Long = seconds * PER_SECOND
    fun fromSeconds(seconds: Double): Long = Math.round(seconds * PER_SECOND)
    fun toMs(us: Long): Long = us / PER_MS

    /** Length of one frame at [fps], rounded to the nearest microsecond. */
    fun frameDuration(fps: Int): Long {
        require(fps > 0) { "fps must be positive" }
        return (PER_SECOND + fps / 2) / fps
    }

    /** Formats as `m:ss.f` (or `h:mm:ss` for long media) for timeline labels. */
    fun format(us: Long): String {
        val safe = us.coerceAtLeast(0)
        val totalSeconds = safe / PER_SECOND
        val tenths = (safe % PER_SECOND) / 100_000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            "%d:%02d:%02d".format(hours, minutes, seconds)
        } else {
            "%d:%02d.%d".format(minutes, seconds, tenths)
        }
    }
}
