package com.toonmaker.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toonmaker.core.common.model.Project
import com.toonmaker.core.common.premium.Entitlements
import com.toonmaker.core.common.premium.FreePlanLimits
import com.toonmaker.core.database.ProjectRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

sealed interface CreateResult {
    data class Created(val projectId: String) : CreateResult
    data class LimitReached(val limit: Int) : CreateResult
}

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val repository: ProjectRepository,
    private val entitlements: Entitlements,
) : ViewModel() {
    val recent: StateFlow<List<Project>> = repository.observeProjects()
        .map { it.take(6) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Creates a project, respecting the free plan's project limit. */
    fun createProject(name: String? = null, onResult: (CreateResult) -> Unit) {
        viewModelScope.launch {
            if (!entitlements.isPremium.value && repository.projectCount() >= FreePlanLimits.MAX_PROJECTS) {
                onResult(CreateResult.LimitReached(FreePlanLimits.MAX_PROJECTS))
                return@launch
            }
            val title = name ?: "Project ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date())}"
            onResult(CreateResult.Created(repository.createProject(title).id))
        }
    }
}
