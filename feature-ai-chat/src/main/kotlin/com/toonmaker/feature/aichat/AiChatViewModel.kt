package com.toonmaker.feature.aichat

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toonmaker.core.ai.command.PlanCompiler
import com.toonmaker.core.ai.command.PlanStep
import com.toonmaker.core.ai.command.PreparedPlan
import com.toonmaker.core.ai.engine.InterpretResult
import com.toonmaker.core.animation.catalog.StarterCatalog
import com.toonmaker.core.common.model.Project
import com.toonmaker.core.database.ProjectRepository
import com.toonmaker.core.timeline.edit.EditOutcome
import com.toonmaker.core.timeline.edit.TimelineReducer
import com.toonmaker.core.timeline.model.Timeline
import com.toonmaker.feature.aichat.engine.AssistantInterpreterProvider
import com.toonmaker.feature.speech.SpeechService
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

sealed interface ChatItem {
    val id: Long

    data class User(override val id: Long, val text: String) : ChatItem
    data class Assistant(override val id: Long, val text: String) : ChatItem

    /** A plan waiting for the user to apply or discard it. */
    data class Plan(
        override val id: Long,
        val summary: String,
        val steps: List<PlanStep>,
        val status: PlanStatus,
    ) : ChatItem
}

enum class PlanStatus { PENDING, APPLIED, DISCARDED, UNDONE }

data class AiChatUiState(
    val projectId: String? = null,
    val items: List<ChatItem> = emptyList(),
    val thinking: Boolean = false,
    val canUndoAi: Boolean = false,
    val usesLocalModel: Boolean = false,
)

/**
 * AI execution pipeline: request → structured plan → validation and dry-run → user review
 * (for major changes) → apply as one undoable edit. Nothing the assistant says is executed
 * except validated timeline edits.
 */
@HiltViewModel
class AiChatViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: ProjectRepository,
    private val interpreters: AssistantInterpreterProvider,
    private val speech: SpeechService,
) : ViewModel() {
    private val compiler = PlanCompiler(StarterCatalog)
    private var nextId = 1L
    private var generation: Job? = null
    private val pending = mutableMapOf<Long, Pair<String, PreparedPlan.Ready>>()

    /** Timeline before the last applied AI change, for "Undo AI changes". */
    private var undoSnapshot: Pair<String, Timeline>? = null

    private val _state = MutableStateFlow(
        AiChatUiState(
            projectId = savedStateHandle.get<String>("projectId"),
            usesLocalModel = interpreters.usesLocalModel,
            items = listOf(
                ChatItem.Assistant(
                    0,
                    "Tell me what to change in your project. For example: \"Reduce background music to 30%\", " +
                        "\"Move the second video clip to the beginning\" or \"Make the tomato dance\".",
                ),
            ),
        ),
    )
    val state: StateFlow<AiChatUiState> = _state.asStateFlow()

    val projects: StateFlow<List<Project>> = repository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val characters = StarterCatalog.characters

    fun selectProject(id: String) = _state.update { it.copy(projectId = id) }

    fun send(text: String) {
        val request = text.trim()
        if (request.isEmpty() || _state.value.thinking) return
        add(ChatItem.User(nextId++, request))
        val projectId = _state.value.projectId
        if (projectId == null) {
            reply("Choose a project first, using the project selector above.")
            return
        }
        _state.update { it.copy(thinking = true) }
        generation = viewModelScope.launch {
            try {
                val timeline = repository.loadTimeline(projectId) ?: return@launch reply("I couldn't open that project.")
                when (val result = interpreters.get().interpret(request, timeline)) {
                    is InterpretResult.NotUnderstood -> reply(result.message)
                    is InterpretResult.Plan -> when (val prepared = compiler.prepare(result.plan, timeline)) {
                        is PreparedPlan.Invalid -> reply("I can't do that: " + prepared.problems.joinToString("; "))
                        is PreparedPlan.Ready -> {
                            val id = nextId++
                            pending[id] = projectId to prepared
                            add(ChatItem.Plan(id, prepared.summary, prepared.steps, PlanStatus.PENDING))
                            // Small, safe changes apply straight away; major ones wait for review.
                            if (!prepared.requiresReview) apply(id)
                        }
                    }
                }
            } finally {
                _state.update { it.copy(thinking = false) }
            }
        }
    }

    fun stop() {
        generation?.cancel()
        _state.update { it.copy(thinking = false) }
        reply("Stopped.")
    }

    fun apply(planId: Long) {
        val (projectId, plan) = pending.remove(planId) ?: return
        viewModelScope.launch {
            // Re-validate against the latest saved timeline in case it changed meanwhile.
            val current = repository.loadTimeline(projectId) ?: return@launch
            when (val outcome = TimelineReducer.apply(current, plan.edit)) {
                is EditOutcome.Applied -> {
                    repository.saveTimeline(projectId, outcome.timeline)
                    undoSnapshot = projectId to current
                    setPlanStatus(planId, PlanStatus.APPLIED)
                    _state.update { it.copy(canUndoAi = true) }
                }
                is EditOutcome.Rejected -> {
                    setPlanStatus(planId, PlanStatus.DISCARDED)
                    reply("The project changed and this plan no longer fits: ${outcome.error.message}")
                }
            }
        }
    }

    fun discard(planId: Long) {
        pending.remove(planId)
        setPlanStatus(planId, PlanStatus.DISCARDED)
    }

    fun undoAiChanges() {
        val (projectId, previous) = undoSnapshot ?: return
        viewModelScope.launch {
            repository.saveTimeline(projectId, previous)
            undoSnapshot = null
            _state.update { s ->
                s.copy(
                    canUndoAi = false,
                    items = s.items.map { if (it is ChatItem.Plan && it.status == PlanStatus.APPLIED) it.copy(status = PlanStatus.UNDONE) else it },
                )
            }
            reply("Undone. The project is back to how it was before my last change.")
        }
    }

    fun onMicrophone() {
        if (!speech.isAvailable) reply(speech.unavailableReason())
    }

    fun onAttach(kind: String) = reply("Attaching $kind to the assistant is coming in a later update. Import media in the editor for now.")

    private fun add(item: ChatItem) = _state.update { it.copy(items = it.items + item) }

    private fun reply(text: String) = add(ChatItem.Assistant(nextId++, text))

    private fun setPlanStatus(id: Long, status: PlanStatus) = _state.update { s ->
        s.copy(items = s.items.map { if (it is ChatItem.Plan && it.id == id) it.copy(status = status) else it })
    }
}
