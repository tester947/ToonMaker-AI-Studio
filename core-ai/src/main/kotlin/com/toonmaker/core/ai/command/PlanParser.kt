package com.toonmaker.core.ai.command

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

sealed interface ParseResult {
    data class Success(val plan: AiPlan) : ParseResult
    data class Failure(val reason: String) : ParseResult
}

/** Strictly decodes model output into an [AiPlan]. Unknown commands fail the whole plan. */
object PlanParser {
    private val json = Json {
        classDiscriminator = "op"
        ignoreUnknownKeys = true
        isLenient = false
    }

    fun parse(modelOutput: String): ParseResult {
        val start = modelOutput.indexOf('{')
        val end = modelOutput.lastIndexOf('}')
        if (start < 0 || end <= start) return ParseResult.Failure("The assistant did not return a plan")
        val body = modelOutput.substring(start, end + 1)
        return try {
            ParseResult.Success(json.decodeFromString(AiPlan.serializer(), body))
        } catch (e: SerializationException) {
            ParseResult.Failure("The assistant's plan used an unknown or malformed command")
        } catch (e: IllegalArgumentException) {
            ParseResult.Failure("The assistant's plan used an unknown or malformed command")
        }
    }

    fun encode(plan: AiPlan): String = json.encodeToString(AiPlan.serializer(), plan)
}
