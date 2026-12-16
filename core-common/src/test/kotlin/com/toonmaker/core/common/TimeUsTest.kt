package com.toonmaker.core.common

import com.toonmaker.core.common.time.TimeUs
import kotlin.test.Test
import kotlin.test.assertEquals

class TimeUsTest {
    @Test
    fun frameDurationRoundsToNearestMicrosecond() {
        assertEquals(33_333L, TimeUs.frameDuration(30))
        assertEquals(41_667L, TimeUs.frameDuration(24))
    }

    @Test
    fun formatsShortAndLongDurations() {
        assertEquals("0:05.5", TimeUs.format(5_500_000))
        assertEquals("1:02:03", TimeUs.format(TimeUs.fromSeconds(3723L)))
    }
}
