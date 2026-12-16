package com.toonmaker.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.ui.components.FeatureTile
import com.toonmaker.core.ui.components.GradientButton
import com.toonmaker.core.ui.components.SectionHeader
import com.toonmaker.core.ui.components.ToonCard
import com.toonmaker.core.ui.theme.ToonColors
import com.toonmaker.feature.ads.BannerAdSlot

/**
 * Home: a few clear starting points. Editing tools live in the editor, not here.
 * [onOpenEditor]'s second argument asks the editor to open a picker right away ("video"/"audio").
 */
@Composable
fun HomeRoute(
    onOpenEditor: (projectId: String, autoImport: String?) -> Unit,
    onAiCreate: () -> Unit,
    onAnimate: () -> Unit,
    onTemplates: () -> Unit,
    onMyProjects: () -> Unit,
    onUpgrade: () -> Unit,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val recent by viewModel.recent.collectAsStateWithLifecycle()
    var limitMessage by remember { mutableStateOf<String?>(null) }

    fun create(autoImport: String?) = viewModel.createProject { result ->
        when (result) {
            is CreateResult.Created -> onOpenEditor(result.projectId, autoImport)
            is CreateResult.LimitReached ->
                limitMessage = "The free plan keeps up to ${result.limit} projects. Delete one or go Premium for unlimited projects."
        }
    }

    Column(
        Modifier.fillMaxSize().background(ToonColors.BackgroundGradient).verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Text("ToonMaker", style = MaterialTheme.typography.headlineLarge)
        Text("AI Studio", style = MaterialTheme.typography.headlineSmall, color = ToonColors.VioletLight)
        Text("Video · Animation · AI", color = ToonColors.TextSecondary)
        Spacer(Modifier.height(20.dp))
        GradientButton("New Project", onClick = { create(null) }, icon = Icons.Filled.Add, modifier = Modifier.fillMaxWidth(0.8f))
        limitMessage?.let {
            ToonCard(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Column {
                    Text(it, color = ToonColors.Gold)
                    TextButton(onClick = onUpgrade) { Text("See Premium") }
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        val tiles = listOf(
            Triple("AI Create", Icons.Filled.AutoAwesome) { onAiCreate() },
            Triple("Edit Video", Icons.Filled.Movie) { create(null) },
            Triple("Animate", Icons.Filled.DirectionsRun) { onAnimate() },
            Triple("Import Video", Icons.Filled.VideoFile) { create("video") },
            Triple("Import Audio", Icons.Filled.AudioFile) { create("audio") },
            Triple("Templates", Icons.Filled.Dashboard) { onTemplates() },
        )
        tiles.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (label, icon, action) ->
                    FeatureTile(label, icon, onClick = action, modifier = Modifier.weight(1f))
                }
            }
        }

        SectionHeader("Recent projects", Modifier.padding(top = 12.dp)) {
            TextButton(onClick = onMyProjects) { Text("My Projects") }
        }
        if (recent.isEmpty()) {
            Text("Your projects will appear here.", color = ToonColors.TextSecondary, modifier = Modifier.fillMaxWidth())
        }
        recent.forEach { project ->
            ToonCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), onClick = { onOpenEditor(project.id, null) }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Filled.Folder, null, tint = ToonColors.VioletLight)
                    Column(Modifier.padding(start = 12.dp).weight(1f)) {
                        Text(project.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(TimeUs.format(project.durationUs), style = MaterialTheme.typography.labelMedium, color = ToonColors.TextSecondary)
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        BannerAdSlot()
    }
}
