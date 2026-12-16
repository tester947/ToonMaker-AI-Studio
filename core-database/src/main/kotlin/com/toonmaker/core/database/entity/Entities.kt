package com.toonmaker.core.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects", indices = [Index("updatedAtMs")])
data class ProjectEntity(
    @PrimaryKey val id: String,
    val name: String,
    val status: String,
    val createdAtMs: Long,
    val updatedAtMs: Long,
    val durationUs: Long,
    val timelineJson: String,
)

/**
 * A user-selected file referenced by a project. Asset ids are unique within a project, so a
 * duplicated project can keep the same ids its timeline refers to.
 */
@Entity(
    tableName = "media_assets",
    primaryKeys = ["projectId", "id"],
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId")],
)
data class MediaAssetEntity(
    val id: String,
    val projectId: String,
    val uri: String,
    val kind: String,
    val displayName: String,
    val mimeType: String?,
    val durationUs: Long,
    val width: Int,
    val height: Int,
    val sizeBytes: Long,
    val hasAudio: Boolean,
    val importedAtMs: Long,
)
