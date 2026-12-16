package com.toonmaker.core.timeline.edit

import com.toonmaker.core.common.time.TimeUs

/** Timeline zoom: how many pixels one second takes on screen. */
data class TimelineScale(val pxPerSecond: Float = DEFAULT_PX_PER_SECOND) {
    fun usToPx(us: Long): Float = us.toFloat() / TimeUs.PER_SECOND * pxPerSecond
    fun pxToUs(px: Float): Long = (px / pxPerSecond * TimeUs.PER_SECOND).toLong()

    fun zoomIn(): TimelineScale = copy(pxPerSecond = (pxPerSecond * STEP).coerceAtMost(MAX_PX_PER_SECOND))
    fun zoomOut(): TimelineScale = copy(pxPerSecond = (pxPerSecond / STEP).coerceAtLeast(MIN_PX_PER_SECOND))

    companion object {
        const val DEFAULT_PX_PER_SECOND = 60f
        const val MIN_PX_PER_SECOND = 4f
        const val MAX_PX_PER_SECOND = 600f
        private const val STEP = 1.5f
    }
}
