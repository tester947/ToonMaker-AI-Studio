package com.toonmaker.feature.ads

import android.content.Context
import com.google.android.gms.ads.MobileAds
import com.toonmaker.core.common.premium.Entitlements
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AdMob for free users. Rules from the blueprint:
 * - never over the timeline, preview or export (only [BannerAdSlot] on Home and lists);
 * - no ads for Premium;
 * - nothing loads until the user has agreed in Profile > Privacy.
 *
 * Before release, replace the in-app consent switch with Google's User Messaging Platform
 * flow and swap the test ad unit ids for real ones.
 */
@Singleton
class AdsController @Inject constructor(
    @ApplicationContext private val context: Context,
    entitlements: Entitlements,
) {
    private val prefs = context.getSharedPreferences("ads", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var initialized = false

    private val _consent = MutableStateFlow(prefs.getBoolean(KEY_CONSENT, false))
    val consent: StateFlow<Boolean> = _consent.asStateFlow()

    val showAds: StateFlow<Boolean> = combine(_consent, entitlements.isPremium) { consented, premium ->
        consented && !premium
    }.stateIn(scope, SharingStarted.Eagerly, false)

    fun setConsent(granted: Boolean) {
        prefs.edit().putBoolean(KEY_CONSENT, granted).apply()
        _consent.value = granted
    }

    fun ensureInitialized() {
        if (initialized || !showAds.value) return
        initialized = true
        MobileAds.initialize(context) {}
    }

    companion object {
        private const val KEY_CONSENT = "consent"

        /** Google's public test banner unit. Replace before release. */
        const val BANNER_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    }
}
