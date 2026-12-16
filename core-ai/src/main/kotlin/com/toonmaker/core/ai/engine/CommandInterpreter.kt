package com.toonmaker.core.ai.engine

import com.toonmaker.core.ai.command.AiPlan
import com.toonmaker.core.ai.command.CommandRegistry
import com.toonmaker.core.ai.command.ParseResult
import com.toonmaker.core.ai.command.PlanParser
import com.toonmaker.core.timeline.model.Timeline

sealed interface InterpretResult {
    data class Plan(val plan: AiPlan) : InterpretResult
    data class NotUnderstood(val message: String) : InterpretResult
}

/** Turns a user's request into a structured plan. Never executes anything itself. */
interface CommandInterpreter {
    suspend fun interpret(request: String, timeline: Timeline): InterpretResult
}

/** Uses the local language model with the command registry as its instructions. */
class LlmCommandInterpreter(
    private val model: LanguageModel,
    private val slot: ModelSlot,
) : CommandInterpreter {
    override suspend fun interpret(request: String, timeline: Timeline): InterpretResult {
        val system = CommandRegistry.systemPrompt(ProjectContext.describe(timeline))
        val output = slot.use(model) { it.complete(system, request) }
        return when (val parsed = PlanParser.parse(output)) {
            is ParseResult.Success -> InterpretResult.Plan(parsed.plan)
            is ParseResult.Failure -> InterpretResult.NotUnderstood(parsed.reason)
        }
    }
}

/** Tries the model first when one is available, otherwise the offline rules. */
class FallbackCommandInterpreter(
    private val primary: CommandInterpreter?,
    private val fallback: CommandInterpreter = RuleBasedInterpreter(),
) : CommandInterpreter {
    override suspend fun interpret(request: String, timeline: Timeline): InterpretResult {
        val first = primary?.interpret(request, timeline)
        return if (first is InterpretResult.Plan) first else fallback.interpret(request, timeline)
    }
}
