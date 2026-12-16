package com.toonmaker.feature.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.toonmaker.core.common.model.Project
import com.toonmaker.core.common.model.ProjectStatus
import com.toonmaker.core.common.time.TimeUs
import com.toonmaker.core.ui.components.EmptyState
import com.toonmaker.core.ui.components.ToonCard
import com.toonmaker.core.ui.theme.ToonColors
import java.text.DateFormat
import java.util.Date

@Composable
fun ProjectsRoute(onOpenProject: (String) -> Unit, viewModel: ProjectsViewModel = hiltViewModel()) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Project?>(null) }
    var deleting by remember { mutableStateOf<Project?>(null) }
    var sortMenu by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(ToonColors.Night).padding(horizontal = 16.dp)) {
        Text("Projects", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query.search,
                onValueChange = viewModel::setSearch,
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Search projects") },
                singleLine = true,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            )
            Box {
                IconButton(onClick = { sortMenu = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort") }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    ProjectSort.entries.forEach { sort ->
                        DropdownMenuItem(
                            text = { Text(if (sort == query.sort) "✓ ${sort.label}" else sort.label) },
                            onClick = { viewModel.setSort(sort); sortMenu = false },
                        )
                    }
                }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProjectFilter.entries.forEach { f ->
                FilterChip(selected = query.filter == f, onClick = { viewModel.setFilter(f) }, label = { Text(f.label) })
            }
        }
        if (projects.isEmpty()) {
            EmptyState("No projects yet", "Create one from Home with New Project.", icon = Icons.Filled.FolderOpen)
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
            items(projects, key = { it.id }) { project ->
                ProjectRow(
                    project = project,
                    onOpen = { onOpenProject(project.id) },
                    onRename = { renaming = project },
                    onDuplicate = { viewModel.duplicate(project.id) },
                    onDelete = { deleting = project },
                )
            }
        }
    }

    renaming?.let { project ->
        var name by remember(project.id) { mutableStateOf(project.name) }
        AlertDialog(
            onDismissRequest = { renaming = null },
            title = { Text("Rename project") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
            confirmButton = { TextButton(onClick = { viewModel.rename(project.id, name); renaming = null }) { Text("Rename") } },
            dismissButton = { TextButton(onClick = { renaming = null }) { Text("Cancel") } },
        )
    }
    deleting?.let { project ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete \"${project.name}\"?") },
            text = { Text("The project and its edits are removed. Your original videos and music are not deleted.") },
            confirmButton = { TextButton(onClick = { viewModel.delete(project.id); deleting = null }) { Text("Delete", color = ToonColors.Error) } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ProjectRow(project: Project, onOpen: () -> Unit, onRename: () -> Unit, onDuplicate: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    ToonCard(Modifier.fillMaxWidth(), onClick = onOpen) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(project.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val edited = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(project.updatedAtMs))
                val status = if (project.status == ProjectStatus.COMPLETED) "Completed" else "Draft"
                Text("$status · ${TimeUs.format(project.durationUs)} · $edited", style = MaterialTheme.typography.labelMedium, color = ToonColors.TextSecondary)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                    DropdownMenuItem(text = { Text("Duplicate") }, onClick = { menu = false; onDuplicate() })
                    DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
                }
            }
        }
    }
}
