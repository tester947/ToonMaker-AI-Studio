package com.toonmaker.core.database.di

import android.content.Context
import androidx.room.Room
import com.toonmaker.core.database.ProjectRepository
import com.toonmaker.core.database.RoomProjectRepository
import com.toonmaker.core.database.ToonMakerDatabase
import com.toonmaker.core.database.dao.ProjectDao
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): ToonMakerDatabase =
        Room.databaseBuilder(context, ToonMakerDatabase::class.java, "toonmaker.db").build()

    @Provides
    fun projectDao(db: ToonMakerDatabase): ProjectDao = db.projectDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    abstract fun projectRepository(impl: RoomProjectRepository): ProjectRepository
}
