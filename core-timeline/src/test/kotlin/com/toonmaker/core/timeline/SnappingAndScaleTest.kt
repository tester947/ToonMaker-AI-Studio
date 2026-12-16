package com.toonmaker.core.timeline

import com.toonmaker.core.timeline.edit.Snapping
import com.toonmaker.core.timeline.edit.TimelineScale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SnappingAndScaleTest {
    @Test
    fun snapsToNearestClipEdgeWithinThreshold() {
        val t = twoVideos()
        assertEquals(10 * SEC, Snapping.snap(t, 10 * SEC + 80_000, thresholdUs = 100_000))
        assertEquals(10 * SEC + 300_000, Snapping.snap(t, 10 * SEC + 300_000, thresholdUs = 100_000))
    }

    @Test
    fun snapsToPlayhead() {
        assertEquals(7 * SEC, Snapping.snap(twoVideos(), 7 * SEC + 50_000, 100_000, playheadUs = 7 * SEC))
    }

    @Test
    fun movingClipSnapsByItsEndEdge() {
        val t = twoVideos().applyOk(com.toonmaker.core.timeline.edit.TimelineEdit.MoveClip("b", 30 * SEC))
        // Moving "a" (10 s long) so it ends near b's start at 30 s.
        val snapped = Snapping.snapClipStart(t, "a", 19 * SEC + 950_000, thresholdUs = 100_000)
        assertEquals(20 * SEC, snapped)
    }

    @Test
    fun zoomIsClampedAndRoundTrips() {
        var scale = TimelineScale()
        repeat(50) { scale = scale.zoomIn() }
        assertEquals(TimelineScale.MAX_PX_PER_SECOND, scale.pxPerSecond)
        val us = 12_345_678L
        assertTrue(kotlin.math.abs(scale.pxToUs(scale.usToPx(us)) - us) < 10)
    }
}
