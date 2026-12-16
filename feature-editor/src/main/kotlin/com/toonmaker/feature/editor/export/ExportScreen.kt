package com.toonmaker.feature.editor.export

import android.content.Intent
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.timeline.render.ExportResolution
import com.toonmaker.core.timeline.render.ExportSettings
import com.toonmaker.core.ui.components.GradientButton
import com.toonmaker.core.ui.components.PremiumBadge
import com.toonmaker.core.ui.components.ToonCard
import com.toonmaker.core.ui.theme.ToonColors

/** Export settings, progress, cancel, output location and share. No ads on this screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportRoute(onBack: () -> Unit, viewModel: ExportViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    Scaffold(
        containerColor = ToonColors.Night,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = ToonColors.Night),
                navigationIcon = { IconButton(onClick = { viewModel.cancel(); onBack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
                title = { Text("Export video") },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(state.projectName, style = MaterialTheme.typography.titleLarge)
            Text("Length ${TimeUs.format(state.durationUs)} · MP4 (H.264 video, AAC audio)", color = ToonColors.TextSecondary)

            val running = state.phase is ExportPhase.Running
            ToonCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Resolution", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportResolution.entries.forEach { res ->
                            val locked = res.premium && !state.isPremium
                            FilterChip(
                                selected = state.settings.resolution == res,
                                onClick = { viewModel.setResolution(res) },
                                enabled = !running && !locked,
                                label = { Text(res.label) },
                                trailingIcon = if (locked) { { PremiumBadge() } } else null,
                            )
                        }
                    }
                    Text("Frame rate", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportSettings.SUPPORTED_FPS.forEach { fps ->
                            FilterChip(
                                selected = state.settings.fps == fps,
                                onClick = { viewModel.setFps(fps) },
                                enabled = !running,
                                label = { Text("$fps fps") },
                            )
                        }
                    }
                    Text(
                        "Estimated size: about ${Formatter.formatShortFileSize(context, state.estimatedBytes)}",
                        color = ToonColors.TextSecondary,
                    )
                }
            }

            if (state.warnings.isNotEmpty() || state.missingFiles > 0) {
                ToonCard(Modifier.fillMaxWidth()) {
                    Column {
                        if (state.missingFiles > 0) Text("• ${state.missingFiles} media file(s) are missing", color = ToonColors.Error)
                        state.warnings.forEach { Text("• $it", color = ToonColors.Gold, style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            }

            when (val phase = state.phase) {
                ExportPhase.Setup -> GradientButton(
                    "Export ${state.settings.resolution.label}",
                    onClick = viewModel::start,
                    icon = Icons.Filled.Movie,
                    enabled = state.durationUs > 0,
                    modifier = Modifier.fillMaxWidth(),
                )
                is ExportPhase.Running -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Exporting… ${phase.percent}%")
                    LinearProgressIndicator(progress = { phase.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    Text("Keep the app open until the export finishes.", color = ToonColors.TextSecondary, style = MaterialTheme.typography.labelMedium)
                    OutlinedButton(onClick = viewModel::cancel) { Text("Cancel") }
                }
                is ExportPhase.Done -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Export complete", style = MaterialTheme.typography.titleMedium, color = ToonColors.Green)
                    Text("Size: ${Formatter.formatShortFileSize(context, phase.sizeBytes)}")
                    Text(
                        if (phase.galleryUri != null) "Saved to Movies/ToonMaker" else "Saved in the app folder: ${phase.file.absolutePath}",
                        color = ToonColors.TextSecondary,
                    )
                    GradientButton(
                        "Share",
                        icon = Icons.Filled.Share,
                        onClick = {
                            context.startActivity(Intent.createChooser(viewModel.shareIntent(phase.file), "Share video"))
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(onClick = viewModel::reset) { Text("Export again") }
                }
                is ExportPhase.Error -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(phase.message, color = ToonColors.Error)
                    OutlinedButton(onClick = viewModel::reset) { Text("Try again") }
                }
            }
        }
    }
}
