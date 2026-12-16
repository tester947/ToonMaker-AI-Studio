package com.toonmaker.feature.editor

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toonmaker.core.common.IdGenerator
import com.toonmaker.core.common.model.MediaAsset
import com.toonmaker.core.common.model.MediaKind
import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.database.ProjectRepository
import com.toonmaker.core.media.importer.ImportResult
import com.toonmaker.core.media.importer.MediaAccessChecker
import com.toonmaker.core.media.importer.MediaImporter
import com.toonmaker.core.media.preview.PreviewPlayer
import com.toonmaker.core.media.preview.PreviewPlayerFactory
import com.toonmaker.core.timeline.edit.EditOutcome
import com.toonmaker.core.timeline.edit.Snapping
import com.toonmaker.core.timeline.edit.TimelineEdit
import com.toonmaker.core.timeline.edit.TimelineHistory
import com.toonmaker.core.timeline.edit.TimelineScale
import com.toonmaker.core.timeline.model.Clip
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.core.timeline.model.TrackType
import com.toonmaker.core.timeline.render.RenderPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject

data class EditorUiState(
    val loading: Boolean = true,
    val projectName: String = "",
    val timeline: Timeline = Timeline.empty(),
    val assets: Map<String, MediaAsset> = emptyMap(),
    val missingAssetIds: Set<String> = emptySet(),
    val selectedClipId: String? = null,
    val playheadUs: Long = 0,
    val isPlaying: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val undoLabel: String? = null,
    val scale: TimelineScale = TimelineScale(),
    val hasClipboard: Boolean = false,
    val importing: Boolean = false,
    val warnings: List<String> = emptyList(),
) {
    val selectedClip: Clip? get() = selectedClipId?.let { timeline.findClip(it)?.clip }
    val selectedTrackType: TrackType? get() = selectedClipId?.let { timeline.findClip(it)?.track?.type }
    val musicVolumePercent: Int get() = timeline.firstTrackOf(TrackType.MUSIC)?.volumePercent ?: 100
}

