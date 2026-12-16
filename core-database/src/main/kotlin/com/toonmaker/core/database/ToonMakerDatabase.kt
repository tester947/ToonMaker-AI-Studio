package com.toonmaker.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.toonmaker.core.database.dao.ProjectDao
import com.toonmaker.core.database.entity.MediaAssetEntity
import com.toonmaker.core.database.entity.ProjectEntity

@Database(
    entities = [ProjectEntity::class, MediaAssetEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class ToonMakerDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
}
