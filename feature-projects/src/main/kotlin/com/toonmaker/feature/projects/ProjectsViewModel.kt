package com.toonmaker.feature.projects

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toonmaker.core.common.model.Project
import com.toonmaker.core.common.model.ProjectStatus
import com.toonmaker.core.database.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class ProjectFilter(val label: String) { ALL("All"), DRAFTS("Drafts"), COMPLETED("Completed"), RECENT("Recently edited") }
enum class ProjectSort(val label: String) { RECENT("Last edited"), NAME("Name"), CREATED("Created") }

data class ProjectsQuery(val filter: ProjectFilter = ProjectFilter.ALL, val sort: ProjectSort = ProjectSort.RECENT, val search: String = "")

@HiltViewModel
class ProjectsViewModel @Inject constructor(private val repository: ProjectRepository) : ViewModel() {
    private val _query = MutableStateFlow(ProjectsQuery())
    val query: StateFlow<ProjectsQuery> = _query

    val projects: StateFlow<List<Project>> = combine(repository.observeProjects(), _query) { list, q ->
        val weekAgo = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        list.asSequence()
            .filter {
                when (q.filter) {
                    ProjectFilter.ALL -> true
                    ProjectFilter.DRAFTS -> it.status == ProjectStatus.DRAFT
                    ProjectFilter.COMPLETED -> it.status == ProjectStatus.COMPLETED
                    ProjectFilter.RECENT -> it.updatedAtMs >= weekAgo
                }
            }
            .filter { q.search.isBlank() || it.name.contains(q.search.trim(), ignoreCase = true) }
            .sortedWith(
                when (q.sort) {
                    ProjectSort.RECENT -> compareByDescending { it.updatedAtMs }
                    ProjectSort.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
                    ProjectSort.CREATED -> compareByDescending { it.createdAtMs }
                },
            )
            .toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setFilter(filter: ProjectFilter) = _query.update { it.copy(filter = filter) }
    fun setSort(sort: ProjectSort) = _query.update { it.copy(sort = sort) }
    fun setSearch(text: String) = _query.update { it.copy(search = text) }

    fun rename(id: String, name: String) = viewModelScope.launch { repository.rename(id, name) }
    fun duplicate(id: String) = viewModelScope.launch { repository.duplicate(id) }

    /** Deletes the project record only. The user's original media files are not touched. */
    fun delete(id: String) = viewModelScope.launch { repository.delete(id) }
}
