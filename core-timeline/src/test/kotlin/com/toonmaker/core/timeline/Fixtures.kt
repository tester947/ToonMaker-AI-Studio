package com.toonmaker.core.timeline

import com.toonmaker.core.timeline.edit.EditOutcome
import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.edit.TimelineReducer
import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Timeline
import kotlin.test.fail

const val SEC = 1_000_000L
const val VIDEO = "track-video"
const val MUSIC = "track-music"

fun videoClip(id: String, startUs: Long = 0, lengthUs: Long = 10 * SEC, asset: String = "asset-$id") = Clip(
    id = id,
    assetId = asset,
    startUs = startUs,
    sourceStartUs = 0,
    sourceEndUs = lengthUs,
    sourceMaxUs = lengthUs,
)

fun Timeline.applyOk(edit: TimelineEdit): Timeline = when (val o = TimelineReducer.apply(this, edit)) {
    is EditOutcome.Applied -> o.timeline
    is EditOutcome.Rejected -> fail("Expected $edit to apply, but it was rejected: ${o.error}")
}

fun Timeline.applyRejected(edit: TimelineEdit) = when (val o = TimelineReducer.apply(this, edit)) {
    is EditOutcome.Applied -> fail("Expected $edit to be rejected")
    is EditOutcome.Rejected -> o.error
}

fun Timeline.clip(id: String): Clip = findClip(id)?.clip ?: fail("No clip $id")

/** Two 10 s videos back to back on the video track. */
fun twoVideos(): Timeline = Timeline.empty()
    .applyOk(TimelineEdit.AppendClip(VIDEO, videoClip("a")))
    .applyOk(TimelineEdit.AppendClip(VIDEO, videoClip("b")))
