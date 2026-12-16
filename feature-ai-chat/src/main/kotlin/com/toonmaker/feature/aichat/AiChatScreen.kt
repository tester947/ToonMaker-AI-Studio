package com.toonmaker.feature.aichat

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.toonmaker.core.ui.theme.ToonColors

@Composable
fun AiChatRoute(onOpenEditor: (String) -> Unit, viewModel: AiChatViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var input by rememberSaveable { mutableStateOf("") }
    var projectMenu by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.items.size) { if (state.items.isNotEmpty()) listState.animateScrollToItem(state.items.size - 1) }

    Column(Modifier.fillMaxSize().background(ToonColors.Night)) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 12.dp, 16.dp, 0.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("AI Studio", style = MaterialTheme.typography.headlineSmall)
                Text(
                    if (state.usesLocalModel) "On-device model" else "Offline commands (download a model in Profile for more)",
                    style = MaterialTheme.typography.labelSmall,
                    color = ToonColors.TextSecondary,
                )
            }
            if (state.canUndoAi) {
                TextButton(onClick = viewModel::undoAiChanges) {
                    Icon(Icons.AutoMirrored.Filled.Undo, null)
                    Text("Undo AI")
                }
            }
        }
        Box(Modifier.padding(horizontal = 16.dp)) {
            val current = projects.firstOrNull { it.id == state.projectId }
            OutlinedButton(onClick = { projectMenu = true }) {
                Text(current?.let { "Project: ${it.name}" } ?: "Choose a project")
            }
            DropdownMenu(expanded = projectMenu, onDismissRequest = { projectMenu = false }) {
                if (projects.isEmpty()) DropdownMenuItem(text = { Text("No projects yet") }, onClick = { projectMenu = false })
                projects.forEach { p ->
                    DropdownMenuItem(text = { Text(p.name) }, onClick = { viewModel.selectProject(p.id); projectMenu = false })
                }
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.items, key = { it.id }) { item ->
                when (item) {
                    is ChatItem.User -> Bubble(item.text, mine = true)
                    is ChatItem.Assistant -> Bubble(item.text, mine = false)
                    is ChatItem.Plan -> PlanCard(
                        item,
                        onApply = { viewModel.apply(item.id) },
                        onDiscard = { viewModel.discard(item.id) },
                        onOpenEditor = { state.projectId?.let(onOpenEditor) },
                    )
                }
            }
        }
        if (state.thinking) LinearProgressIndicator(Modifier.fillMaxWidth())

        // Character selector: inserts a library character into the request.
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            viewModel.characters.take(12).forEach { c ->
                AssistChip(onClick = { input = (input.trimEnd() + " the ${c.displayName.lowercase()}").trimStart() }, label = { Text("${c.emoji} ${c.displayName}") })
            }
        }
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { viewModel.onAttach("images") }) { Icon(Icons.Filled.Image, "Attach image") }
            IconButton(onClick = { viewModel.onAttach("audio") }) { Icon(Icons.Filled.AudioFile, "Attach audio") }
            IconButton(onClick = { viewModel.onAttach("video") }) { Icon(Icons.Filled.VideoFile, "Attach video") }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("Describe or speak your idea…") },
                modifier = Modifier.weight(1f),
                maxLines = 4,
            )
            IconButton(onClick = viewModel::onMicrophone) { Icon(Icons.Filled.Mic, "Voice prompt") }
            if (state.thinking) {
                IconButton(onClick = viewModel::stop) { Icon(Icons.Filled.Stop, "Stop") }
            } else {
                IconButton(onClick = { viewModel.send(input); input = "" }) { Icon(Icons.AutoMirrored.Filled.Send, "Send") }
            }
        }
    }
}

@Composable
private fun Bubble(text: String, mine: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Text(
            text,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (mine) ToonColors.Violet else ToonColors.SurfaceHigh)
                .padding(12.dp),
        )
    }
}

@Composable
private fun PlanCard(plan: ChatItem.Plan, onApply: () -> Unit, onDiscard: () -> Unit, onOpenEditor: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ToonColors.Surface).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Plan: ${plan.summary}", style = MaterialTheme.typography.titleMedium)
        plan.steps.forEach { step ->
            Text("• ${step.description}${if (step.major) "  (review)" else ""}", style = MaterialTheme.typography.bodyMedium)
        }
        when (plan.status) {
            PlanStatus.PENDING -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onApply) { Text("Apply") }
                OutlinedButton(onClick = onDiscard) { Text("Discard") }
            }
            PlanStatus.APPLIED -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Applied ✓", color = ToonColors.Green, modifier = Modifier.weight(1f))
                TextButton(onClick = onOpenEditor) { Text("Open editor") }
            }
            PlanStatus.DISCARDED -> Text("Discarded", color = ToonColors.TextSecondary)
            PlanStatus.UNDONE -> Text("Undone", color = ToonColors.TextSecondary)
        }
    }
}
