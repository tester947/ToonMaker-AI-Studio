package com.toonmaker.feature.profile

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.toonmaker.core.common.model.ModelCatalog
import com.toonmaker.core.common.model.ModelInfo
import com.toonmaker.core.media.storage.ModelStore
import com.toonmaker.core.media.storage.StorageLayout
import com.toonmaker.core.media.storage.StorageUsage
import com.toonmaker.feature.ads.AdsController
import com.toonmaker.feature.billing.BillingRepository
import com.toonmaker.feature.billing.MonthlyOffer
import com.toonmaker.feature.billing.PurchaseOutcome
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class ModelRow(val info: ModelInfo, val installed: Boolean)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val billing: BillingRepository,
    private val ads: AdsController,
    private val storage: StorageLayout,
    private val modelStore: ModelStore,
) : ViewModel() {
    val isPremium: StateFlow<Boolean> = billing.isPremium
    val offer: StateFlow<MonthlyOffer?> = billing.offer
    val adConsent: StateFlow<Boolean> = ads.consent

    private val _usage = MutableStateFlow<StorageUsage?>(null)
    val usage: StateFlow<StorageUsage?> = _usage.asStateFlow()

    private val _models = MutableStateFlow<List<ModelRow>>(emptyList())
    val models: StateFlow<List<ModelRow>> = _models.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    init {
        viewModelScope.launch { billing.refresh() }
        refreshStorage()
    }

    fun refreshStorage() {
        viewModelScope.launch {
            val (u, m) = withContext(Dispatchers.IO) {
                storage.usage() to ModelCatalog.models.map { ModelRow(it, modelStore.isInstalled(it)) }
            }
            _usage.value = u
            _models.value = m
        }
    }

    fun subscribe(activity: Activity) {
        when (val outcome = billing.launchPurchase(activity)) {
            PurchaseOutcome.Started -> _message.value = null
            is PurchaseOutcome.Unavailable -> _message.value = outcome.message
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { storage.clearCache() }
            _message.value = "Cache cleared. Your videos and projects were not touched."
            refreshStorage()
        }
    }

    fun deleteModel(info: ModelInfo) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { modelStore.delete(info) }
            refreshStorage()
        }
    }

    fun setAdConsent(granted: Boolean) = ads.setConsent(granted)

    fun dismissMessage() {
        _message.value = null
    }
}
