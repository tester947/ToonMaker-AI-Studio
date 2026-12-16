package com.toonmaker.feature.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Track
import com.toonmaker.core.timeline.model.TrackType
import com.toonmaker.core.ui.theme.ToonColors
import kotlin.math.roundToInt

private val RowHeight = 44.dp
private val RulerHeight = 22.dp
private val HeaderWidth = 104.dp

fun trackColor(type: TrackType): Color = when (type) {
    TrackType.VIDEO, TrackType.IMAGE -> ToonColors.VideoTrack
    TrackType.CHARACTER, TrackType.ANIMATION -> ToonColors.CharacterTrack
    TrackType.VOICE, TrackType.SOUND_EFFECT -> ToonColors.VoiceTrack
    TrackType.MUSIC -> ToonColors.MusicTrack
    TrackType.SUBTITLE, TrackType.TEXT -> ToonColors.TextTrack
}

/**
 * The multi-track timeline. Tap a clip to select it, long-press and drag to move it (it
 * snaps to clip edges and the playhead), tap the ruler to move the playhead.
 */
@Composable
fun TimelineView(
    state: EditorUiState,
    onSelect: (String?) -> Unit,
    onSeek: (Long) -> Unit,
    onMoveClip: (clipId: String, newStartUs: Long) -> Unit,
    onToggleHidden: (String) -> Unit,
    onToggleMuted: (String) -> Unit,
    onToggleLocked: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scale = state.scale
    val tracks = state.timeline.tracks.filter {
        it.type == TrackType.VIDEO || it.type == TrackType.MUSIC || it.clips.isNotEmpty()
    }
    val contentUs = state.timeline.durationUs + TimeUs.fromSeconds(10L)
    val contentWidth = with(density) { scale.usToPx(contentUs).toDp() }
    val horizontal = rememberScrollState()

    Row(modifier.fillMaxWidth().background(ToonColors.Night).verticalScroll(rememberScrollState())) {
        Column(Modifier.width(HeaderWidth)) {
            Box(Modifier.height(RulerHeight))
            tracks.forEach { track ->
                TrackHeader(track, onToggleHidden, onToggleMuted, onToggleLocked)
            }
        }
        Box(Modifier.weight(1f).horizontalScroll(horizontal)) {
            Column(Modifier.width(contentWidth)) {
                Ruler(scale.pxPerSecond, Modifier.fillMaxWidth().height(RulerHeight).pointerInput(scale) {
                    detectTapGestures { onSeek(scale.pxToUs(it.x)) }
                })
                tracks.forEach { track ->
                    TrackRow(
                        track = track,
                        state = state,
                        onSelect = onSelect,
                        onSeek = onSeek,
                        onMoveClip = onMoveClip,
                    )
                }
            }
            Canvas(Modifier.matchParentSize()) {
                val x = scale.usToPx(state.playheadUs)
                drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 2.dp.toPx())
            }
        }
    }
}

@Composable
private fun Ruler(pxPerSecond: Float, modifier: Modifier) {
    Canvas(modifier.background(ToonColors.Surface)) {
        // Pick a tick spacing that keeps ticks at least ~40 px apart.
        val stepSeconds = listOf(1, 2, 5, 10, 30, 60).firstOrNull { it * pxPerSecond >= 40f } ?: 120
        var second = 0
        while (second * pxPerSecond <= size.width) {
            val x = second * pxPerSecond
            drawLine(ToonColors.TextSecondary, Offset(x, size.height * 0.4f), Offset(x, size.height), strokeWidth = 1f)
            second += stepSeconds
        }
    }
}

@Composable
private fun TrackHeader(
    track: Track,
    onToggleHidden: (String) -> Unit,
    onToggleMuted: (String) -> Unit,
    onToggleLocked: (String) -> Unit,
) {
    Row(
        Modifier.height(RowHeight).fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            track.name,
            style = MaterialTheme.typography.labelSmall,
            color = trackColor(track.type),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (track.type.isAudio) {
            SmallToggle(if (track.muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp, "Mute") { onToggleMuted(track.id) }
        } else {
            SmallToggle(if (track.hidden) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, "Hide") { onToggleHidden(track.id) }
        }
        SmallToggle(if (track.locked) Icons.Filled.Lock else Icons.Filled.LockOpen, "Lock") { onToggleLocked(track.id) }
    }
}

@Composable
private fun SmallToggle(icon: ImageVector, description: String, onClick: () -> Unit) {
    Icon(
        icon,
        contentDescription = description,
        tint = ToonColors.TextSecondary,
        modifier = Modifier
            .size(26.dp)
            .clip(RoundedCornerShape(6.dp))
            .pointerInput(Unit) { detectTapGestures { onClick() } }
            .padding(4.dp),
    )
}

@Composable
private fun TrackRow(
    track: Track,
    state: EditorUiState,
    onSelect: (String?) -> Unit,
    onSeek: (Long) -> Unit,
    onMoveClip: (String, Long) -> Unit,
) {
    val scale = state.scale
    Box(
        Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .background(ToonColors.Surface.copy(alpha = if (track.hidden || track.muted) 0.3f else 0.6f))
            .pointerInput(scale) {
                detectTapGestures {
                    onSelect(null)
                    onSeek(scale.pxToUs(it.x))
                }
            },
    ) {
        track.clips.forEach { clip ->
            ClipBox(
                clip = clip,
                track = track,
                selected = clip.id == state.selectedClipId,
                missing = clip.assetId != null && clip.assetId in state.missingAssetIds,
                label = clip.text ?: state.assets[clip.assetId]?.displayName ?: "",
                state = state,
                onSelect = onSelect,
                onMoveClip = onMoveClip,
            )
        }
    }
}

@Composable
private fun ClipBox(
    clip: Clip,
    track: Track,
    selected: Boolean,
    missing: Boolean,
    label: String,
    state: EditorUiState,
    onSelect: (String?) -> Unit,
    onMoveClip: (String, Long) -> Unit,
) {
    val density = LocalDensity.current
    val scale = state.scale
    var dragPx by remember(clip.id, clip.startUs) { mutableFloatStateOf(0f) }
    val startPx = scale.usToPx(clip.startUs)
    val width = with(density) { scale.usToPx(clip.durationUs).toDp() }
    val color = if (missing) ToonColors.Error else trackColor(track.type)

    Box(
        Modifier
            .offset { IntOffset((startPx + dragPx).roundToInt(), 0) }
            .width(width)
            .fillMaxHeight()
            .padding(vertical = 4.dp, horizontal = 1.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(color.copy(alpha = if (clip.enabled) 0.85f else 0.35f))
            .border(if (selected) 2.dp else 0.dp, if (selected) Color.White else Color.Transparent, RoundedCornerShape(6.dp))
            .pointerInput(clip.id) { detectTapGestures { onSelect(clip.id) } }
            .pointerInput(clip.id, clip.startUs, track.locked, scale) {
                if (track.locked) return@pointerInput
                detectDragGesturesAfterLongPress(
                    onDragStart = { onSelect(clip.id) },
                    onDrag = { change, amount ->
                        change.consume()
                        dragPx += amount.x
                    },
                    onDragEnd = {
                        onMoveClip(clip.id, clip.startUs + scale.pxToUs(dragPx))
                        dragPx = 0f
                    },
                    onDragCancel = { dragPx = 0f },
                )
            },
    ) {
        Text(
            if (missing) "Missing: $label" else label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp).fillMaxSize(),
        )
    }
}
