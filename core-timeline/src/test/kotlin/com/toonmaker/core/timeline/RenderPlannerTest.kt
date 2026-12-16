package com.toonmaker.core.timeline

import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.model.TrackType
import com.toonmaker.core.timeline.render.ExportResolution
import com.toonmaker.core.timeline.render.ExportSettings
import com.toonmaker.core.timeline.render.RenderPlanner
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RenderPlannerTest {
    private fun withMusic(lengthUs: Long = 60 * SEC) = twoVideos()
        .applyOk(TimelineEdit.AppendClip(MUSIC, videoClip("song", lengthUs = lengthUs, asset = "mp3")))

    @Test
    fun firstWorkingVersionScenario() {
        // Two videos + one MP3 at 30% volume.
        val plan = RenderPlanner.plan(withMusic().applyOk(TimelineEdit.SetTrackVolume(MUSIC, 30)))
        assertEquals(listOf("asset-a", "asset-b"), plan.video.map { it.assetId })
        assertEquals(20 * SEC, plan.durationUs)
        val music = plan.audioLayers.single()
        assertEquals(TrackType.MUSIC, music.trackType)
        assertEquals(0.3f, music.segments.single().gain, 0.0001f)
        // Music longer than the video is cut at the end of the video.
        assertEquals(20 * SEC, music.segments.single().durationUs)
        assertEquals(setOf("asset-a", "asset-b", "mp3"), plan.assetIds)
    }

    @Test
    fun mutedOrNonSoloTracksAreDropped() {
        val muted = withMusic().applyOk(TimelineEdit.SetTrackMuted(MUSIC, true))
        assertTrue(RenderPlanner.plan(muted).audioLayers.isEmpty())

        val soloVoice = withMusic()
            .applyOk(TimelineEdit.AppendClip("track-voice", videoClip("vo", lengthUs = 5 * SEC, asset = "voice")))
            .applyOk(TimelineEdit.SetTrackSolo("track-voice", true))
        assertEquals(listOf(TrackType.VOICE), RenderPlanner.plan(soloVoice).audioLayers.map { it.trackType })
    }

    @Test
    fun gapsAreClosedWithWarning() {
        val plan = RenderPlanner.plan(twoVideos().applyOk(TimelineEdit.MoveClip("b", 15 * SEC)))
        assertEquals(10 * SEC, plan.video[1].timelineStartUs)
        assertTrue(plan.warnings.any { "Gaps" in it })
    }

    @Test
    fun disabledClipsAndHiddenTrackAreSkipped() {
        val disabled = twoVideos().applyOk(TimelineEdit.SetClipEnabled("a", false))
        assertEquals(listOf("asset-b"), RenderPlanner.plan(disabled).video.map { it.assetId })
        val hidden = twoVideos().applyOk(TimelineEdit.SetTrackHidden(VIDEO, true))
        assertTrue(RenderPlanner.plan(hidden).isEmpty)
    }

    @Test
    fun overUnityGainIsClamped() {
        val loud = twoVideos().applyOk(TimelineEdit.SetClipVolume("a", 200))
        val plan = RenderPlanner.plan(loud)
        assertEquals(1f, plan.video.first().gain)
        assertTrue(plan.warnings.any { "clipping" in it })
    }

    @Test
    fun sizeEstimateScalesWithResolution() {
        val minute = 60 * SEC
        val p480 = ExportSettings(ExportResolution.P480).estimateBytes(minute)
        val p720 = ExportSettings(ExportResolution.P720).estimateBytes(minute)
        assertTrue(p480 < p720)
        // 5 Mbps + 128 kbps for 60 s is about 38 MB.
        assertEquals(38_460_000L, p720)
    }

    @Test
    fun speedChangesPlayAt1xWithWarningForNow() {
        val plan = RenderPlanner.plan(twoVideos().applyOk(TimelineEdit.SetClipSpeed("b", 200)))
        assertEquals(20 * SEC, plan.durationUs)
        assertTrue(plan.warnings.any { "Speed" in it })
    }
}
