package com.toonmaker.feature.speech.di

import com.toonmaker.core.ai.engine.ModelSlot
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ModelSlotModule {
    /** One slot for the whole app: only one AI model is loaded at a time. */
    @Provides
    @Singleton
    fun modelSlot(): ModelSlot = ModelSlot()
}
