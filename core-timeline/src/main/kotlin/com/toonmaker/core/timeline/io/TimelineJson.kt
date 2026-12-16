package com.toonmaker.core.timeline.io

import com.toonmaker.core.timeline.model.Timeline
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The saved form of a project's timeline. Versioned so it can be migrated later. */
@Serializable
data class TimelineDocument(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val timeline: Timeline,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

object TimelineJson {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun encode(timeline: Timeline): String = json.encodeToString(TimelineDocument.serializer(), TimelineDocument(timeline = timeline))

    /** Decodes a saved timeline, or returns null if the text is not a readable timeline. */
    fun decodeOrNull(text: String): Timeline? = try {
        val doc = json.decodeFromString(TimelineDocument.serializer(), text)
        if (doc.schemaVersion > TimelineDocument.CURRENT_SCHEMA_VERSION) null else doc.timeline
    } catch (e: SerializationException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }
}