@HiltViewModel
class EditorViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ProjectRepository,
    private val importer: MediaImporter,
    private val accessChecker: MediaAccessChecker,
    playerFactory: PreviewPlayerFactory,
) : ViewModel() {
    val projectId: String = checkNotNull(savedStateHandle.get<String>(ARG_PROJECT_ID))

    /** Created on the main thread with the view model; released in [onCleared]. */
    val player: PreviewPlayer = playerFactory.create()

    private val history = TimelineHistory(Timeline.empty())
    private val ids = IdGenerator.Random
    private val saveMutex = Mutex()
    private var clipboard: Pair<TrackType, Clip>? = null

    private val _state = MutableStateFlow(EditorUiState())
    val state: StateFlow<EditorUiState> = _state.asStateFlow()

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    init {
        viewModelScope.launch { load() }
        viewModelScope.launch { trackPlayback() }
    }

    private suspend fun load() {
        val project = repository.getProject(projectId)
        if (project == null) {
            _messages.send("This project no longer exists")
            return
        }
        val timeline = repository.loadTimeline(projectId) ?: Timeline.empty().also {
            _messages.send("The saved timeline couldn't be read, starting a new one")
        }
        history.reset(timeline)
        val assets = repository.assets(projectId)
        val missing = accessChecker.missing(assets)
        _state.update {
            it.copy(
                loading = false,
                projectName = project.name,
                assets = assets.associateBy { a -> a.id },
                missingAssetIds = missing,
            )
        }
        if (missing.isNotEmpty()) {
            _messages.send("${missing.size} file(s) can't be found. They were moved, deleted or access was removed.")
        }
        publish(refreshPreview = true)
    }

    private suspend fun trackPlayback() {
        while (true) {
            if (player.isPlaying) {
                player.syncLayers()
                _state.update { it.copy(playheadUs = player.positionUs(), isPlaying = true) }
            } else if (_state.value.isPlaying) {
                _state.update { it.copy(isPlaying = false, playheadUs = player.positionUs()) }
            }
            delay(POLL_MS)
        }
    }

    // ---- editing ----

    fun apply(edit: TimelineEdit) {
        when (val outcome = history.apply(edit)) {
            is EditOutcome.Applied -> {
                publish(refreshPreview = true)
                save()
            }
            is EditOutcome.Rejected -> _messages.trySend(outcome.error.message)
        }
    }

    fun undo() {
        if (history.undo()) {
            publish(refreshPreview = true)
            save()
        }
    }

    fun redo() {
        if (history.redo()) {
            publish(refreshPreview = true)
            save()
        }
    }

    fun select(clipId: String?) = _state.update { it.copy(selectedClipId = clipId) }

    fun splitAtPlayhead() = withSelected { apply(TimelineEdit.SplitClip(it.id, _state.value.playheadUs, ids.newId())) }

    fun trimStartToPlayhead() = withSelected { clip ->
        apply(TimelineEdit.TrimStart(clip.id, clip.sourcePositionAt(_state.value.playheadUs)))
    }

    fun trimEndToPlayhead() = withSelected { clip ->
        apply(TimelineEdit.TrimEnd(clip.id, clip.sourcePositionAt(_state.value.playheadUs)))
    }

    fun deleteSelected() = withSelected {
        apply(TimelineEdit.DeleteClip(it.id))
        select(null)
    }

    fun duplicateSelected() = withSelected { apply(TimelineEdit.DuplicateClip(it.id, ids.newId())) }

    fun copySelected() = withSelected { clip ->
        val type = _state.value.selectedTrackType ?: return@withSelected
        clipboard = type to clip
        _state.update { it.copy(hasClipboard = true) }
        _messages.trySend("Copied")
    }

    fun paste() {
        val (type, clip) = clipboard ?: return
        val track = _state.value.timeline.firstTrackOf(type) ?: return
        apply(TimelineEdit.AddClip(track.id, clip.copy(id = ids.newId(), startUs = _state.value.playheadUs)))
    }

    fun setSelectedVolume(percent: Int) = withSelected { apply(TimelineEdit.SetClipVolume(it.id, percent)) }

    fun setMusicVolume(percent: Int) {
        val track = _state.value.timeline.firstTrackOf(TrackType.MUSIC) ?: return
        apply(TimelineEdit.SetTrackVolume(track.id, percent))
    }

    fun rotateSelected() = withSelected { clip ->
        val t = clip.transform
        apply(TimelineEdit.SetClipTransform(clip.id, t.copy(rotationDegrees = (t.rotationDegrees + 90f) % 360f)))
    }

    fun toggleLock(trackId: String) = trackToggle(trackId) { TimelineEdit.SetTrackLocked(trackId, !it.locked) }
    fun toggleHidden(trackId: String) = trackToggle(trackId) { TimelineEdit.SetTrackHidden(trackId, !it.hidden) }
    fun toggleMuted(trackId: String) = trackToggle(trackId) { TimelineEdit.SetTrackMuted(trackId, !it.muted) }

    /** Called when a clip drag ends; snaps to edges and the playhead. */
    fun moveClip(clipId: String, proposedStartUs: Long) {
        val s = _state.value
        val threshold = s.scale.pxToUs(SNAP_PX)
        val snapped = Snapping.snapClipStart(s.timeline, clipId, proposedStartUs.coerceAtLeast(0), threshold, s.playheadUs)
        apply(TimelineEdit.MoveClip(clipId, snapped))
    }

    fun zoomIn() = _state.update { it.copy(scale = it.scale.zoomIn()) }
    fun zoomOut() = _state.update { it.copy(scale = it.scale.zoomOut()) }

    // ---- import ----

    fun import(uris: List<Uri>, kind: MediaKind) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(importing = true) }
            for (uri in uris) {
                when (val result = importer.import(uri, projectId, kind)) {
                    is ImportResult.Failed -> _messages.send(result.message)
                    is ImportResult.Imported -> addImported(result.asset)
                }
            }
            _state.update { it.copy(importing = false) }
        }
    }

    private suspend fun addImported(asset: MediaAsset) {
        repository.addAsset(asset)
        _state.update { it.copy(assets = it.assets + (asset.id to asset)) }
        val trackType = when (asset.kind) {
            MediaKind.VIDEO -> TrackType.VIDEO
            MediaKind.AUDIO -> TrackType.MUSIC
            MediaKind.IMAGE -> TrackType.IMAGE
        }
        val track = _state.value.timeline.firstTrackOf(trackType) ?: return
        val length = if (asset.kind == MediaKind.IMAGE) IMAGE_DURATION_US else asset.durationUs
        val clip = Clip(
            id = ids.newId(),
            assetId = asset.id,
            startUs = 0,
            sourceStartUs = 0,
            sourceEndUs = length,
            sourceMaxUs = if (asset.kind == MediaKind.IMAGE) null else asset.durationUs,
            text = asset.displayName,
        )
        apply(TimelineEdit.AppendClip(track.id, clip))
    }

    // ---- playback ----

    fun togglePlay() {
        if (player.isPlaying) player.pause() else player.play()
        _state.update { it.copy(isPlaying = !it.isPlaying) }
    }

    fun seekTo(us: Long) {
        val clamped = us.coerceIn(0, _state.value.timeline.durationUs)
        player.seekTo(clamped)
        _state.update { it.copy(playheadUs = clamped) }
    }

    fun stepFrame(forward: Boolean) {
        player.pause()
        val frame = TimeUs.frameDuration(_state.value.timeline.fps)
        seekTo(_state.value.playheadUs + if (forward) frame else -frame)
    }

    // ---- saving ----

    fun saveNow() {
        save()
        _messages.trySend("Saved")
    }

    private fun save() {
        val snapshot = history.current
        viewModelScope.launch { saveMutex.withLock { repository.saveTimeline(projectId, snapshot) } }
    }

    private fun publish(refreshPreview: Boolean) {
        val timeline = history.current
        val plan = RenderPlanner.plan(timeline)
        _state.update {
            it.copy(
                timeline = timeline,
                canUndo = history.canUndo,
                canRedo = history.canRedo,
                undoLabel = history.undoLabel,
                warnings = plan.warnings,
                selectedClipId = it.selectedClipId?.takeIf { id -> timeline.findClip(id) != null },
            )
        }
        if (refreshPreview) {
            val s = _state.value
            val uris = s.assets.values
                .filter { it.id !in s.missingAssetIds }
                .associate { it.id to Uri.parse(it.uri) }
            player.setPlan(plan, uris)
        }
    }

    private inline fun withSelected(block: (Clip) -> Unit) {
        val clip = _state.value.selectedClip
        if (clip == null) _messages.trySend("Select a clip first") else block(clip)
    }

    private inline fun trackToggle(trackId: String, edit: (com.toonmaker.core.timeline.model.Track) -> TimelineEdit) {
        val track = _state.value.timeline.track(trackId) ?: return
        apply(edit(track))
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }

    companion object {
        const val ARG_PROJECT_ID = "projectId"
        private const val POLL_MS = 100L
        private const val SNAP_PX = 12f
        private const val IMAGE_DURATION_US = 3_000_000L
    }
}
