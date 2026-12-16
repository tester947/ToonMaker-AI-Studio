package com.toonmaker.feature.editor.export

import android.content.Intent
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toonmaker.core.common.model.ProjectStatus
import com.toonmaker.core.common.premium.Entitlements
import com.toonmaker.core.database.ProjectRepository
import com.toonmaker.core.media.export.ExportState
import com.toonmaker.core.media.export.VideoExporter
import com.toonmaker.core.media.importer.MediaAccessChecker
import com.toonmaker.core.timeline.render.ExportResolution
import com.toonmaker.core.timeline.render.ExportSettings
import com.toonmaker.core.timeline.render.RenderPlan
import com.toonmaker.core.timeline.render.RenderPlanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

sealed interface ExportPhase {
    data object Setup : ExportPhase
    data class Running(val percent: Int) : ExportPhase
    data class Done(val file: File, val sizeBytes: Long, val galleryUri: Uri?) : ExportPhase
    data class Error(val message: String) : ExportPhase
}

data class ExportUiState(
    val projectName: String = "",
    val settings: ExportSettings = ExportSettings(),
    val durationUs: Long = 0,
    val warnings: List<String> = emptyList(),
    val missingFiles: Int = 0,
    val isPremium: Boolean = false,
    val phase: ExportPhase = ExportPhase.Setup,
) {
    val estimatedBytes: Long get() = settings.estimateBytes(durationUs)
}

@HiltViewModel
class ExportViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ProjectRepository,
    private val exporter: VideoExporter,
    private val accessChecker: MediaAccessChecker,
    private val entitlements: Entitlements,
) : ViewModel() {
    private val projectId: String = checkNotNull(savedStateHandle.get<String>("projectId"))
    private var plan: RenderPlan? = null
    private var uris: Map<String, Uri> = emptyMap()
    private var job: Job? = null

    private val _state = MutableStateFlow(ExportUiState(isPremium = entitlements.isPremium.value))
    val state: StateFlow<ExportUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch { entitlements.isPremium.collect { p -> _state.update { it.copy(isPremium = p) } } }
        viewModelScope.launch {
            val project = repository.getProject(projectId) ?: return@launch
            val timeline = repository.loadTimeline(projectId) ?: return@launch
            val assets = repository.assets(projectId)
            val missing = accessChecker.missing(assets)
            val p = RenderPlanner.plan(timeline)
            plan = p
            uris = assets.filter { it.id !in missing }.associate { it.id to Uri.parse(it.uri) }
            val missingInPlan = p.assetIds.count { it !in uris }
            _state.update {
                it.copy(projectName = project.name, durationUs = p.durationUs, warnings = p.warnings, missingFiles = missingInPlan)
            }
        }
    }

    fun setResolution(resolution: ExportResolution) {
        if (resolution.premium && !_state.value.isPremium) return
        _state.update { it.copy(settings = it.settings.copy(resolution = resolution)) }
    }

    fun setFps(fps: Int) = _state.update { it.copy(settings = it.settings.copy(fps = fps)) }

    fun start() {
        val p = plan ?: return
        if (_state.value.missingFiles > 0) {
            _state.update { it.copy(phase = ExportPhase.Error("Some media files are missing. Re-import them or remove their clips.")) }
            return
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeName = _state.value.projectName.replace(Regex("[^A-Za-z0-9_-]+"), "_").take(40).ifEmpty { "ToonMaker" }
        val fileName = "${safeName}_${_state.value.settings.resolution.label}_$stamp.mp4"
        _state.update { it.copy(phase = ExportPhase.Running(0)) }
        job = viewModelScope.launch {
            exporter.export(p, uris, _state.value.settings, fileName).collect { event ->
                when (event) {
                    is ExportState.Progress -> _state.update { it.copy(phase = ExportPhase.Running(event.percent)) }
                    is ExportState.Failed -> _state.update { it.copy(phase = ExportPhase.Error(event.message)) }
                    is ExportState.Completed -> {
                        repository.setStatus(projectId, ProjectStatus.COMPLETED)
                        val galleryUri = exporter.saveToGallery(event.file)
                        _state.update { it.copy(phase = ExportPhase.Done(event.file, event.sizeBytes, galleryUri)) }
                    }
                }
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _state.update { it.copy(phase = ExportPhase.Setup) }
    }

    fun reset() = _state.update { it.copy(phase = ExportPhase.Setup) }

    fun shareIntent(file: File): Intent = exporter.shareIntent(file)
}
