package com.toonmaker.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.toonmaker.core.database.entity.MediaAssetEntity
import com.toonmaker.core.database.entity.ProjectEntity
import kotlinx.coroutines.flow.Flow

@Dao
abstract class ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtMs DESC")
    abstract fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :id")
    abstract fun observe(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    abstract suspend fun get(id: String): ProjectEntity?

    @Query("SELECT COUNT(*) FROM projects")
    abstract suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    abstract suspend fun insert(project: ProjectEntity)

    @Query("UPDATE projects SET name = :name, updatedAtMs = :now WHERE id = :id")
    abstract suspend fun rename(id: String, name: String, now: Long)

    @Query("UPDATE projects SET status = :status, updatedAtMs = :now WHERE id = :id")
    abstract suspend fun setStatus(id: String, status: String, now: Long)

    @Query("UPDATE projects SET timelineJson = :json, durationUs = :durationUs, updatedAtMs = :now WHERE id = :id")
    abstract suspend fun saveTimeline(id: String, json: String, durationUs: Long, now: Long)

    @Query("DELETE FROM projects WHERE id = :id")
    abstract suspend fun delete(id: String)

    @Query("SELECT * FROM media_assets WHERE projectId = :projectId ORDER BY importedAtMs")
    abstract fun observeAssets(projectId: String): Flow<List<MediaAssetEntity>>

    @Query("SELECT * FROM media_assets WHERE projectId = :projectId ORDER BY importedAtMs")
    abstract suspend fun assets(projectId: String): List<MediaAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    abstract suspend fun insertAssets(assets: List<MediaAssetEntity>)

    @Transaction
    open suspend fun insertWithAssets(project: ProjectEntity, assets: List<MediaAssetEntity>) {
        insert(project)
        insertAssets(assets)
    }
}
