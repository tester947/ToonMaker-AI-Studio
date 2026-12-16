package com.toonmaker.feature.editor

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterNone
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.LastPage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.toonmaker.core.common.model.MediaKind
import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.timeline.model.TrackType
import com.toonmaker.core.ui.components.ToolButton
import com.toonmaker.core.ui.theme.ToonColors
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private enum class EditorDialog { CLIP_VOLUME, MUSIC_VOLUME }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorRoute(
    onBack: () -> Unit,
    onExport: (projectId: String) -> Unit,
    onOpenAi: (projectId: String) -> Unit,
    autoImport: String? = null,
    viewModel: EditorViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<EditorDialog?>(null) }
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var autoImportDone by rememberSaveable { mutableStateOf(false) }

    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        viewModel.import(it, MediaKind.VIDEO)
    }
    val pickAudio = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        viewModel.import(it, MediaKind.AUDIO)
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) {
        viewModel.import(it, MediaKind.IMAGE)
    }

    LaunchedEffect(Unit) { viewModel.messages.collect { snackbar.showSnackbar(it) } }
    LaunchedEffect(state.loading) {
        if (!state.loading && !autoImportDone) {
            autoImportDone = true
            when (autoImport) {
                "video" -> pickVideo.launch(arrayOf("video/*"))
                "audio" -> pickAudio.launch(arrayOf("audio/*"))
            }
        }
    }

    Scaffold(
        containerColor = ToonColors.Night,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            if (!fullscreen) {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = ToonColors.Night),
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                    },
                    title = { Text(state.projectName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    actions = {
                        IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                            Icon(Icons.AutoMirrored.Filled.Undo, "Undo ${state.undoLabel.orEmpty()}")
                        }
                        IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                            Icon(Icons.AutoMirrored.Filled.Redo, "Redo")
                        }
                        IconButton(onClick = viewModel::saveNow) { Icon(Icons.Filled.Save, "Save") }
                        Button(
                            onClick = { viewModel.player.pause(); onExport(viewModel.projectId) },
                            enabled = state.timeline.firstTrackOf(TrackType.VIDEO)?.clips?.isNotEmpty() == true,
                            modifier = Modifier.padding(end = 8.dp),
                        ) { Text("Export") }
                    },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PreviewArea(viewModel, state, fullscreen, onToggleFullscreen = { fullscreen = !fullscreen })
            if (fullscreen) return@Column

            if (state.missingAssetIds.isNotEmpty() || state.warnings.isNotEmpty()) {
                val text = buildList {
                    if (state.missingAssetIds.isNotEmpty()) add("${state.missingAssetIds.size} media file(s) are missing")
                    addAll(state.warnings)
                }.joinToString(" · ")
                Row(
                    Modifier.fillMaxWidth().background(ToonColors.SurfaceHigh).padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Warning, null, tint = ToonColors.Gold, modifier = Modifier.padding(end = 8.dp))
                    Text(text, style = MaterialTheme.typography.labelSmall, color = ToonColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }

            TimelineView(
                state = state,
                onSelect = viewModel::select,
                onSeek = viewModel::seekTo,
                onMoveClip = viewModel::moveClip,
                onToggleHidden = viewModel::toggleHidden,
                onToggleMuted = viewModel::toggleMuted,
                onToggleLocked = viewModel::toggleLock,
                modifier = Modifier.weight(1f),
            )

            ToolRow(
                hasSelection = state.selectedClip != null,
                hasClipboard = state.hasClipboard,
                onSplit = viewModel::splitAtPlayhead,
                onTrimStart = viewModel::trimStartToPlayhead,
                onTrimEnd = viewModel::trimEndToPlayhead,
                onVolume = { dialog = EditorDialog.CLIP_VOLUME },
                onRotate = viewModel::rotateSelected,
                onDuplicate = viewModel::duplicateSelected,
                onCopy = viewModel::copySelected,
                onPaste = viewModel::paste,
                onDelete = viewModel::deleteSelected,
                onZoomIn = viewModel::zoomIn,
                onZoomOut = viewModel::zoomOut,
                onComingSoon = { feature -> scope.launch { snackbar.showSnackbar("$feature is coming in a later update") } },
            )

            Row(
                Modifier.fillMaxWidth().background(ToonColors.Surface).padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                ToolButton("Video", Icons.Filled.VideoLibrary, { pickVideo.launch(arrayOf("video/*")) }, enabled = !state.importing)
                ToolButton("Audio", Icons.Filled.LibraryMusic, { pickAudio.launch(arrayOf("audio/*")) }, enabled = !state.importing)
                ToolButton("Image", Icons.Filled.Image, { pickImage.launch(arrayOf("image/*")) }, enabled = !state.importing)
                ToolButton("Music vol", Icons.Filled.MusicNote, { dialog = EditorDialog.MUSIC_VOLUME })
                ToolButton("AI", Icons.Filled.AutoAwesome, { viewModel.player.pause(); onOpenAi(viewModel.projectId) })
            }
        }
    }

    when (dialog) {
        EditorDialog.CLIP_VOLUME -> {
            val clip = state.selectedClip
            if (clip != null) {
                VolumeDialog(
                    title = "Clip volume",
                    initialPercent = clip.volumePercent,
                    onDismiss = { dialog = null },
                    onConfirm = { viewModel.setSelectedVolume(it); dialog = null },
                )
            }
        }
        EditorDialog.MUSIC_VOLUME -> VolumeDialog(
            title = "Background music volume",
            initialPercent = state.musicVolumePercent,
            onDismiss = { dialog = null },
            onConfirm = { viewModel.setMusicVolume(it); dialog = null },
        )
        null -> Unit
    }
}

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun PreviewArea(viewModel: EditorViewModel, state: EditorUiState, fullscreen: Boolean, onToggleFullscreen: () -> Unit) {
    Column(Modifier.fillMaxWidth().then(if (fullscreen) Modifier.fillMaxSize() else Modifier).background(Color.Black)) {
        Box(
            Modifier.fillMaxWidth().then(if (fullscreen) Modifier.weight(1f) else Modifier.aspectRatio(16f / 9f)),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    PlayerView(context).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        player = viewModel.player.videoPlayer
                    }
                },
                onRelease = { it.player = null },
            )
            if (state.timeline.firstTrackOf(TrackType.VIDEO)?.clips.isNullOrEmpty()) {
                Text("Import a video to start", color = ToonColors.TextSecondary)
            }
        }
        Row(
            Modifier.fillMaxWidth().background(ToonColors.Night).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "${TimeUs.format(state.playheadUs)} / ${TimeUs.format(state.timeline.durationUs)}",
                style = MaterialTheme.typography.labelMedium,
                color = ToonColors.TextSecondary,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { viewModel.stepFrame(forward = false) }) { Icon(Icons.Filled.SkipPrevious, "Previous frame") }
            IconButton(onClick = viewModel::togglePlay) {
                Icon(if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (state.isPlaying) "Pause" else "Play")
            }
            IconButton(onClick = { viewModel.stepFrame(forward = true) }) { Icon(Icons.Filled.SkipNext, "Next frame") }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onToggleFullscreen) {
                Icon(if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen, "Full screen")
            }
        }
    }
}

