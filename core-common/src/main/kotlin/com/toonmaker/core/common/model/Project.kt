package com.toonmaker.core.common.model

enum class ProjectStatus { DRAFT, COMPLETED }

data class Project(
    val id: String,
    val name: String,
    val status: ProjectStatus,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val durationUs: Long,
    /** Serialized timeline document (see core-timeline `TimelineJson`). */
    val timelineJson: String,
)
