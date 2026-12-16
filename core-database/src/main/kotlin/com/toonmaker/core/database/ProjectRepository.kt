package com.toonmaker.core.database

import com.toonmaker.core.common.IdGenerator
import com.toonmaker.core.common.model.MediaAsset
import com.toonmaker.core.common.model.MediaKind
import com.toonmaker.core.common.model.Project
import com.toonmaker.core.common.model.ProjectStatus
import com.toonmaker.core.database.dao.ProjectDao
import com.toonmaker.core.database.entity.MediaAssetEntity
import com.toonmaker.core.database.entity.ProjectEntity
import com.toonmaker.core.timeline.io.TimelineJson
import com.toonmaker.core.timeline.model.Timeline
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

interface ProjectRepository {
    fun observeProjects(): Flow<List<Project>>
    fun observeProject(id: String): Flow<Project?>
    suspend fun getProject(id: String): Project?
    suspend fun createProject(name: String): Project
    suspend fun rename(id: String, name: String)
    suspend fun duplicate(id: String): Project?
    suspend fun delete(id: String)
    suspend fun setStatus(id: String, status: ProjectStatus)
    suspend fun saveTimeline(id: String, timeline: Timeline)
    suspend fun loadTimeline(id: String): Timeline?

    fun observeAssets(projectId: String): Flow<List<MediaAsset>>
    suspend fun assets(projectId: String): List<MediaAsset>
    suspend fun addAsset(asset: MediaAsset)
    suspend fun projectCount(): Int
}

@Singleton
class RoomProjectRepository @Inject constructor(
    private val dao: ProjectDao,
) : ProjectRepository {
    private val ids = IdGenerator.Random
    private fun now() = System.currentTimeMillis()

    override fun observeProjects(): Flow<List<Project>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override fun observeProject(id: String): Flow<Project?> = dao.observe(id).map { it?.toModel() }

    override suspend fun getProject(id: String): Project? = dao.get(id)?.toModel()

    override suspend fun createProject(name: String): Project {
        val time = now()
        val entity = ProjectEntity(
            id = ids.newId(),
            name = name.ifBlank { "Untitled project" },
            status = ProjectStatus.DRAFT.name,
            createdAtMs = time,
            updatedAtMs = time,
            durationUs = 0,
            timelineJson = TimelineJson.encode(Timeline.empty()),
        )
        dao.insert(entity)
        return entity.toModel()
    }

    override suspend fun rename(id: String, name: String) = dao.rename(id, name.trim().ifEmpty { "Untitled project" }, now())

    override suspend fun duplicate(id: String): Project? {
        val source = dao.get(id) ?: return null
        val time = now()
        val copy = source.copy(id = ids.newId(), name = "${source.name} (copy)", createdAtMs = time, updatedAtMs = time, status = ProjectStatus.DRAFT.name)
        dao.insertWithAssets(copy, dao.assets(id).map { it.copy(projectId = copy.id) })
        return copy.toModel()
    }

    override suspend fun delete(id: String) = dao.delete(id)

    override suspend fun setStatus(id: String, status: ProjectStatus) = dao.setStatus(id, status.name, now())

    override suspend fun saveTimeline(id: String, timeline: Timeline) =
        dao.saveTimeline(id, TimelineJson.encode(timeline), timeline.durationUs, now())

    override suspend fun loadTimeline(id: String): Timeline? =
        dao.get(id)?.let { TimelineJson.decodeOrNull(it.timelineJson) }

    override fun observeAssets(projectId: String): Flow<List<MediaAsset>> =
        dao.observeAssets(projectId).map { list -> list.map { it.toModel() } }

    override suspend fun assets(projectId: String): List<MediaAsset> = dao.assets(projectId).map { it.toModel() }

    override suspend fun addAsset(asset: MediaAsset) = dao.insertAssets(listOf(asset.toEntity()))

    override suspend fun projectCount(): Int = dao.count()
}

private fun ProjectEntity.toModel() = Project(
    id = id,
    name = name,
    status = runCatching { ProjectStatus.valueOf(status) }.getOrDefault(ProjectStatus.DRAFT),
    createdAtMs = createdAtMs,
    updatedAtMs = updatedAtMs,
    durationUs = durationUs,
    timelineJson = timelineJson,
)

private fun MediaAssetEntity.toModel() = MediaAsset(
    id = id,
    projectId = projectId,
    uri = uri,
    kind = runCatching { MediaKind.valueOf(kind) }.getOrDefault(MediaKind.VIDEO),
    displayName = displayName,
    mimeType = mimeType,
    durationUs = durationUs,
    width = width,
    height = height,
    sizeBytes = sizeBytes,
    hasAudio = hasAudio,
    importedAtMs = importedAtMs,
)

private fun MediaAsset.toEntity() = MediaAssetEntity(
    id = id,
    projectId = projectId,
    uri = uri,
    kind = kind.name,
    displayName = displayName,
    mimeType = mimeType,
    durationUs = durationUs,
    width = width,
    height = height,
    sizeBytes = sizeBytes,
    hasAudio = hasAudio,
    importedAtMs = importedAtMs,
)