@Composable
private fun ToolRow(
    hasSelection: Boolean,
    hasClipboard: Boolean,
    onSplit: () -> Unit,
    onTrimStart: () -> Unit,
    onTrimEnd: () -> Unit,
    onVolume: () -> Unit,
    onRotate: () -> Unit,
    onDuplicate: () -> Unit,
    onCopy: () -> Unit,
    onPaste: () -> Unit,
    onDelete: () -> Unit,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onComingSoon: (String) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().background(ToonColors.Surface).horizontalScroll(rememberScrollState()).padding(vertical = 4.dp),
    ) {
        ToolButton("Split", Icons.Filled.ContentCut, onSplit, enabled = hasSelection)
        ToolButton("Trim in", Icons.Filled.FirstPage, onTrimStart, enabled = hasSelection)
        ToolButton("Trim out", Icons.Filled.LastPage, onTrimEnd, enabled = hasSelection)
        ToolButton("Volume", Icons.Filled.VolumeUp, onVolume, enabled = hasSelection)
        ToolButton("Duplicate", Icons.Filled.FilterNone, onDuplicate, enabled = hasSelection)
        ToolButton("Copy", Icons.Filled.ContentCopy, onCopy, enabled = hasSelection)
        ToolButton("Paste", Icons.Filled.ContentPaste, onPaste, enabled = hasClipboard)
        ToolButton("Delete", Icons.Filled.Delete, onDelete, enabled = hasSelection)
        ToolButton("Rotate", Icons.Filled.RotateRight, onRotate, enabled = hasSelection)
        ToolButton("Crop", Icons.Filled.Crop, { onComingSoon("Crop") })
        ToolButton("Speed", Icons.Filled.Speed, { onComingSoon("Speed") })
        ToolButton("Opacity", Icons.Filled.Opacity, { onComingSoon("Opacity") })
        ToolButton("Transition", Icons.Filled.SwapHoriz, { onComingSoon("Transitions") })
        ToolButton("Effects", Icons.Filled.AutoFixHigh, { onComingSoon("Effects") })
        Spacer(Modifier.width(8.dp))
        ToolButton("Zoom out", Icons.Filled.ZoomOut, onZoomOut)
        ToolButton("Zoom in", Icons.Filled.ZoomIn, onZoomIn)
    }
}

@Composable
private fun VolumeDialog(title: String, initialPercent: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var value by remember { mutableFloatStateOf(initialPercent.toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text("${value.roundToInt()}%", style = MaterialTheme.typography.titleLarge)
                Slider(value = value, onValueChange = { value = it }, valueRange = 0f..200f, steps = 39)
                Text("Above 100% is limited in export to avoid distortion.", style = MaterialTheme.typography.labelSmall, color = ToonColors.TextSecondary)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(value.roundToInt()) }) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
