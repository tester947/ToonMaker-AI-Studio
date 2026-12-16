package com.toonmaker.feature.billing.di

import com.toonmaker.core.common.premium.Entitlements
import com.toonmaker.feature.billing.BillingRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
abstract class BillingModule {
    @Binds
    abstract fun entitlements(impl: BillingRepository): Entitlements
}
