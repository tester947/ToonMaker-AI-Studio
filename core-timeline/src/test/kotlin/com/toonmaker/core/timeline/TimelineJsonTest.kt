package com.toonmaker.core.timeline

import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.io.TimelineJson
import com.toonmaker.core.timeline.model.Keyframe
import com.toonmaker.core.timeline.model.Transform
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TimelineJsonTest {
    @Test
    fun roundTripsATimeline() {
        val t = twoVideos()
            .applyOk(TimelineEdit.SplitClip("a", 4 * SEC, "a2"))
            .applyOk(TimelineEdit.AddKeyframe("b", Keyframe(SEC, Transform(rotationDegrees = 90f))))
            .applyOk(TimelineEdit.SetTrackVolume(MUSIC, 30))
        assertEquals(t, TimelineJson.decodeOrNull(TimelineJson.encode(t)))
    }

    @Test
    fun rejectsGarbageAndFutureVersions() {
        assertNull(TimelineJson.decodeOrNull("not json"))
        assertNull(TimelineJson.decodeOrNull("""{"schemaVersion":99,"timeline":{"tracks":[]}}"""))
    }
}
